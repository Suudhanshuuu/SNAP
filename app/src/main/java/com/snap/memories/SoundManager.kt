package com.snap.memories

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.Random
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

enum class SoundName {
    CLICK, START, SHUTTER, FLASH, PRINT, CAMERA_MOVE, CAMERA_DROP, PAPER, PIN, DELETE, SAVE
}

/**
 * SNAP's native sound manager.
 * The CC0 click, paper and shutter MP3s play through SoundPool.
 * The other sounds are synthesized short PCM tones and played with AudioTrack.
 * Nothing plays before unlock() is called from a user action.
 */
class SoundManager(context: Context) {
    private val prefs = context.getSharedPreferences("snap", Context.MODE_PRIVATE)
    var enabled: Boolean = prefs.getBoolean("snap-sound-enabled", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("snap-sound-enabled", value).apply()
            if (value) unlock()
        }
    private var unlocked = false

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var pool: SoundPool? = null
    private var clickId = 0
    private var paperId = 0
    private var shutterId = 0
    private val loaded = HashSet<Int>()
    private val lastPlayed = HashMap<SoundName, Long>()
    private val handler = Handler(Looper.getMainLooper())

    private val minGap = mapOf(
        SoundName.CLICK to 45L,
        SoundName.START to 200L,
        SoundName.SHUTTER to 90L,
        SoundName.FLASH to 60L,
        SoundName.PRINT to 700L,
        SoundName.CAMERA_MOVE to 280L,
        SoundName.CAMERA_DROP to 100L,
        SoundName.PAPER to 300L,
        SoundName.PIN to 70L,
        SoundName.DELETE to 70L,
        SoundName.SAVE to 900L,
    )

