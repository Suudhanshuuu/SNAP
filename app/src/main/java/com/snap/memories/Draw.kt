package com.snap.memories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.content.res.AssetManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Core clay palette.
object C {
    val cocoa900 = 0xFF3F2931.toInt()
    val cocoa800 = 0xFF4B3038.toInt()
    val cocoa700 = 0xFF5D3D47.toInt()
    val cocoa600 = 0xFF77535F.toInt()
    val cocoa500 = 0xFF8F6A76.toInt()
    val blush100 = 0xFFFFEAF0.toInt()
    val blush200 = 0xFFFBD9E2.toInt()
    val blush300 = 0xFFF7C1D2.toInt()
    val blush400 = 0xFFF4A6C0.toInt()
    val blush500 = 0xFFF08FB3.toInt()
    val blush600 = 0xFFE4769E.toInt()
    val blush700 = 0xFFCC5F87.toInt()
    val cream = 0xFFFFF8F3.toInt()
    val white = 0xFFFFFFFF.toInt()
}

fun withAlpha(color: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
    return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
}

fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    style = Paint.Style.FILL
}

fun strokePaint(color: Int, width: Float, cap: Paint.Cap = Paint.Cap.ROUND, join: Paint.Join = Paint.Join.ROUND): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = cap
        strokeJoin = join
    }

fun textPaint(tf: Typeface, size: Float, color: Int, letterSpacingEm: Float = 0f): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = tf
    textSize = size
    this.color = color
    letterSpacing = letterSpacingEm
}

/** CSS-like linear gradient: 0deg points up, 90deg points right, 180deg points down. */
fun cssGradient(l: Float, t: Float, r: Float, b: Float, angleDeg: Float, colors: IntArray, stops: FloatArray? = null): LinearGradient {
    val rad = Math.toRadians(angleDeg.toDouble())
    val dx = sin(rad).toFloat()
    val dy = -cos(rad).toFloat()
    val cx = (l + r) / 2f
    val cy = (t + b) / 2f
    val half = abs((r - l) / 2f * dx) + abs((b - t) / 2f * dy)
    return LinearGradient(cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half, colors, stops, Shader.TileMode.CLAMP)
}

fun radialGradient(cx: Float, cy: Float, radius: Float, colors: IntArray, stops: FloatArray? = null): RadialGradient =
    RadialGradient(cx, cy, radius.coerceAtLeast(0.01f), colors, stops, Shader.TileMode.CLAMP)

fun softShadowRR(
    canvas: Canvas,
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    rad: Float,
    color: Int,
    alpha: Float,
    blur: Float,
    dx: Float = 0f,
    dy: Float = 0f,
) {
    if (alpha <= 0f || blur <= 0f) return
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.style = Paint.Style.FILL
    val steps = 5
    for (i in steps downTo 1) {
        val f = i.toFloat() / steps
        val grow = blur * f
        val a = alpha * 0.34f * (1f - f * 0.7f)
        p.color = withAlpha(color, a)
        canvas.drawRoundRect(l - grow + dx, t - grow + dy, r + grow + dx, b + grow + dy, rad + grow, rad + grow, p)
    }
}

fun softShadowCircle(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    color: Int,
    alpha: Float,
    blur: Float,
    dx: Float = 0f,
    dy: Float = 0f,
) {
    if (alpha <= 0f || blur <= 0f) return
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.style = Paint.Style.FILL
    val steps = 5
    for (i in steps downTo 1) {
        val f = i.toFloat() / steps
        val grow = blur * f
        p.color = withAlpha(color, alpha * 0.34f * (1f - f * 0.7f))
        canvas.drawCircle(cx + dx, cy + dy, r + grow, p)
    }
}

fun Canvas.clipRR(l: Float, t: Float, r: Float, b: Float, rad: Float, block: () -> Unit) {
    save()
    val p = Path()
    p.addRoundRect(RectF(l, t, r, b), rad, rad, Path.Direction.CW)
    clipPath(p)
    block()
    restore()
}

fun Canvas.drawRR(l: Float, t: Float, r: Float, b: Float, rad: Float, paint: Paint) {
    drawRoundRect(l, t, r, b, rad, rad, paint)
}

fun drawTextCentered(canvas: Canvas, text: String, cx: Float, baseline: Float, paint: Paint) {
    canvas.drawText(text, cx - paint.measureText(text) / 2f, baseline, paint)
}

