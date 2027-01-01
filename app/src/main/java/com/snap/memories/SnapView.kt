package com.snap.memories

import android.app.Activity
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class SnapView(context: Context, private val displayRotationProvider: () -> Int) : View(context) {
    enum class Phase { WELCOME, WALL }
    enum class TouchMode { NONE, WELCOME_SCROLL, WELCOME_BUTTON, BUTTON, CAMERA_TAP, CAMERA_DRAG, PHOTO_DRAG, DELETE_TAP, DIALOG, PREVIEW }

    internal data class ToastData(val kind: String, val text: String, val start: Long, val until: Long)
    internal class ShareTarget(val pkg: String, val label: String, val glyph: String, val from: Int, val to: Int)

    lateinit var camera: CameraController
    var onRequestCamera: (() -> Unit)? = null

    // ---- state -------------------------------------------------------------
    internal var phase = Phase.WELCOME
    internal var cameraStatus = CameraStatus.IDLE
    internal var cameraMirrored = true
    internal var frameBitmap: Bitmap? = null
    internal var phaseStart = 0L
    internal val photos = ArrayList<PhotoItem>()
    internal val printJobs = ArrayList<PrintJob>()
    private val reserved = ArrayList<ReservedBox>()
    private val activeJobs = HashSet<String>()
    internal var cameraPos: PointF? = null
    internal var selectedId: String? = null
    internal val clearingStarts = HashMap<String, Long>()
    internal var clearingAll = false
    internal var clearingAllStart = 0L
    internal var clearDialogOpen = false
    internal var dialogOpenStart = 0L
    internal var isSaving = false
    internal var justSavedStart = 0L
    private var justSavedUntil = 0L
    internal var toast: ToastData? = null
    // Saved-preview / share sheet state.
    internal var shareOpen = false
    internal var shareOpenStart = 0L
    internal var sharePreviewBitmap: Bitmap? = null
    internal val shareTargets = ArrayList<ShareTarget>()
    internal var previewCardHit: RectF? = null
    internal var previewShareHit: RectF? = null
    internal var previewDoneHit: RectF? = null
    internal val previewTargetHits = HashMap<String, RectF>()
    private val sound = SoundManager(context)
    internal var soundOn = sound.enabled
    private var zCounter = 0
    private var wallGeneration = 0
    internal var shutterStart = 0L
    internal var flashStart = 0L
    private var countPopStart = 0L
    private var lastPhotoCount = 0
    internal var pressKey: String? = null
    internal var welcomeScroll = 0f
    internal var welcomeContentH = 0f

    // drag state
    internal var photoTouchId: String? = null
    private var photoTouchSx = 0f
    private var photoTouchSy = 0f
    private var photoOriginCx = 0f
    private var photoOriginCy = 0f
    private var photoLastX = 0f
    private var photoLastT = 0L
    internal var photoCx = 0f
    internal var photoCy = 0f
    internal var photoTilt = 0f
    internal var photoDragActive = false
    private var lastTapTime = 0L
    private var lastTapId: String? = null

    private var camOriginX = 0f
    private var camOriginY = 0f
    private var camStartX = 0f
    private var camStartY = 0f
    private var camLastX = 0f
    private var camLastT = 0L
    internal var camDragCx = 0f
    internal var camDragCy = 0f
    internal var camTilt = 0f
    internal var camDragActive = false
    private var cameraTweenFrom: PointF? = null
    private var cameraTweenTo: PointF? = null
    private var cameraTweenStart = 0L
    private var cameraTweenDur = 420L
    private var nudgeLockUntil = 0L

    // touch state
    internal var touchMode = TouchMode.NONE
    private var buttonKey: String? = null
    private var downX = 0f
    private var downY = 0f
    private var scrollStart = 0f
    private var activePointer = -1
    internal var dialogTarget: String? = null

    // metrics (dp)
    internal val density = resources.displayMetrics.density
    internal var viewW = 0f
    internal var viewH = 0f
    private var insetLeftPx = 0
    private var insetTopPx = 0
    private var insetRightPx = 0
    private var insetBottomPx = 0
    internal var insetLeft = 0f
    internal var insetTop = 0f
    internal var insetRight = 0f
    internal var insetBottom = 0f
    internal var topBarH = 0f
    internal var topBarCenterY = 0f
    internal var dockH = 0f
    internal var stageLeft = 0f
    internal var stageTop = 0f
    internal var stageW = 0f
    internal var stageH = 0f
    internal var stageBottom = 0f
    internal var stageRadius = 25f
    internal var layout = computeLayout(0f, 0f)
    private var prevStageW = 0f
    private var prevStageH = 0f

    // hit rects (view dp)
    internal var startHit: RectF? = null
    internal var retryHit: RectF? = null
    internal var clearHit: RectF? = null
    internal var soundHit: RectF? = null
    internal var saveHit: RectF? = null
    internal var dialogKeepHit: RectF? = null
    internal var dialogClearHit: RectF? = null
    internal var dialogCardHit: RectF? = null

    // caches
    internal var welcomeBgCache: Bitmap? = null
    internal var stageDecorCache: Bitmap? = null

    private val handler = Handler(Looper.getMainLooper())
    private val rnd = Random(System.currentTimeMillis())
    internal val printExtendInterp = PathInterpolator(0.32f, 0.04f, 0.25f, 1f)
    internal val printRevealInterp = PathInterpolator(0.42f, 0.05f, 0.24f, 1f)
    internal val printFlyInterp = PathInterpolator(0.22f, 0.8f, 0.3f, 1.04f)
    internal val dialogSpring = PathInterpolator(0.2f, 1.35f, 0.35f, 1f)
    internal val cameraNudgeInterp = PathInterpolator(0.2f, 1.22f, 0.34f, 1f)
    internal val toastInterp = PathInterpolator(0.2f, 1.35f, 0.35f, 1f)
    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            tickState(now)
            invalidate()
            handler.postDelayed(this, 33L)
        }
    }

    init {
        Fonts.init(context)
        isClickable = true
        keepScreenOn = true
    }

    val currentPhase: Phase get() = phase
    val currentCameraStatus: CameraStatus get() = cameraStatus

    fun release() {
        handler.removeCallbacksAndMessages(null)
        stageDecorCache?.recycle()
        stageDecorCache = null
        welcomeBgCache?.recycle()
        welcomeBgCache = null
        sharePreviewBitmap?.recycle()
        sharePreviewBitmap = null
    }

    // ---- lifecycle / insets ------------------------------------------------
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) updateMetrics()
    }

    fun setInsetsPx(l: Int, t: Int, r: Int, b: Int) {
        if (l == insetLeftPx && t == insetTopPx && r == insetRightPx && b == insetBottomPx) return
        insetLeftPx = l; insetTopPx = t; insetRightPx = r; insetBottomPx = b
        if (width > 0 && height > 0) updateMetrics()
    }

    fun refreshLayout() {
        if (width > 0 && height > 0) updateMetrics()
        invalidate()
    }

    private fun updateMetrics() {
        viewW = width / density
        viewH = height / density
        insetLeft = insetLeftPx / density
        insetTop = insetTopPx / density
        insetRight = insetRightPx / density
        insetBottom = insetBottomPx / density
        if (viewW <= 0f || viewH <= 0f) return

        val compactH = viewH < 560f
        val mobile = viewW < 480f
        val minTopH = if (compactH) 46f else if (mobile) 56f else 64f
        val topPad = if (compactH) 5f else if (mobile) 9f else 12f
        val topPadBottom = if (compactH) 2f else if (mobile) 4f else 6f
        val brandD = if (compactH) 30f else if (mobile) 34f else 38f
        val toolsH = if (compactH) 38f else if (mobile) 42f else 44f
        val padTop = max(topPad, insetTop)
        topBarH = max(minTopH, padTop + topPadBottom + max(brandD, toolsH))
        topBarCenterY = padTop + (topBarH - padTop - topPadBottom) / 2f

        val dockPadTop = if (compactH) 5f else if (mobile) 9f else 12f
        val saveH = if (compactH) 46f else if (mobile) 54f else 62f
        val dockPadBottom = max(if (compactH) 6f else if (mobile) 11f else 15f, insetBottom)
        dockH = dockPadTop + saveH + dockPadBottom

        val sideBase = if (mobile) 7f else clampValue(viewW * 0.013f, 8f, 16f)
        val leftSide = max(sideBase, insetLeft)
        val rightSide = max(sideBase, insetRight)
        stageLeft = leftSide
        stageTop = topBarH
        stageBottom = viewH - dockH - 2f
        stageW = max(0f, viewW - rightSide - leftSide)
        stageH = max(0f, stageBottom - stageTop)
        stageRadius = if (mobile) 25f else clampValue(viewW * 0.026f, 24f, 38f)

        val newLayout = computeLayout(stageW, stageH)
        val oldW = prevStageW
        val oldH = prevStageH
        layout = newLayout
        stageDecorCache?.recycle()
        stageDecorCache = null

        if (stageW > 0f && stageH > 0f) {
            val resized = oldW > 0f && oldH > 0f && (abs(oldW - stageW) > 0.5f || abs(oldH - stageH) > 0.5f)
            if (phase == Phase.WALL) {
                if (cameraPos == null) {
                    cameraPos = initialCameraCenter(layout, stageW, stageH)
                } else if (resized) {
                    remapWall(oldW, oldH)
                }
            }
            prevStageW = stageW
            prevStageH = stageH
        }
        welcomeBgCache?.recycle()
        welcomeBgCache = null
        invalidate()
    }

    private fun remapWall(oldW: Float, oldH: Float) {
        val sx = stageW / oldW
        val sy = stageH / oldH
        cameraTweenFrom = null
        cameraTweenTo = null
        val cam = cameraPos ?: return
        val nextCam = clampCenter(cam.x * sx, cam.y * sy, layout.camW, layout.camH, CAMERA_TILT, stageW, stageH, layout.pad + 6f)
        cameraPos = nextCam
        val cameraBox = Box(nextCam.x, nextCam.y, layout.camW / 2f + 8f, layout.camH / 2f + 8f)
        val placed = ArrayList<Box>()
        for (p in photos) {
            val point = relocatePhoto(p.cx * sx, p.cy * sy, layout.photoW, layout.photoH, p.rotation, stageW, stageH, layout.pad, cameraBox, placed)
            val ext = rotatedHalfExtents(layout.photoW, layout.photoH, p.rotation)
            placed.add(Box(point.x, point.y, ext.hw, ext.hh))
            p.cx = point.x
            p.cy = point.y
        }
        for (job in printJobs) {
            job.slotX *= sx; job.slotY *= sy
            job.targetCx *= sx; job.targetCy *= sy
        }
        for (r in reserved) {
            r.cx *= sx; r.cy *= sy
        }
        val p = photos.find { it.id == photoTouchId }
        if (p != null && photoDragActive) {
            photoCx = p.cx; photoCy = p.cy
            photoOriginCx = p.cx; photoOriginCy = p.cy
            photoTouchSx = 0f; photoTouchSy = 0f
        }
    }

    // ---- camera callbacks --------------------------------------------------
    fun onCameraStatus(status: CameraStatus) {
        val now = SystemClock.uptimeMillis()
        cameraStatus = status
        if (status == CameraStatus.LIVE && phase == Phase.WELCOME) {
            phase = Phase.WALL
            phaseStart = now
            welcomeScroll = 0f
            selectedId = null
            if (cameraPos == null) cameraPos = initialCameraCenter(layout, stageW, stageH)
            sound.play(SoundName.START)
        }
        invalidate()
    }

    fun onCameraFrame(bitmap: Bitmap, mirrored: Boolean) {
        frameBitmap = bitmap
        cameraMirrored = mirrored
        invalidate()
    }

    fun onCameraInterrupted() {
        cameraStatus = if (phase == Phase.WALL) CameraStatus.ENDED else CameraStatus.IDLE
        invalidate()
    }

    fun handleBack(): Boolean {
        if (shareOpen) {
            closeSharePreview()
            return true
        }
        if (clearDialogOpen) {
            cancelClearDialog()
            return true
        }
        if (selectedId != null) {
            selectedId = null
            invalidate()
            return true
        }
        return false
    }

    private fun tickState(now: Long) {
        if (phase != Phase.WALL) return
        var changed = false
        if (printJobs.isNotEmpty()) {
            val completed = printJobs.filter { it.startTime > 0L && now - it.startTime >= 1960L && activeJobs.contains(it.id) }
            for (job in completed) {
                printJobs.remove(job)
                reserved.removeAll { it.id == job.id }
                activeJobs.remove(job.id)
                photos.add(PhotoItem(job.id, job.bitmap, job.targetCx, job.targetCy, job.rotation, job.z, job.magnet, now))
                sound.play(SoundName.PIN)
                changed = true
            }
        }
        if (clearingStarts.isNotEmpty()) {
            val done = clearingStarts.filterValues { now - it >= 270L }.keys.toList()
            for (id in done) {
                clearingStarts.remove(id)
                photos.removeAll { it.id == id }
                changed = true
            }
        }
        if (clearingAll && now - clearingAllStart >= 280L) {
            photos.clear()
            printJobs.clear()
            clearingStarts.clear()
            reserved.clear()
            activeJobs.clear()
            zCounter = 0
            clearingAll = false
            selectedId = null
            changed = true
        }
        toast?.let { if (now >= it.until) { toast = null; changed = true } }
        if (justSavedUntil > 0L && now >= justSavedUntil) {
            justSavedUntil = 0L
            justSavedStart = 0L
            changed = true
        }
        if (photos.size != lastPhotoCount) {
            lastPhotoCount = photos.size
            countPopStart = now
            changed = true
        }
        if (changed) invalidate()
    }

    private fun wakeCamera() {
        if (cameraStatus == CameraStatus.REQUESTING || cameraStatus == CameraStatus.LIVE) return
        sound.unlock()
        sound.play(SoundName.CLICK)
        onRequestCamera?.invoke()
    }

    private fun beginStart() {
        if (cameraStatus == CameraStatus.REQUESTING) return
        sound.unlock()
        sound.play(SoundName.CLICK)
        onRequestCamera?.invoke()
    }

    private fun showToast(kind: String, text: String) {
        val now = SystemClock.uptimeMillis()
        toast = ToastData(kind, text, now, now + 3600L)
        invalidate()
    }

    // ---- game actions ------------------------------------------------------
    private fun handleShutter() {
        if (layout.camW <= 0f || clearingAll) return
        val now = SystemClock.uptimeMillis()
        val frame = frameBitmap
        val cam = cameraPos ?: return
        shutterStart = now
        flashStart = now
        sound.unlock()
        sound.play(SoundName.SHUTTER)
        sound.play(SoundName.FLASH)
        if (frame == null || cameraStatus != CameraStatus.LIVE) {
            showToast(
                "error",
                if (cameraStatus == CameraStatus.LIVE) "That one slipped away. Press the shutter again."
                else "The camera is still waking up. Tap the viewfinder to wake it.",
            )
            if (cameraStatus != CameraStatus.LIVE) wakeCamera()
            invalidate()
            return
        }
        val pw = layout.photoW
        val ph = layout.photoH
        val camW = layout.camW
        val camH = layout.camH
        val pad = layout.pad
        val currentTop = cam.y - camH / 2f
        val nudgedTop = cameraTopForPrint(layout, stageH, currentTop)
        var finalCamX = cam.x
        var finalCamY = cam.y
        var nudged = false
        if (nudgedTop != null) {
            nudged = true
            val point = clampCenter(cam.x, nudgedTop + camH / 2f, camW, camH, CAMERA_TILT, stageW, stageH, pad + 6f)
            cameraTweenFrom = PointF(cam.x, cam.y)
            cameraTweenTo = PointF(point.x, point.y)
            cameraTweenStart = now
            cameraTweenDur = 420L
            cameraPos = PointF(point.x, point.y)
            finalCamX = point.x
            finalCamY = point.y
            nudgeLockUntil = now + 380L
            sound.play(SoundName.CAMERA_MOVE)
        }
        val camLeft = finalCamX - camW / 2f
        val camTop = finalCamY - camH / 2f
        val camBottom = camTop + camH
        val slotX = camLeft + camW * 0.5f
        val slotY = camTop + camH * SLOT_Y_RATIO
        val rotation = niceRotation(rnd)
        val bounds = rotatedHalfExtents(pw, ph, rotation)
        val desiredCy = camBottom + PHOTO_GAP + bounds.hh
        val anchorX = camLeft + camW / 2f
        val occupied = ArrayList<Box>()
        for (p in photos) {
            val e = rotatedHalfExtents(pw, ph, p.rotation)
            occupied.add(Box(p.cx, p.cy, e.hw, e.hh))
        }
        for (r in reserved) occupied.add(Box(r.cx, r.cy, r.hw, r.hh))
        val cameraBox = Box(finalCamX, finalCamY, camW / 2f + 2f, camH / 2f + 2f)
        val spot = findPhotoSpot(anchorX, desiredCy, pw, ph, rotation, stageW, stageH, pad, occupied, cameraBox)
        val z = zCounter
        zCounter += 1
        val id = "memory-${now.toString(36)}-$z"
        val job = PrintJob(id, frame, slotX, slotY, spot.x, spot.y, rotation, MAGNET_ORDER[z % MAGNET_ORDER.size], z)
        reserved.add(ReservedBox(id, spot.x, spot.y, bounds.hw, bounds.hh))
        val generation = wallGeneration
        val delay = if (nudged) 380L else 230L
        handler.postDelayed({
            if (wallGeneration != generation) {
                reserved.removeAll { it.id == id }
                return@postDelayed
            }
            job.startTime = SystemClock.uptimeMillis()
            activeJobs.add(id)
            sound.play(SoundName.PRINT)
            printJobs.add(job)
            invalidate()
        }, delay)
        invalidate()
    }

    private fun deletePhoto(id: String) {
        if (clearingAll || clearingStarts.containsKey(id)) return
        sound.play(SoundName.DELETE)
        if (selectedId == id) selectedId = null
        clearingStarts[id] = SystemClock.uptimeMillis()
        invalidate()
    }

    private fun rotatePhoto(p: PhotoItem, now: Long) {
        p.rotation = nextRotated(p.rotation)
        val point = clampCenter(p.cx, p.cy, layout.photoW, layout.photoH, p.rotation, stageW, stageH, layout.pad)
        p.cx = point.x
        p.cy = point.y
        p.settleStart = now
        selectedId = p.id
        sound.play(SoundName.CLICK)
        invalidate()
    }

    private fun openClearDialog() {
        sound.play(SoundName.CLICK)
        clearDialogOpen = true
        dialogOpenStart = SystemClock.uptimeMillis()
        pressKey = null
        invalidate()
    }

    private fun cancelClearDialog() {
        sound.play(SoundName.CLICK)
        clearDialogOpen = false
        pressKey = null
        dialogTarget = null
        invalidate()
    }

    private fun confirmClearDialog() {
        val now = SystemClock.uptimeMillis()
        clearDialogOpen = false
        pressKey = null
        dialogTarget = null
        selectedId = null
        sound.play(SoundName.DELETE)
        wallGeneration += 1
        activeJobs.clear()
        reserved.clear()
        clearingStarts.clear()
        clearingAll = true
        clearingAllStart = now
        invalidate()
    }

    private fun toggleSound() {
        if (soundOn) {
            sound.enabled = false
            soundOn = false
        } else {
            sound.enabled = true
            soundOn = true
            sound.play(SoundName.CLICK)
        }
        invalidate()
    }

    private fun handleSave() {
        if (isSaving || clearingAll || stageW <= 0f) return
        val now = SystemClock.uptimeMillis()
        isSaving = true
        selectedId = null
        sound.unlock()
        sound.play(SoundName.CLICK)
        val bmp = try {
            renderExportBitmap(now)
        } catch (_: Throwable) {
            null
        }
        if (bmp == null) {
            isSaving = false
            showToast("error", SAVE_ERROR_TOAST)
            return
        }
        invalidate()
        Thread {
            val ok = saveBitmapToGallery(bmp)
            var preview: Bitmap? = null
            if (ok) {
                // Copy for sharing and a small copy for the preview card.
                try {
                    val shareDir = File(context.cacheDir, "share")
                    shareDir.mkdirs()
                    FileOutputStream(File(shareDir, SAVE_FILE_NAME)).use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    val maxSide = 900f
                    val scale = min(1f, maxSide / max(bmp.width, bmp.height))
                    val pw = max(1, (bmp.width * scale).roundToInt())
                    val ph = max(1, (bmp.height * scale).roundToInt())
                    val scaled = Bitmap.createScaledBitmap(bmp, pw, ph, true)
                    preview = if (scaled === bmp) bmp.copy(Bitmap.Config.ARGB_8888, false) else scaled
                } catch (_: Throwable) {
                    preview = null
                }
            }
            post {
                try {
                    bmp.recycle()
                } catch (_: Throwable) {
                }
                isSaving = false
                val t = SystemClock.uptimeMillis()
                if (ok) {
                    sound.play(SoundName.SAVE)
                    justSavedStart = t
                    justSavedUntil = t + 950L
                    if (preview != null) {
                        openSharePreview(preview)
                    } else {
                        showToast("success", SAVE_TOAST)
                    }
                } else {
                    preview?.recycle()
                    showToast("error", SAVE_ERROR_TOAST)
                }
                invalidate()
            }
        }.start()
    }

    // ---- saved preview + share ---------------------------------------------
    private fun openSharePreview(bmp: Bitmap) {
        sharePreviewBitmap?.let { try { it.recycle() } catch (_: Throwable) {} }
        sharePreviewBitmap = bmp
        shareTargets.clear()
        shareTargets.addAll(detectShareTargets())
        toast = null
        shareOpenStart = SystemClock.uptimeMillis()
        shareOpen = true
        pressKey = null
        dialogTarget = null
        invalidate()
    }

    private fun closeSharePreview() {
        sound.play(SoundName.CLICK)
        shareOpen = false
        pressKey = null
        dialogTarget = null
        previewCardHit = null
        previewShareHit = null
        previewDoneHit = null
        previewTargetHits.clear()
        sharePreviewBitmap?.let { try { it.recycle() } catch (_: Throwable) {} }
        sharePreviewBitmap = null
        invalidate()
    }

    private fun detectShareTargets(): List<ShareTarget> {
        val pm = context.packageManager
        val out = ArrayList<ShareTarget>()
        for (target in SHARE_TARGETS) {
            var ok = false
            try {
                val probe = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    setPackage(target.pkg)
                }
                val resolved = if (Build.VERSION.SDK_INT >= 33) {
                    pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, 0)
                }
                ok = resolved.any { it.activityInfo.packageName == target.pkg }
            } catch (_: Throwable) {
                ok = false
            }
            if (ok) out.add(target)
        }
        return out
    }

    private fun shareUri(): Uri = Uri.parse("content://$SHARE_AUTHORITY/$SAVE_FILE_NAME")

    private fun openShareSheet() {
        sound.play(SoundName.CLICK)
        try {
            val uri = shareUri()
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("memory", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "Share your memories").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Throwable) {
            showToast("error", "No app is ready to share pictures yet.")
        }
    }

    private fun shareTo(target: ShareTarget) {
        sound.play(SoundName.CLICK)
        try {
            val uri = shareUri()
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("memory", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(target.pkg)
            }
            context.startActivity(send)
        } catch (_: Throwable) {
            showToast("error", "That app is not ready to receive pictures. Try Share instead.")
        }
    }

    private fun renderExportBitmap(now: Long): Bitmap? {
        if (stageW <= 0f || stageH <= 0f) return null
        val scale = min(2f, 4096f / max(stageW, stageH))
        val wPx = (stageW * scale).roundToInt().coerceAtLeast(1)
        val hPx = (stageH * scale).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFF8E1E6.toInt())
        c.save()
        c.scale(wPx / stageW, hPx / stageH)
        drawStageContent(c, now, true)
        c.restore()
        return bmp
    }

    private fun saveBitmapToGallery(bitmap: Bitmap): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val relPath = "Pictures/SNAP/"
                var uri: Uri? = null
                resolver.query(
                    collection,
                    arrayOf(MediaStore.Images.Media._ID),
                    "${MediaStore.Images.Media.DISPLAY_NAME}=? AND ${MediaStore.Images.Media.RELATIVE_PATH}=?",
                    arrayOf(SAVE_FILE_NAME, relPath),
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) uri = ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
                if (uri == null) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, SAVE_FILE_NAME)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SNAP")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    uri = resolver.insert(collection, values)
                } else {
                    val pending = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 1) }
                    resolver.update(uri!!, pending, null, null)
                }
                val target = uri ?: return false
                resolver.openOutputStream(target, "wt")?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return false
                } ?: return false
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(target, done, null, null)
                true
            } else {
                val base = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val dir = File(base, "SNAP")
                dir.mkdirs()
                val file = File(dir, SAVE_FILE_NAME)
                FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    // ---- hit tests ---------------------------------------------------------
    private fun inRect(r: RectF?, x: Float, y: Float, slop: Float = 0f): Boolean =
        r != null && x >= r.left - slop && x <= r.right + slop && y >= r.top - slop && y <= r.bottom + slop

    internal fun effectiveCameraCenter(now: Long): PointF {
        if (camDragActive) return PointF(camDragCx, camDragCy)
        val from = cameraTweenFrom
        val to = cameraTweenTo
        if (from != null && to != null) {
            val t = ((now - cameraTweenStart).toFloat() / cameraTweenDur).coerceIn(0f, 1f)
            val e = cameraNudgeInterp.getInterpolation(t)
            if (t >= 1f) {
                cameraTweenFrom = null
                cameraTweenTo = null
            }
            return PointF(from.x + (to.x - from.x) * e, from.y + (to.y - from.y) * e)
        }
        return cameraPos ?: PointF(stageW / 2f, stageH / 2f)
    }

    internal fun cameraFloatDy(now: Long): Float {
        if (camDragActive) return 0f
        val t = ((now - phaseStart) / 1000f) % 5.8f
        val ang = (t / 5.8f) * 2.0 * Math.PI
        return (-4.5f * (0.5f - 0.5f * cos(ang))).toFloat()
    }

    internal fun cameraFloatRot(now: Long): Float {
        if (camDragActive) return 0f
        val t = ((now - phaseStart) / 1000f) % 5.8f
        return (0.45f * sin((t / 5.8f) * 2.0 * Math.PI)).toFloat()
    }

    private fun cameraVisualCenter(now: Long): PointF {
        val c = effectiveCameraCenter(now)
        c.y += cameraFloatDy(now)
        return c
    }

    private fun cameraVisualRot(): Float = CAMERA_TILT + (if (camDragActive) camTilt else 0f) + if (camDragActive) 0f else 0f

    private fun cameraScale(): Float = layout.camW / DESIGN_CAMERA_WIDTH * (if (camDragActive) 1.04f else 1f)

    private fun cameraDesignToStage(designX: Float, designY: Float, now: Long): PointF {
        val c = cameraVisualCenter(now)
        val s = cameraScale()
        val ox = (designX - 150f) * s
        val oy = (designY - CAMERA_DESIGN_H / 2f) * s
        val rad = Math.toRadians((CAMERA_TILT + (if (camDragActive) camTilt else 0f)).toDouble())
        val co = cos(rad).toFloat()
        val si = sin(rad).toFloat()
        return PointF(c.x + ox * co - oy * si, c.y + ox * si + oy * co)
    }

    private fun stageToCameraDesign(sx: Float, sy: Float, now: Long): PointF {
        val c = cameraVisualCenter(now)
        val dx = sx - c.x
        val dy = sy - c.y
        val rad = Math.toRadians(-(CAMERA_TILT + (if (camDragActive) camTilt else 0f)).toDouble())
        val co = cos(rad).toFloat()
        val si = sin(rad).toFloat()
        val rx = dx * co - dy * si
        val ry = dx * si + dy * co
        val s = cameraScale().coerceAtLeast(0.001f)
        return PointF(rx / s + 150f, ry / s + CAMERA_DESIGN_H / 2f)
    }

    private fun shutterHit(sx: Float, sy: Float, now: Long): Boolean {
        val c = cameraDesignToStage(254f, 18f, now)
        val radius = max(22f, 28f * cameraScale())
        return hypot(sx - c.x, sy - c.y) <= radius
    }

    private fun wakeHit(sx: Float, sy: Float, now: Long): Boolean {
        if (cameraStatus == CameraStatus.LIVE) return false
        val p = stageToCameraDesign(sx, sy, now)
        val l = 177.7f
        val t = 50.7f
        return p.x in l..(l + 70.5f) && p.y in t..(t + 70.5f)
    }

    private fun cameraBodyHit(sx: Float, sy: Float, now: Long): Boolean {
        val p = stageToCameraDesign(sx, sy, now)
        return p.x in -2f..302f && p.y in -2f..(CAMERA_DESIGN_H + 2f)
    }

    private fun photoLocal(p: PhotoItem, sx: Float, sy: Float): PointF {
        val cx = if (photoDragActive && photoTouchId == p.id) photoCx else p.cx
        val cy = if (photoDragActive && photoTouchId == p.id) photoCy else p.cy
        val dx = sx - cx
        val dy = sy - cy
        val rad = Math.toRadians(-p.rotation.toDouble())
        val co = cos(rad).toFloat()
        val si = sin(rad).toFloat()
        return PointF(dx * co - dy * si, dx * si + dy * co)
    }

    private fun photoHit(p: PhotoItem, sx: Float, sy: Float): Boolean {
        val l = photoLocal(p, sx, sy)
        return abs(l.x) <= layout.photoW / 2f && abs(l.y) <= layout.photoH / 2f
    }

    private fun deleteHit(p: PhotoItem, sx: Float, sy: Float): Boolean {
        val l = photoLocal(p, sx, sy)
        val ps = layout.photoW / 166f
        val sizeD = max(28f, 29f * ps)
        val lcx = layout.photoW / 2f - 7f * ps - sizeD / 2f
        val lcy = -layout.photoH / 2f + 7f * ps + sizeD / 2f
        return abs(l.x - lcx) <= sizeD / 2f + 7f && abs(l.y - lcy) <= sizeD / 2f + 7f
    }

    private fun stagePoint(x: Float, y: Float): PointF? {
        if (x < stageLeft || x > stageLeft + stageW || y < stageTop || y > stageTop + stageH) return null
        return PointF(x - stageLeft, y - stageTop)
    }

    // ---- touch handling ----------------------------------------------------
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val idx = event.actionIndex
        val x = event.getX(idx) / density
        val y = event.getY(idx) / density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointer = event.getPointerId(0)
                downX = x; downY = y
                handleDown(x, y)
            }
            MotionEvent.ACTION_MOVE -> {
                val pi = event.findPointerIndex(activePointer)
                if (pi >= 0) handleMove(event.getX(pi) / density, event.getY(pi) / density)
            }
            MotionEvent.ACTION_UP -> {
                val pi = event.findPointerIndex(activePointer)
                if (pi >= 0) handleUp(event.getX(pi) / density, event.getY(pi) / density)
                resetTouch()
            }
            MotionEvent.ACTION_CANCEL -> {
                handleCancel()
                resetTouch()
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointer) {
                    handleCancel()
                    resetTouch()
                }
            }
        }
        return true
    }

    private fun handleDown(x: Float, y: Float) {
        pressKey = null
        buttonKey = null
        dialogTarget = null
        if (shareOpen) {
            touchMode = TouchMode.PREVIEW
            when {
                inRect(previewShareHit, x, y, 4f) -> { dialogTarget = "share"; pressKey = "pvShare" }
                inRect(previewDoneHit, x, y, 4f) -> { dialogTarget = "done"; pressKey = "pvDone" }
                else -> {
                    val hit = shareTargets.firstOrNull { inRect(previewTargetHits[it.pkg], x, y, 4f) }
                    if (hit != null) { dialogTarget = "app:${hit.pkg}"; pressKey = "pvApp:${hit.pkg}" }
                    else dialogTarget = "backdrop"
                }
            }
            invalidate()
            return
        }
        if (clearDialogOpen) {
            touchMode = TouchMode.DIALOG
            when {
                inRect(dialogClearHit, x, y, 4f) -> { dialogTarget = "clear"; pressKey = "dialogClear" }
                inRect(dialogKeepHit, x, y, 4f) -> { dialogTarget = "keep"; pressKey = "dialogKeep" }
                else -> dialogTarget = "backdrop"
            }
            invalidate()
            return
        }
        if (phase == Phase.WELCOME) {
            if (inRect(startHit, x, y, 4f) && cameraStatus != CameraStatus.REQUESTING) {
                touchMode = TouchMode.WELCOME_BUTTON; buttonKey = "start"; pressKey = "start"
            } else if (inRect(retryHit, x, y, 4f)) {
                touchMode = TouchMode.WELCOME_BUTTON; buttonKey = "retry"; pressKey = "retry"
            } else {
                touchMode = TouchMode.WELCOME_SCROLL; scrollStart = welcomeScroll
            }
            invalidate()
            return
        }
        // WALL
        if (inRect(clearHit, x, y, 3f) && photos.isNotEmpty() && !clearingAll) {
            touchMode = TouchMode.BUTTON; buttonKey = "clear"; pressKey = "clear"; invalidate(); return
        }
        if (inRect(soundHit, x, y, 4f)) {
            touchMode = TouchMode.BUTTON; buttonKey = "sound"; pressKey = "sound"; invalidate(); return
        }
        if (inRect(saveHit, x, y, 4f) && !isSaving) {
            touchMode = TouchMode.BUTTON; buttonKey = "save"; pressKey = "save"; invalidate(); return
        }
        val sp = stagePoint(x, y)
        if (sp != null) {
            val now = SystemClock.uptimeMillis()
            val ordered = photos.sortedByDescending { it.z }
            for (p in ordered) {
                if (clearingAll || clearingStarts.containsKey(p.id)) continue
                if (selectedId == p.id && deleteHit(p, sp.x, sp.y)) {
                    touchMode = TouchMode.DELETE_TAP
                    photoTouchId = p.id
                    pressKey = "delete:${p.id}"
                    invalidate()
                    return
                }
                if (photoHit(p, sp.x, sp.y)) {
                    touchMode = TouchMode.PHOTO_DRAG
                    photoTouchId = p.id
                    photoTouchSx = sp.x; photoTouchSy = sp.y
                    photoOriginCx = p.cx; photoOriginCy = p.cy
                    photoCx = p.cx; photoCy = p.cy
                    photoLastX = sp.x; photoLastT = now
                    photoTilt = 0f; photoDragActive = false
                    invalidate()
                    return
                }
            }
            if (cameraPos != null && layout.camW > 0f) {
                if (shutterHit(sp.x, sp.y, now)) {
                    touchMode = TouchMode.CAMERA_TAP; buttonKey = "shutter"; pressKey = "shutter"; invalidate(); return
                }
                if (cameraStatus != CameraStatus.LIVE && wakeHit(sp.x, sp.y, now)) {
                    touchMode = TouchMode.CAMERA_TAP; buttonKey = "wake"; pressKey = "wake"; invalidate(); return
                }
                if (now >= nudgeLockUntil && cameraBodyHit(sp.x, sp.y, now)) {
                    touchMode = TouchMode.CAMERA_DRAG
                    camOriginX = cameraPos!!.x; camOriginY = cameraPos!!.y
                    camStartX = sp.x; camStartY = sp.y
                    camDragCx = camOriginX; camDragCy = camOriginY
                    camLastX = sp.x; camLastT = now
                    camTilt = 0f; camDragActive = false
                    return
                }
            }
            selectedId = null
            touchMode = TouchMode.NONE
            invalidate()
            return
        }
        touchMode = TouchMode.NONE
    }

    private fun handleMove(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        when (touchMode) {
            TouchMode.WELCOME_SCROLL -> {
                val dy = y - downY
                if (abs(dy) > 3f) {
                    val maxScroll = max(0f, welcomeContentH - viewH)
                    welcomeScroll = clampValue(scrollStart - dy, 0f, maxScroll)
                    invalidate()
                }
            }
            TouchMode.WELCOME_BUTTON -> {
                if (hypot(x - downX, y - downY) > 8f) {
                    touchMode = TouchMode.WELCOME_SCROLL
                    pressKey = null
                    scrollStart = welcomeScroll
                    downY = y
                    invalidate()
                }
            }
            TouchMode.BUTTON -> {
                if (hypot(x - downX, y - downY) > 10f) {
                    pressKey = null
                    touchMode = TouchMode.NONE
                    invalidate()
                }
            }
            TouchMode.CAMERA_TAP, TouchMode.DIALOG, TouchMode.PREVIEW -> Unit
            TouchMode.DELETE_TAP -> {
                if (hypot(x - downX, y - downY) > 12f) {
                    pressKey = null
                    touchMode = TouchMode.NONE
                    invalidate()
                }
            }
            TouchMode.PHOTO_DRAG -> {
                val dx = x - photoTouchSx
                val dy = y - photoTouchSy
                if (!photoDragActive) {
                    if (hypot(dx, dy) < 5f) return
                    photoDragActive = true
                    sound.play(SoundName.PAPER)
                }
                val p = photos.find { it.id == photoTouchId } ?: return
                val dt = max(8L, now - photoLastT)
                val velocity = (x - photoLastX) / dt
                photoLastX = x
                photoLastT = now
                val targetTilt = clampValue(velocity * 13f, -3.2f, 3.2f)
                photoTilt += (targetTilt - photoTilt) * 0.35f
                val point = clampCenter(
                    photoOriginCx + dx, photoOriginCy + dy,
                    layout.photoW * 1.05f, layout.photoH * 1.05f,
                    p.rotation + photoTilt, stageW, stageH, layout.pad + 1f,
                )
                photoCx = point.x
                photoCy = point.y
                invalidate()
            }
            TouchMode.CAMERA_DRAG -> {
                val sp = stagePoint(x, y) ?: return
                val dx = sp.x - camStartX
                val dy = sp.y - camStartY
                if (!camDragActive) {
                    if (hypot(dx, dy) < 5f) return
                    camDragActive = true
                    sound.play(SoundName.CAMERA_MOVE)
                    pressKey = null
                }
                val dt = max(8L, now - camLastT)
                val velocity = (sp.x - camLastX) / dt
                camLastX = sp.x
                camLastT = now
                val targetTilt = clampValue(velocity * 10f, -4f, 4f)
                camTilt += (targetTilt - camTilt) * 0.3f
                val point = clampCenter(
                    camOriginX + dx, camOriginY + dy,
                    layout.camW * 1.03f, layout.camH * 1.03f,
                    CAMERA_TILT + camTilt, stageW, stageH, layout.pad + 6f,
                )
                camDragCx = point.x
                camDragCy = point.y
                invalidate()
            }
            TouchMode.NONE -> Unit
        }
    }

    private fun handleUp(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val moved = hypot(x - downX, y - downY)
        when (touchMode) {
            TouchMode.WELCOME_BUTTON -> {
                if (moved < 10f) {
                    when (buttonKey) {
                        "start", "retry" -> beginStart()
                    }
                }
                pressKey = null
            }
            TouchMode.BUTTON -> {
                if (moved < 10f) {
                    if (buttonKey == "clear" && inRect(clearHit, x, y, 4f)) openClearDialog()
                    else if (buttonKey == "sound" && inRect(soundHit, x, y, 4f)) toggleSound()
                    else if (buttonKey == "save" && inRect(saveHit, x, y, 4f)) handleSave()
                }
                pressKey = null
            }
            TouchMode.CAMERA_TAP -> {
                val sp = stagePoint(x, y)
                if (sp == null || moved > 14f) {
                    pressKey = null
                    return
                }
                when (buttonKey) {
                    "shutter" -> if (shutterHit(sp.x, sp.y, now)) handleShutter()
                    "wake" -> if (cameraStatus != CameraStatus.REQUESTING && wakeHit(sp.x, sp.y, now)) wakeCamera()
                }
                pressKey = null
            }
            TouchMode.DELETE_TAP -> {
                if (moved < 12f) photoTouchId?.let { deletePhoto(it) }
                pressKey = null
            }
            TouchMode.PHOTO_DRAG -> {
                val p = photos.find { it.id == photoTouchId }
                if (p != null) {
                    if (photoDragActive) {
                        val point = clampCenter(photoCx, photoCy, layout.photoW, layout.photoH, p.rotation, stageW, stageH, layout.pad)
                        p.cx = point.x
                        p.cy = point.y
                        p.z = zCounter
                        zCounter += 1
                        p.settleStart = now
                        selectedId = p.id
                        sound.play(SoundName.PIN)
                    } else if (moved < 10f) {
                        if (lastTapId == p.id && now - lastTapTime < 340L) {
                            lastTapId = null
                            lastTapTime = 0L
                            photoDragActive = false
                            rotatePhoto(p, now)
                        } else {
                            lastTapId = p.id
                            lastTapTime = now
                            selectedId = p.id
                            sound.play(SoundName.CLICK)
                        }
                    }
                }
                photoDragActive = false
                photoTouchId = null
            }
            TouchMode.CAMERA_DRAG -> {
                if (camDragActive) {
                    val point = clampCenter(camDragCx, camDragCy, layout.camW, layout.camH, CAMERA_TILT, stageW, stageH, layout.pad + 6f)
                    cameraPos = PointF(point.x, point.y)
                    cameraTweenFrom = null
                    cameraTweenTo = null
                    camDragActive = false
                    sound.play(SoundName.CAMERA_DROP)
                }
                camDragActive = false
            }
            TouchMode.DIALOG -> {
                when (dialogTarget) {
                    "clear" -> if (inRect(dialogClearHit, x, y, 8f) && moved < 14f) confirmClearDialog()
                    "keep" -> if (inRect(dialogKeepHit, x, y, 8f) && moved < 14f) cancelClearDialog()
                    "backdrop" -> if (!inRect(dialogCardHit, x, y, 0f)) cancelClearDialog()
                }
                pressKey = null
                dialogTarget = null
            }
            TouchMode.PREVIEW -> {
                when {
                    dialogTarget == "share" -> if (inRect(previewShareHit, x, y, 8f) && moved < 14f) openShareSheet()
                    dialogTarget == "done" -> if (inRect(previewDoneHit, x, y, 8f) && moved < 14f) closeSharePreview()
                    dialogTarget == "backdrop" -> if (!inRect(previewCardHit, x, y, 0f)) closeSharePreview()
                    dialogTarget?.startsWith("app:") == true -> {
                        val pkg = dialogTarget!!.removePrefix("app:")
                        val target = shareTargets.find { it.pkg == pkg }
                        if (target != null && inRect(previewTargetHits[pkg], x, y, 8f) && moved < 14f) shareTo(target)
                    }
                }
                pressKey = null
                dialogTarget = null
            }
            TouchMode.WELCOME_SCROLL, TouchMode.NONE -> Unit
        }
        invalidate()
    }

    private fun handleCancel() {
        val now = SystemClock.uptimeMillis()
        if (touchMode == TouchMode.PHOTO_DRAG && photoDragActive) {
            val p = photos.find { it.id == photoTouchId }
            if (p != null) {
                val point = clampCenter(photoCx, photoCy, layout.photoW, layout.photoH, p.rotation, stageW, stageH, layout.pad)
                p.cx = point.x
                p.cy = point.y
                p.z = zCounter
                zCounter += 1
                p.settleStart = now
                selectedId = p.id
                sound.play(SoundName.PIN)
            }
        } else if (touchMode == TouchMode.CAMERA_DRAG && camDragActive) {
            val point = clampCenter(camDragCx, camDragCy, layout.camW, layout.camH, CAMERA_TILT, stageW, stageH, layout.pad + 6f)
            cameraPos = PointF(point.x, point.y)
            cameraTweenFrom = null
            cameraTweenTo = null
        }
        resetTouch()
    }

    private fun resetTouch() {
        pressKey = null
        buttonKey = null
        dialogTarget = null
        photoDragActive = false
        photoTouchId = null
        camDragActive = false
        touchMode = TouchMode.NONE
        invalidate()
    }

    // ---- draw --------------------------------------------------------------
    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        canvas.save()
        canvas.scale(density, density)
        drawAppBackground(canvas, now)
        if (phase == Phase.WELCOME) drawWelcome(canvas, now) else drawWallApp(canvas, now)
        canvas.restore()
    }

    companion object {
        const val CAMERA_DESIGN_H = 300f * CAMERA_ASPECT
        const val SAVE_FILE_NAME = "my-little-memories.png"
        const val SAVE_TOAST = "Your little memories are saved!"
        const val SAVE_ERROR_TOAST = "Oops, the save did not work. Please try again."
        const val SHARE_AUTHORITY = "com.snap.memories.files"
        internal val SHARE_TARGETS = listOf(
            ShareTarget("com.whatsapp", "WhatsApp", "W", 0xFF25D366.toInt(), 0xFF1DAE52.toInt()),
            ShareTarget("com.instagram.android", "Instagram", "IG", 0xFF9B36C8.toInt(), 0xFFE1306C.toInt()),
            ShareTarget("com.facebook.katana", "Facebook", "f", 0xFF1877F2.toInt(), 0xFF0F5FCC.toInt()),
            ShareTarget("com.twitter.android", "X", "X", 0xFF2B2B2B.toInt(), 0xFF0E0E0E.toInt()),
            ShareTarget("com.reddit.frontpage", "Reddit", "R", 0xFFFF5A1F.toInt(), 0xFFE03D00.toInt()),
        )
    }
}