    init {
        try {
            val sp = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(audioAttributes).build()
            sp.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) synchronized(loaded) { loaded.add(sampleId) }
            }
            pool = sp
            clickId = sp.load(context, R.raw.ui_click, 1)
            paperId = sp.load(context, R.raw.paper_rustle, 1)
            shutterId = sp.load(context, R.raw.camera_shutter, 1)
        } catch (_: Throwable) {
            pool = null
        }
    }

    /** Call from a tap/click handler before playing the first sound. */
    fun unlock() {
        unlocked = true
    }

    fun release() {
        try {
            pool?.release()
        } catch (_: Throwable) {
        }
        pool = null
    }

    fun play(name: SoundName) {
        if (!enabled || !unlocked) return
        val now = SystemClock.elapsedRealtime()
        val gap = minGap[name] ?: 0L
        val last = lastPlayed[name] ?: -1_000_000L
        if (now - last < gap) return
        lastPlayed[name] = now

        when (name) {
            SoundName.CLICK -> if (!playSample(clickId, 0.36f)) synthClick()
            SoundName.START -> synthChime(floatArrayOf(587.33f, 880f), 0.1f, 0.058f)
            SoundName.SHUTTER -> if (!playSample(shutterId, 0.68f)) synthShutter()
            SoundName.FLASH -> synthFlash()
            SoundName.PRINT -> synthPrint()
            SoundName.CAMERA_MOVE -> synthWhoosh(520f, 980f, 0.16f, 0.036f)
            SoundName.CAMERA_DROP -> playSynth(0.16f) { data, sr ->
                mixTone(data, sr, 170f, 96f, 0f, 0.11f, 0.05f, 0.006f, 0)
            }
            SoundName.PAPER -> if (!playSample(paperId, 0.42f)) synthWhoosh(1850f, 1100f, 0.2f, 0.034f)
            SoundName.PIN -> synthPin()
            SoundName.DELETE -> synthDelete()
            SoundName.SAVE -> synthChime(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 0.09f, 0.064f)
        }
    }

    private fun playSample(id: Int, volume: Float): Boolean {
        val sp = pool ?: return false
        if (id == 0) return false
        val isLoaded = synchronized(loaded) { loaded.contains(id) }
        if (!isLoaded) return false
        return try {
            sp.play(id, volume, volume, 1, 0, 1f) != 0
        } catch (_: Throwable) {
            false
        }
    }

    private fun playSynth(minDuration: Float, block: (FloatArray, Int) -> Unit) {
        try {
            val sr = 44100
            val length = maxOf((minDuration * sr).toInt(), 4410)
            val data = FloatArray(length)
            block(data, sr)
            val pcm = ShortArray(length) { i ->
                (data[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, length)
            track.play()
            val waitMs = (length * 1000L / sr) + 140L
            handler.postDelayed({
                try {
                    track.stop()
                } catch (_: Throwable) {
                }
                try {
                    track.release()
                } catch (_: Throwable) {
                }
            }, waitMs)
        } catch (_: Throwable) {
        }
    }

    private fun mixTone(
        data: FloatArray,
        sr: Int,
        from: Float,
        to: Float,
        startSec: Float,
        durSec: Float,
        gain: Float,
        attackSec: Float = 0.006f,
        kind: Int = 0,
    ) {
        val start = (startSec * sr).toInt()
        val n = maxOf((durSec * sr).toInt(), 1)
        var phase = 0.0
        for (i in 0 until n) {
            val idx = start + i
            if (idx < 0 || idx >= data.size) continue
            val t = i.toFloat() / n
            val freq = if (from == to) from.toDouble() else from * (to / from).toDouble().pow(t.toDouble())
            phase += 2.0 * PI * freq / sr
            val raw = when (kind) {
                0 -> sin(phase).toFloat()
                1 -> (2.0 / PI * asin(sin(phase))).toFloat()
                2 -> if (sin(phase) >= 0.0) 1f else -1f
                else -> (2.0 * ((phase / (2.0 * PI)) % 1.0) - 1.0).toFloat()
            }
            val time = i.toFloat() / sr
            val att = if (attackSec > 0f) (time / attackSec).coerceAtMost(1f) else 1f
            val env = att * (1f - t).coerceAtLeast(0f).pow(2.0f)
            data[idx] += raw * gain * env
        }
    }

    private fun mixNoise(
        data: FloatArray,
        sr: Int,
        startSec: Float,
        durSec: Float,
        gain: Float,
        attackSec: Float = 0.008f,
        decayPow: Float = 1.6f,
        lowpassHz: Float = 0f,
    ) {
        val start = (startSec * sr).toInt()
        val n = maxOf((durSec * sr).toInt(), 1)
        val rnd = Random()
        var lp = 0f
        val a = if (lowpassHz > 0f) 1f - exp(-2.0 * PI * lowpassHz / sr).toFloat() else 1f
        for (i in 0 until n) {
            val idx = start + i
            if (idx < 0 || idx >= data.size) continue
            val white = rnd.nextFloat() * 2f - 1f
            val s = if (lowpassHz > 0f) {
                lp += a * (white - lp)
                lp
            } else white
            val t = i.toFloat() / n
            val time = i.toFloat() / sr
            val att = if (attackSec > 0f) (time / attackSec).coerceAtMost(1f) else 1f
            val env = att * (1f - t).coerceAtLeast(0f).pow(decayPow)
            data[idx] += s * gain * env
        }
    }

    private fun synthClick() {
        playSynth(0.1f) { data, sr ->
            mixTone(data, sr, 1150f, 760f, 0f, 0.04f, 0.07f, 0.003f, 1)
            mixNoise(data, sr, 0f, 0.025f, 0.025f, 0.002f, 1.4f)
        }
    }

    private fun synthShutter() {
        playSynth(0.2f) { data, sr ->
            mixNoise(data, sr, 0f, 0.035f, 0.18f, 0.002f, 1.2f)
            mixTone(data, sr, 640f, 240f, 0f, 0.028f, 0.06f, 0.002f, 2)
            mixNoise(data, sr, 0.07f, 0.045f, 0.14f, 0.002f, 1.2f)
            mixTone(data, sr, 420f, 190f, 0.07f, 0.032f, 0.05f, 0.002f, 2)
        }
    }

    private fun synthFlash() {
        playSynth(0.25f) { data, sr ->
            mixTone(data, sr, 1500f, 2500f, 0.025f, 0.12f, 0.024f, 0.012f, 0)
            mixNoise(data, sr, 0.03f, 0.05f, 0.02f, 0.005f, 1.4f)
        }
    }

    private fun synthWhoosh(from: Float, to: Float, duration: Float, gain: Float) {
        playSynth(duration + 0.08f) { data, sr ->
            mixNoise(data, sr, 0f, duration, gain, minOf(0.035f, duration * 0.35f), 1.4f, lowpassHz = (from + to) * 0.35f)
        }
    }

    private fun synthPin() {
        playSynth(0.18f) { data, sr ->
            mixTone(data, sr, 580f, 255f, 0f, 0.09f, 0.12f, 0.003f, 0)
            mixTone(data, sr, 1850f, 1100f, 0.008f, 0.026f, 0.03f, 0.002f, 1)
        }
    }

    private fun synthDelete() {
        playSynth(0.2f) { data, sr ->
            mixTone(data, sr, 290f, 780f, 0f, 0.12f, 0.095f, 0.004f, 0)
            mixTone(data, sr, 1400f, 2200f, 0.022f, 0.055f, 0.022f, 0.004f, 1)
        }
    }

    private fun synthChime(notes: FloatArray, step: Float, gain: Float) {
        val duration = 0.04f + notes.size * step + 0.56f
        playSynth(duration) { data, sr ->
            for (i in notes.indices) {
                val f = notes[i]
                val start = 0.04f + i * step
                mixTone(data, sr, f, f, start, 0.5f, gain, 0.012f, 0)
                mixTone(data, sr, f * 2f, f * 2f, start, 0.2f, gain * 0.2f, 0.01f, 1)
            }
        }
    }

    private fun synthPrint() {
        playSynth(1.36f) { data, sr ->
            val start = 0.02f
            val dur = 1.28f
            val n = (dur * sr).toInt()
            val rnd = Random(5)
            var lp = 0f
            val a = 1f - exp(-2.0 * PI * 900.0 / sr).toFloat()
            for (i in 0 until n) {
                val idx = ((start * sr).toInt() + i)
                if (idx < 0 || idx >= data.size) continue
                val time = i.toFloat() / sr
                lp += a * ((rnd.nextFloat() * 2f - 1f) - lp)
                val env = when {
                    time < 0.08f -> time / 0.08f
                    time < dur - 0.28f -> 1f
                    else -> ((dur - time) / 0.28f).coerceAtLeast(0f)
                }
                val flutter = 1f + 0.22f * sin(2.0 * PI * 24.0 * time).toFloat()
                data[idx] += lp * 0.13f * env * flutter
                val motorEnv = when {
                    time < 0.1f -> time / 0.1f
                    time < dur - 0.3f -> 1f
                    else -> ((dur - time) / 0.3f).coerceAtLeast(0f)
                }
                val f = 152f + (128f - 152f) * (time / 1.26f).coerceIn(0f, 1f)
                data[idx] += (sin(2.0 * PI * f * time).toFloat() * 0.03f + sin(2.0 * PI * f * 0.5 * time).toFloat() * 0.012f) * motorEnv
            }
        }
    }
}