/** Static layout with a CSS-style line height in dp. */
fun paragraph(text: CharSequence, paint: TextPaint, maxWidth: Float, lineHeightDp: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout {
    val fm = paint.fontMetrics
    val natural = fm.descent - fm.ascent
    val extra = (lineHeightDp - natural).coerceAtLeast(0f)
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.coerceAtLeast(1f).toInt())
        .setAlignment(align)
        .setIncludePad(false)
        .setLineSpacing(extra, 1f)
        .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
        .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        .build()
}

fun drawParagraph(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
    canvas.save()
    canvas.translate(x, y)
    layout.draw(canvas)
    canvas.restore()
}

fun baselineForCenter(paint: Paint, centerY: Float): Float {
    val fm = paint.fontMetrics
    return centerY - (fm.ascent + fm.descent) / 2f
}

/** Fonts baked into the APK so the clay typography matches SNAP! everywhere. */
object Fonts {
    private var assets: AssetManager? = null
    private val cache = HashMap<String, Typeface>()

    fun init(context: Context) {
        if (assets == null) assets = context.applicationContext.assets
    }

    fun fraunces(weight: Int = 600, italic: Boolean = false, soft: Int = 100, wonk: Int = 1): Typeface {
        val key = "f:$weight:$italic:$soft:$wonk"
        return cache.getOrPut(key) {
            val path = if (italic) "fonts/fraunces-italic.ttf" else "fonts/fraunces.ttf"
            try {
                val a = assets ?: error("Fonts not initialised")
                Typeface.Builder(a, path)
                    .setFontVariationSettings("'wght' $weight, 'SOFT' $soft, 'WONK' $wonk, 'opsz' 72")
                    .build()
            } catch (_: Throwable) {
                val style = (if (weight >= 700) Typeface.BOLD else 0) or (if (italic) Typeface.ITALIC else 0)
                Typeface.create(Typeface.SERIF, style)
            }
        }
    }

    fun nunito(weight: Int = 600, italic: Boolean = false): Typeface {
        val key = "n:$weight:$italic"
        return cache.getOrPut(key) {
            val path = if (italic) "fonts/nunito-italic.ttf" else "fonts/nunito.ttf"
            try {
                val a = assets ?: error("Fonts not initialised")
                Typeface.Builder(a, path).setFontVariationSettings("'wght' $weight").build()
            } catch (_: Throwable) {
                val style = (if (weight >= 700) Typeface.BOLD else 0) or (if (italic) Typeface.ITALIC else 0)
                Typeface.create("sans-serif", style)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Icons drawn natively on Canvas (24 x 24 view box)
// ---------------------------------------------------------------------------

private val heartIconPath: Path = Path().apply {
    moveTo(12f, 20.6f)
    cubicTo(8.2f, 17.3f, 2.8f, 13.3f, 2.8f, 8.3f)
    cubicTo(2.8f, 5.2f, 5.2f, 3f, 8f, 3f)
    cubicTo(9.6f, 3f, 11.1f, 3.8f, 12f, 5.1f)
    cubicTo(12.9f, 3.8f, 14.4f, 3f, 16f, 3f)
    cubicTo(18.8f, 3f, 21.2f, 5.2f, 21.2f, 8.3f)
    cubicTo(21.2f, 13.3f, 15.8f, 17.3f, 12f, 20.6f)
    close()
}

private val sparkleIconPath: Path = Path().apply {
    moveTo(12f, 2.3f)
    cubicTo(12.85f, 7.55f, 15.4f, 10.2f, 20.7f, 12f)
    cubicTo(15.4f, 13.8f, 12.85f, 16.45f, 12f, 21.7f)
    cubicTo(11.15f, 16.45f, 8.6f, 13.8f, 3.3f, 12f)
    cubicTo(8.6f, 10.2f, 11.15f, 7.55f, 12f, 2.3f)
    close()
}

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
    val p = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val angle = Math.toRadians((-90 + i * 36).toDouble())
        val x = cx + (cos(angle) * r).toFloat()
        val y = cy + (sin(angle) * r).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

private fun iconBegin(canvas: Canvas, cx: Float, cy: Float, size: Float) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.scale(size / 24f, size / 24f)
    canvas.translate(-12f, -12f)
}

fun drawHeartIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    canvas.drawPath(heartIconPath, fillPaint(color))
    canvas.restore()
}

fun drawSparkleIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    canvas.drawPath(sparkleIconPath, fillPaint(color))
    canvas.restore()
}

fun drawStarIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = starPath(12f, 12.2f, 9.7f, 4.9f)
    canvas.drawPath(p, fillPaint(color))
    canvas.drawPath(p, strokePaint(color, 1.7f))
    canvas.restore()
}

