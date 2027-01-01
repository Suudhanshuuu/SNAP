package com.snap.memories

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import kotlin.math.abs
import kotlin.math.min

/**
 * Native Camera2 controller. It opens the front camera, converts YUV preview
 * frames into upright, mirrored square bitmaps, and delivers them to the view.
 * The shutter uses the latest real frame, so no WebView or browser is involved.
 */
class CameraController(
    private val context: Context,
    private val displayRotationDegrees: () -> Int,
    private val listener: Listener,
) {
    interface Listener {
        fun onCameraStatus(status: CameraStatus)
        fun onCameraFrame(bitmap: Bitmap, mirrored: Boolean)
    }

    private val main = Handler(Looper.getMainLooper())
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var manager: CameraManager? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var facing = CameraCharacteristics.LENS_FACING_FRONT
    private var sensorOrientation = 90
    @Volatile private var running = false
    @Volatile private var generation = 0
    private var watchdog: Runnable? = null
    private var gotFirstFrame = false

    val isRunning: Boolean get() = running

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun start() {
        if (running) return
        if (!hasPermission()) {
            listener.onCameraStatus(CameraStatus.DENIED)
            return
        }
        running = true
        val gen = ++generation
        gotFirstFrame = false
        listener.onCameraStatus(CameraStatus.REQUESTING)

        val ht = HandlerThread("SnapCamera")
        ht.start()
        thread = ht
        val h = Handler(ht.looper)
        handler = h
        val mgr = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (mgr == null) {
            fail(gen, CameraStatus.ERROR)
            return
        }
        manager = mgr

        val ids: Array<String> = try {
            mgr.cameraIdList
        } catch (e: Throwable) {
            fail(gen, CameraStatus.ERROR)
            return
        }
        if (ids.isEmpty()) {
            fail(gen, CameraStatus.NOT_FOUND)
            return
        }

        var chosen: String? = null
        var chosenFacing = CameraCharacteristics.LENS_FACING_BACK
        var chosenOrientation = 90
        try {
            for (id in ids) {
                val chars = mgr.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT) {
                    chosen = id
                    chosenFacing = CameraCharacteristics.LENS_FACING_FRONT
                    chosenOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
                    break
                }
            }
            if (chosen == null) {
                chosen = ids[0]
                val chars = mgr.getCameraCharacteristics(chosen)
                chosenFacing = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
                chosenOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            }
        } catch (e: Throwable) {
            fail(gen, CameraStatus.ERROR)
            return
        }
        facing = chosenFacing
        sensorOrientation = chosenOrientation

        val wd = Runnable {
            if (generation == gen && running && !gotFirstFrame) {
                fail(gen, CameraStatus.ERROR)
            }
        }
        watchdog = wd
        main.postDelayed(wd, 7000)

        try {
            mgr.openCamera(chosen, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (generation != gen || !running) {
                        camera.close()
                        return
                    }
                    device = camera
                    createSession(gen, camera)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (device === camera) device = null
                    fail(gen, CameraStatus.ENDED)
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    if (device === camera) device = null
                    fail(gen, CameraStatus.ERROR)
                }
            }, h)
        } catch (e: SecurityException) {
            fail(gen, CameraStatus.DENIED)
        } catch (e: CameraAccessException) {
            fail(gen, mapAccessError(e))
        } catch (e: Throwable) {
            fail(gen, CameraStatus.ERROR)
        }
    }

    private fun createSession(gen: Int, camera: CameraDevice) {
        val h = handler ?: return
        val mgr = manager ?: return
        try {
            val chars = mgr.getCameraCharacteristics(camera.id)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(android.graphics.ImageFormat.YUV_420_888)
            val size: Size = chooseSize(sizes)
            val imageReader = ImageReader.newInstance(size.width, size.height, android.graphics.ImageFormat.YUV_420_888, 3)
            reader = imageReader
            imageReader.setOnImageAvailableListener({ r -> onImageAvailable(gen, r) }, h)
            val surface = imageReader.surface
            camera.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(captureSession: CameraCaptureSession) {
                        if (generation != gen || !running) {
                            captureSession.close()
                            return
                        }
                        session = captureSession
                        try {
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                            request.addTarget(surface)
                            request.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                            val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                            if (afModes != null && afModes.any { it == CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE }) {
                                request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            }
                            captureSession.setRepeatingRequest(request.build(), null, h)
                        } catch (e: Throwable) {
                            fail(gen, CameraStatus.ERROR)
                        }
                    }

                    override fun onConfigureFailed(captureSession: CameraCaptureSession) {
                        fail(gen, CameraStatus.ERROR)
                    }
                },
                h,
            )
        } catch (e: SecurityException) {
            fail(gen, CameraStatus.DENIED)
        } catch (e: CameraAccessException) {
            fail(gen, mapAccessError(e))
        } catch (e: Throwable) {
            fail(gen, CameraStatus.ERROR)
        }
    }

    private fun chooseSize(sizes: Array<Size>?): Size {
        if (sizes == null || sizes.isEmpty()) return Size(640, 480)
        var best = sizes[0]
        var bestScore = Float.MAX_VALUE
        for (size in sizes) {
            val area = size.width.toFloat() * size.height
            var score = abs(area - 640f * 480f)
            if (size.width > 1280 || size.height > 1280) score += 2_000_000f
            if (size.width < 320 || size.height < 320) score += 1_000_000f
            if (score < bestScore) {
                bestScore = score
                best = size
            }
        }
        return best
    }

    private fun onImageAvailable(gen: Int, r: ImageReader) {
        if (gen != generation || !running) return
        val image: Image = try {
            r.acquireLatestImage()
        } catch (e: Throwable) {
            null
        } ?: return
        try {
            val w = image.width
            val h = image.height
            val raw = yuvToBitmap(image, w, h)
            val deg = displayRotationDegrees()
            val rotation = if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                (sensorOrientation + deg) % 360
            } else {
                (sensorOrientation - deg + 360) % 360
            }
            val mirror = facing == CameraCharacteristics.LENS_FACING_FRONT
            val square = makeSquare(raw, rotation, mirror, 480)
            raw.recycle()
            val first = !gotFirstFrame
            gotFirstFrame = true
            main.post {
                if (generation == gen && running) {
                    listener.onCameraFrame(square, mirror)
                    if (first) {
                        watchdog?.let { main.removeCallbacks(it) }
                        listener.onCameraStatus(CameraStatus.LIVE)
                    }
                } else {
                    square.recycle()
                }
            }
        } catch (e: Throwable) {
            // Skip a bad frame; the next one will retry.
        } finally {
            try {
                image.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun yuvToBitmap(image: Image, width: Int, height: Int): Bitmap {
        val planes = image.planes
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer
        val yRowStride = planes[0].rowStride
        val uvRowStride = planes[1].rowStride
        val uvPixelStride = planes[1].pixelStride
        val pixels = IntArray(width * height)
        for (row in 0 until height) {
            val yBase = row * yRowStride
            val uvBase = (row shr 1) * uvRowStride
            val outBase = row * width
            for (col in 0 until width) {
                val y = yBuf.get(yBase + col).toInt() and 0xFF
                val uvIndex = uvBase + (col shr 1) * uvPixelStride
                val u = (uBuf.get(uvIndex).toInt() and 0xFF) - 128
                val v = (vBuf.get(uvIndex).toInt() and 0xFF) - 128
                val r = (y + ((1436 * v) shr 10)).coerceIn(0, 255)
                val g = (y - ((352 * u + 731 * v) shr 10)).coerceIn(0, 255)
                val b = (y + ((1814 * u) shr 10)).coerceIn(0, 255)
                pixels[outBase + col] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun makeSquare(raw: Bitmap, rotationDeg: Int, mirror: Boolean, outSize: Int): Bitmap {
        val out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val m = Matrix()
        m.postRotate(rotationDeg.toFloat())
        if (mirror) m.postScale(-1f, 1f)
        val bounds = RectF(0f, 0f, raw.width.toFloat(), raw.height.toFloat())
        m.mapRect(bounds)
        m.postTranslate(-bounds.left, -bounds.top)
        val bw = bounds.width()
        val bh = bounds.height()
        val side = min(bw, bh)
        m.postTranslate(-(bw - side) / 2f, -(bh - side) / 2f)
        m.postScale(outSize / side, outSize / side)
        c.drawBitmap(raw, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun mapAccessError(e: CameraAccessException): CameraStatus = when (e.reason) {
        CameraAccessException.CAMERA_IN_USE, CameraAccessException.MAX_CAMERAS_IN_USE -> CameraStatus.BUSY
        CameraAccessException.CAMERA_DISABLED -> CameraStatus.ERROR
        else -> CameraStatus.ERROR
    }

    private fun fail(gen: Int, status: CameraStatus) {
        main.post {
            if (generation != gen) return@post
            closeInternal()
            listener.onCameraStatus(status)
        }
    }

    fun stop() {
        running = false
        generation += 1
        watchdog?.let { main.removeCallbacks(it) }
        watchdog = null
        closeInternal()
    }

    private fun closeInternal() {
        try {
            session?.close()
        } catch (_: Throwable) {
        }
        session = null
        try {
            device?.close()
        } catch (_: Throwable) {
        }
        device = null
        try {
            reader?.close()
        } catch (_: Throwable) {
        }
        reader = null
        try {
            thread?.quitSafely()
        } catch (_: Throwable) {
        }
        thread = null
        handler = null
        running = false
    }
}