fun drawArrowRightIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = strokePaint(color, 2.2f)
    canvas.drawLine(4.5f, 12f, 19f, 12f, p)
    val q = Path().apply {
        moveTo(13f, 6f)
        lineTo(19f, 12f)
        lineTo(13f, 18f)
    }
    canvas.drawPath(q, p)
    canvas.restore()
}

fun drawLockIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = strokePaint(color, 1.8f)
    canvas.drawRoundRect(5f, 10.2f, 19f, 20.5f, 3.6f, 3.6f, p)
    val shackle = Path().apply {
        moveTo(8.2f, 10.2f)
        lineTo(8.2f, 7.7f)
        cubicTo(8.2f, 3.6f, 15.8f, 3.6f, 15.8f, 7.7f)
        lineTo(15.8f, 10.2f)
    }
    canvas.drawPath(shackle, p)
    canvas.drawCircle(12f, 15.3f, 1.5f, fillPaint(color))
    canvas.restore()
}

fun drawSoundIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int, on: Boolean) {
    iconBegin(canvas, cx, cy, size)
    val speaker = Path().apply {
        moveTo(4f, 9.7f)
        lineTo(7.1f, 9.7f)
        lineTo(11.6f, 6f)
        cubicTo(12.2f, 5.55f, 13f, 6f, 13f, 6.7f)
        lineTo(13f, 17.3f)
        cubicTo(13f, 18f, 12.2f, 18.45f, 11.6f, 18f)
        lineTo(7.1f, 14.3f)
        lineTo(4f, 14.3f)
        cubicTo(3.45f, 14.3f, 3f, 13.85f, 3f, 13.3f)
        lineTo(3f, 10.7f)
        cubicTo(3f, 10.15f, 3.45f, 9.7f, 4f, 9.7f)
        close()
    }
    canvas.drawPath(speaker, fillPaint(color))
    val p = strokePaint(color, 1.9f)
    if (on) {
        val a1 = Path().apply {
            moveTo(16f, 9.2f)
            cubicTo(17.35f, 10.75f, 17.35f, 13.25f, 16f, 14.8f)
        }
        canvas.drawPath(a1, p)
        val p2 = strokePaint(withAlpha(color, 0.65f), 1.9f)
        val a2 = Path().apply {
            moveTo(18.7f, 6.7f)
            cubicTo(21.3f, 9.65f, 21.3f, 14.35f, 18.7f, 17.3f)
        }
        canvas.drawPath(a2, p2)
    } else {
        val p2 = strokePaint(color, 2f)
        canvas.drawLine(16.2f, 9.4f, 20.4f, 14.6f, p2)
        canvas.drawLine(20.4f, 9.4f, 16.2f, 14.6f, p2)
    }
    canvas.restore()
}

fun drawCameraGlyph(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int, lensColor: Int = 0xFFFFF6F2.toInt()) {
    iconBegin(canvas, cx, cy, size)
    canvas.drawRoundRect(2.6f, 6.8f, 21.4f, 20f, 4.4f, 4.4f, fillPaint(color))
    val bump = Path().apply {
        moveTo(8.2f, 6.8f)
        lineTo(9.4f, 4.6f)
        lineTo(14.6f, 4.6f)
        lineTo(15.8f, 6.8f)
        close()
    }
    canvas.drawPath(bump, fillPaint(color))
    canvas.drawCircle(12f, 13.4f, 4.1f, fillPaint(lensColor))
    canvas.drawCircle(12f, 13.4f, 2.25f, fillPaint(color))
    canvas.drawCircle(10.9f, 12.3f, 0.75f, fillPaint(Color.WHITE))
    canvas.drawCircle(17.4f, 9.8f, 1.1f, fillPaint(withAlpha(Color.WHITE, 0.65f)))
    canvas.restore()
}

fun drawPhotoIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    canvas.drawRoundRect(3.2f, 4.4f, 20.8f, 19.6f, 3.8f, 3.8f, fillPaint(withAlpha(color, 0.22f)))
    canvas.drawRoundRect(5f, 6.2f, 19f, 17.8f, 2.8f, 2.8f, strokePaint(color, 1.8f))
    canvas.drawCircle(9.3f, 10f, 1.35f, fillPaint(color))
    val p = strokePaint(color, 1.7f)
    val m = Path().apply {
        moveTo(6.6f, 16.2f)
        lineTo(10.1f, 12.8f)
        lineTo(12.4f, 14.9f)
        lineTo(14.6f, 12.9f)
        lineTo(18f, 16.2f)
    }
    canvas.drawPath(m, p)
    canvas.restore()
}

fun drawDownloadIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = strokePaint(color, 2.3f)
    canvas.drawLine(12f, 3.6f, 12f, 14.4f, p)
    val a = Path().apply {
        moveTo(7.8f, 10.6f)
        lineTo(12f, 14.8f)
        lineTo(16.2f, 10.6f)
    }
    canvas.drawPath(a, p)
    val b = Path().apply {
        moveTo(4.4f, 15.8f)
        lineTo(4.4f, 18.1f)
        cubicTo(4.4f, 19.37f, 5.43f, 20.4f, 6.7f, 20.4f)
        lineTo(17.3f, 20.4f)
        cubicTo(18.57f, 20.4f, 19.6f, 19.37f, 19.6f, 18.1f)
        lineTo(19.6f, 15.8f)
    }
    canvas.drawPath(b, p)
    canvas.restore()
}

fun drawCloseIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = strokePaint(color, 2.4f)
    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, p)
    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, p)
    canvas.restore()
}

fun drawCheckIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = strokePaint(color, 2.6f)
    val a = Path().apply {
        moveTo(5f, 12.6f)
        lineTo(9.4f, 17f)
        lineTo(19.2f, 7f)
    }
    canvas.drawPath(a, p)
    canvas.restore()
}

fun drawTrashIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    iconBegin(canvas, cx, cy, size)
    val p = strokePaint(color, 1.8f)
    canvas.drawLine(4.5f, 7f, 19.5f, 7f, p)
    val top = Path().apply {
        moveTo(9.2f, 7f)
        lineTo(9.2f, 4.9f)
        lineTo(14.8f, 4.9f)
        lineTo(14.8f, 7f)
    }
    canvas.drawPath(top, p)
    val body = Path().apply {
        moveTo(6.6f, 7f)
        lineTo(7.4f, 18.3f)
        cubicTo(7.47f, 19.3f, 8.28f, 20f, 9.2f, 20f)
        lineTo(14.8f, 20f)
        cubicTo(15.72f, 20f, 16.53f, 19.3f, 16.6f, 18.3f)
        lineTo(17.4f, 7f)
    }
    canvas.drawPath(body, p)
    val p2 = strokePaint(color, 1.7f)
    canvas.drawLine(10.2f, 11f, 10.2f, 16f, p2)
    canvas.drawLine(13.8f, 11f, 13.8f, 16f, p2)
    canvas.restore()
}

/** Decorative sleepy camera used in the permission help card. */
fun drawSleepyCamera(canvas: Canvas, l: Float, t: Float, w: Float, h: Float) {
    canvas.save()
    canvas.translate(l, t)
    canvas.scale(w / 84f, h / 70f)
    canvas.drawOval(RectF(12f, 58.5f, 72f, 67.5f), fillPaint(withAlpha(0xFFD79AB0.toInt(), 0.22f)))
    softShadowRR(canvas, 8f, 18f, 76f, 62f, 17f, 0xFFC47593.toInt(), 0.4f, 8f, 0f, 5f)
    val body = Paint(Paint.ANTI_ALIAS_FLAG)
    body.shader = cssGradient(8f, 18f, 72f, 64f, 145f, intArrayOf(0xFFFFD5E2.toInt(), 0xFFF8A8C3.toInt(), 0xFFEE8EB1.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(8f, 18f, 76f, 62f, 17f, 17f, body)
    canvas.drawRoundRect(15f, 24f, 69f, 55f, 12f, 12f, fillPaint(0xFFFFF8F3.toInt()))
    canvas.drawRoundRect(16f, 13f, 38f, 24f, 5.5f, 5.5f, fillPaint(0xFFF7A9C2.toInt()))
    canvas.drawCircle(34f, 42f, 13f, fillPaint(0xFFF7A9C2.toInt()))
    canvas.drawCircle(34f, 42f, 9f, fillPaint(0xFF54394C.toInt()))
    val eye = strokePaint(0xFFFFD4E1.toInt(), 1.6f)
    canvas.drawArc(RectF(25f, 38.5f, 32.5f, 45f), 20f, 90f, false, eye)
    canvas.drawArc(RectF(33f, 38.5f, 40f, 45f), 20f, 90f, false, eye)
    canvas.drawOval(RectF(28.6f, 37f, 33.4f, 39.4f), fillPaint(withAlpha(Color.WHITE, 0.45f)))
    canvas.drawRoundRect(54f, 31f, 65f, 41f, 4f, 4f, fillPaint(0xFF5B3D50.toInt()))
    canvas.drawCircle(59.5f, 36f, 2.2f, fillPaint(withAlpha(0xFFFFD0DD.toInt(), 0.75f)))
    canvas.drawRoundRect(55f, 47f, 67f, 50.3f, 1.65f, 1.65f, fillPaint(0xFFE58EAC.toInt()))
    canvas.drawCircle(62f, 16f, 9f, fillPaint(withAlpha(0xFFF7D9A8.toInt(), 0.92f)))
    canvas.drawOval(RectF(58.4f, 14f, 65.6f, 18.2f), fillPaint(withAlpha(Color.WHITE, 0.3f)))
    val zp = textPaint(Fonts.fraunces(700), 10f, 0xFF8D6273.toInt())
    canvas.drawText("z", 60.5f, 15f, zp)
    val zp2 = textPaint(Fonts.fraunces(700), 8f, 0xFFB18697.toInt())
    canvas.drawText("z", 69f, 11f, zp2)
    canvas.restore()
}

// ---------------------------------------------------------------------------
// Clay magnets
// ---------------------------------------------------------------------------

private val magnetHeart = Path().apply {
    moveTo(20f, 34.5f)
    cubicTo(14f, 29.6f, 5.5f, 23.4f, 5.5f, 14.8f)
    cubicTo(5.5f, 9.3f, 9.8f, 6f, 14.5f, 6f)
    cubicTo(17.2f, 6f, 19.1f, 7.5f, 20f, 9.3f)
    cubicTo(20.9f, 7.5f, 22.8f, 6f, 25.5f, 6f)
    cubicTo(30.2f, 6f, 34.5f, 9.3f, 34.5f, 14.8f)
    cubicTo(34.5f, 23.4f, 26f, 29.6f, 20f, 34.5f)
    close()
}

fun drawMagnet(canvas: Canvas, kind: Magnet, cx: Float, cy: Float, size: Float, animScale: Float = 1f, animRot: Float = 0f, alpha: Float = 1f) {
    if (animScale <= 0f || alpha <= 0f) return
    val from: Int
    val mid: Int
    val to: Int
    when (kind) {
        Magnet.HEART -> { from = 0xFFFFC6D7.toInt(); mid = 0xFFF58EB1.toInt(); to = 0xFFE46C96.toInt() }
        Magnet.FLOWER -> { from = 0xFFFFE4EE.toInt(); mid = 0xFFF9B1CD.toInt(); to = 0xFFEE8EB4.toInt() }
        Magnet.STAR -> { from = 0xFFFFF3CD.toInt(); mid = 0xFFFFD995.toInt(); to = 0xFFF7B876.toInt() }
        Magnet.ROUND -> { from = 0xFFFFDDCD.toInt(); mid = 0xFFFFBAA1.toInt(); to = 0xFFF39A86.toInt() }
    }
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(animRot)
    canvas.scale(size / 40f * animScale, size / 40f * animScale)
    canvas.translate(-20f, -20f)
    if (alpha < 1f) canvas.saveLayerAlpha(0f, 0f, 40f, 40f, (alpha * 255f).toInt())
    softShadowCircle(canvas, 20f, 22f, 13.5f, 0xFF70354A.toInt(), 0.36f, 6f, 0f, 4f)
    val grad = Paint(Paint.ANTI_ALIAS_FLAG)
    grad.shader = cssGradient(7f, 4f, 33f, 36f, 140f, intArrayOf(from, mid, to), floatArrayOf(0f, 0.52f, 1f))
    when (kind) {
        Magnet.HEART -> {
            canvas.drawPath(magnetHeart, grad)
            canvas.drawPath(magnetHeart, strokePaint(withAlpha(Color.WHITE, 0.28f), 0.8f))
            canvas.save()
            canvas.rotate(-28f, 14.3f, 12.6f)
            canvas.drawOval(RectF(10.2f, 10.5f, 18.4f, 14.7f), fillPaint(withAlpha(Color.WHITE, 0.55f)))
            canvas.restore()
        }
        Magnet.FLOWER -> {
            val petal = Paint(grad)
            petal.style = Paint.Style.FILL
            for (k in 0 until 5) {
                canvas.save()
                canvas.rotate(k * 72f, 20f, 20f)
                canvas.drawOval(RectF(12.9f, 1.1f, 27.1f, 18.1f), petal)
                canvas.restore()
            }
            for (k in 0 until 5) {
                canvas.save()
                canvas.rotate(k * 72f, 20f, 20f)
                canvas.drawOval(RectF(12.9f, 1.1f, 27.1f, 18.1f), strokePaint(withAlpha(Color.WHITE, 0.3f), 0.6f))
                canvas.restore()
            }
            val cg = Paint(Paint.ANTI_ALIAS_FLAG)
            cg.shader = radialGradient(18f, 17f, 11f, intArrayOf(0xFFFFF8E3.toInt(), 0xFFFFE4B8.toInt(), 0xFFF4B67C.toInt()), floatArrayOf(0f, 0.6f, 1f))
            canvas.drawCircle(20f, 20f, 5.7f, cg)
            canvas.save()
            canvas.rotate(-28f, 18.1f, 18.2f)
            canvas.drawOval(RectF(16.1f, 16.9f, 20.1f, 19.5f), fillPaint(withAlpha(Color.WHITE, 0.6f)))
            canvas.restore()
        }
        Magnet.STAR -> {
            val p = starPath(20f, 19.5f, 11.5f, 5.2f)
            canvas.drawPath(p, strokePaint(mid, 5.2f, Paint.Cap.ROUND, Paint.Join.ROUND))
            canvas.drawPath(p, grad)
            canvas.drawPath(p, grad)
            canvas.drawPath(p, strokePaint(grad.shader, 0.0001f))
            canvas.save()
            canvas.rotate(-34f, 14.2f, 14.3f)
            canvas.drawOval(RectF(10.8f, 12.5f, 17.6f, 16.1f), fillPaint(withAlpha(Color.WHITE, 0.55f)))
            canvas.restore()
        }
        Magnet.ROUND -> {
            canvas.drawCircle(20f, 20f, 14.6f, grad)
            canvas.drawCircle(20f, 20f, 14.6f, strokePaint(withAlpha(Color.WHITE, 0.3f), 0.8f))
            canvas.save()
            canvas.translate(10f, 10.2f)
            canvas.scale(0.5f, 0.5f)
            canvas.drawPath(magnetHeart, fillPaint(withAlpha(Color.WHITE, 0.48f)))
            canvas.restore()
            canvas.save()
            canvas.rotate(-32f, 13.4f, 12.4f)
            canvas.drawOval(RectF(9f, 10.3f, 17.8f, 14.5f), fillPaint(withAlpha(Color.WHITE, 0.5f)))
            canvas.restore()
        }
    }
    if (alpha < 1f) canvas.restore()
    canvas.restore()
}

// Helper for stroke with a shader.
private fun strokePaint(shader: Shader, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = width
    this.shader = shader
}

// ---------------------------------------------------------------------------
// Subtle paper grain
// ---------------------------------------------------------------------------

object Grain {
    val bitmap: Bitmap by lazy {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rnd = java.util.Random(7)
        val dark = 0xFF6B4A57.toInt()
        for (y in 0 until size) {
            for (x in 0 until size) {
                val a = if (rnd.nextFloat() < 0.55f) (rnd.nextFloat() * 34f).toInt() else 0
                bmp.setPixel(x, y, withAlpha(dark, a / 255f))
            }
        }
        bmp
    }
}

fun drawGrain(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, alpha: Float = 1f) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = BitmapShader(Grain.bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    p.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    canvas.drawRect(l, t, r, b, p)
}

/** Piecewise eased keyframe interpolation. */
fun keyframe(x: Float, xs: FloatArray, ys: FloatArray): Float {
    if (x <= xs[0]) return ys[0]
    if (x >= xs[xs.size - 1]) return ys[ys.size - 1]
    for (i in 0 until xs.size - 1) {
        if (x <= xs[i + 1]) {
            val t = ((x - xs[i]) / (xs[i + 1] - xs[i])).coerceIn(0f, 1f)
            return ys[i] + (ys[i + 1] - ys[i]) * t
        }
    }
    return ys[ys.size - 1]
}
