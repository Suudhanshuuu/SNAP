package com.snap.memories

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.view.animation.PathInterpolator
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val shootEase = PathInterpolator(0.3f, 0.8f, 0.3f, 1f)
private val kickEase = PathInterpolator(0.3f, 0.7f, 0.3f, 1f)

internal fun SnapView.buildStageDecorCache(): android.graphics.Bitmap? {
    if (stageW <= 0f || stageH <= 0f) return null
    val bw = (stageW * density).roundToInt().coerceAtLeast(1)
    val bh = (stageH * density).roundToInt().coerceAtLeast(1)
    if (bw > 4096 || bh > 4096) return null
    return try {
        val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(bw / stageW, bh / stageH)
        drawStageDecor(c, stageW, stageH, false)
        bmp
    } catch (_: Throwable) {
        null
    }
}

internal fun SnapView.drawStageDecor(canvas: Canvas, w: Float, h: Float, export: Boolean) {
    // Stage background.
    val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    bg.shader = cssGradient(0f, 0f, w, h, 158f, intArrayOf(0xFFFCEBEF.toInt(), 0xFFF9E1E8.toInt(), 0xFFF5D5DF.toInt()), floatArrayOf(0f, 0.48f, 1f))
    canvas.drawRect(0f, 0f, w, h, bg)
    val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    hi.shader = radialGradient(w * 0.14f, h * 0.06f, w * 1.15f, intArrayOf(withAlpha(0xFFFFFAF6.toInt(), 0.96f), withAlpha(0xFFFFFAF6.toInt(), 0f)), floatArrayOf(0f, 0.55f))
    canvas.drawRect(0f, 0f, w, h, hi)
    val lo = Paint(Paint.ANTI_ALIAS_FLAG)
    lo.shader = radialGradient(w * 0.90f, h * 0.94f, w * 1.0f, intArrayOf(withAlpha(0xFFFFC7D8.toInt(), 0.76f), withAlpha(0xFFFFC7D8.toInt(), 0f)), floatArrayOf(0f, 0.58f))
    canvas.drawRect(0f, 0f, w, h, lo)

    val compact = layout.compact
    val mobile = viewW < 480f

    // Embossed fridge-door sparkles and dots.
    val patternColor = 0xFFD98CA6.toInt()
    val patAlpha = 0.085f * (if (mobile) 0.46f / 0.58f else 1f)
    val spark = fillPaint(withAlpha(patternColor, patAlpha))
    val dot = fillPaint(withAlpha(patternColor, patAlpha * 1.25f))
    var gy = 12f
    while (gy < h) {
        var gx = 10f
        while (gx < w) {
            drawSparkleIcon(canvas, gx + 18f, gy + 21f, 22f, withAlpha(patternColor, patAlpha))
            canvas.drawCircle(gx + 58f, gy + 30f, 2.2f, dot)
            drawSparkleIcon(canvas, gx + 60f, gy + 60f, 16f, withAlpha(patternColor, patAlpha))
            canvas.drawCircle(gx + 26f, gy + 64f, 1.8f, dot)
            gx += 84f
        }
        gy += 84f
    }
    drawGrain(canvas, 0f, 0f, w, h, 0.95f)

    // Raised inner rim.
    val inset = clampValue(w * 0.011f, 9f, 14f)
    val rimRadius = clampValue(w * 0.02f, 17f, 28f)
    val rim = strokePaint(withAlpha(Color.WHITE, 0.48f), 1.5f)
    canvas.drawRoundRect(inset, inset, w - inset, h - inset, rimRadius, rimRadius, rim)
    val rim2 = strokePaint(withAlpha(0xFFD689A1.toInt(), 0.10f), 1.2f)
    canvas.drawRoundRect(inset + 1.5f, inset + 1.5f, w - inset - 1.5f, h - inset - 1.5f, rimRadius - 1.5f, rimRadius - 1.5f, rim2)

    // Decorative heart (bottom left).
    val heartW = when {
        compact -> 92f
        mobile -> 112f
        else -> clampValue(w * 0.17f, 120f, 220f)
    }
    val heartAlpha = when {
        compact -> 0.34f
        mobile -> 0.44f
        else -> 0.56f
    }
    val heartLeft = if (mobile) w * 0.015f else w * 0.032f
    val heartBottom = if (mobile) h * 0.035f else h * 0.04f
    drawDecorHeart(canvas, heartLeft + heartW / 2f, h - heartBottom - heartW * 0.45f, heartW, heartAlpha)

    // Decorative flower (top left).
    val flowerW = when {
        compact -> 28f
        mobile -> 34f
        else -> clampValue(w * 0.046f, 38f, 56f)
    }
    val flowerAlpha = if (compact) 0.55f else 0.8f
    drawDecorFlower(canvas, if (mobile) w * 0.03f + flowerW / 2f else w * 0.024f + flowerW / 2f, (if (mobile) h * 0.032f else h * 0.045f) + flowerW / 2f, flowerW, flowerAlpha)

    // Sparkles.
    val sp1 = clampValue(w * 0.032f, 28f, 42f)
    canvas.save()
    canvas.translate(w * 0.96f - sp1 / 2f, h * 0.06f + sp1 / 2f)
    canvas.rotate(12f)
    drawSparkleIcon(canvas, 0f, 0f, sp1, withAlpha(0xFFFFF3DC.toInt(), 0.82f))
    canvas.restore()
    if (!compact) {
        val sp2 = clampValue(w * 0.02f, 20f, 28f)
        canvas.save()
        canvas.translate(w * 0.39f + sp2 / 2f, h * 0.935f - sp2 / 2f)
        canvas.rotate(-12f)
        drawSparkleIcon(canvas, 0f, 0f, sp2, withAlpha(0xFFFFD9E5.toInt(), 0.58f))
        canvas.restore()
    }

    // Pearls.
    drawPearl(canvas, w * 0.89f, h * 0.125f, clampValue(w * 0.009f, 8f, 12f))
    if (!mobile) drawPearl(canvas, w * 0.08f, h * 0.33f, clampValue(w * 0.0065f, 6f, 9f))
    if (!compact) drawPearl(canvas, w * 0.935f, h * 0.76f, clampValue(w * 0.0075f, 7f, 10f))
}

private fun drawPearl(canvas: Canvas, cx: Float, cy: Float, r: Float) {
    softShadowCircle(canvas, cx, cy, r, 0xFFAF607A.toInt(), 0.25f, 5f, 0f, 3f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = radialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.6f, intArrayOf(0xFFFFFAF7.toInt(), 0xFFF8D8E1.toInt(), 0xFFEFB3C5.toInt()), floatArrayOf(0f, 0.6f, 1f))
    p.alpha = 220
    canvas.drawCircle(cx, cy, r, p)
}

private fun drawDecorHeart(canvas: Canvas, cx: Float, cy: Float, width: Float, alpha: Float) {
    val s = width / 200f
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(-13f)
    canvas.scale(s, s)
    canvas.translate(-100f, -90f)
    val path = Path().apply {
        moveTo(100f, 162f)
        cubicTo(72f, 138f, 24f, 108f, 24f, 62f)
        cubicTo(24f, 35f, 46f, 17f, 73f, 17f)
        cubicTo(90f, 17f, 104f, 26f, 111f, 41f)
        cubicTo(118f, 26f, 132f, 17f, 149f, 17f)
        cubicTo(176f, 17f, 199f, 35f, 199f, 80f)
        cubicTo(199f, 126f, 151f, 156f, 100f, 180f)
        close()
    }
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = cssGradient(24f, 17f, 185f, 175f, 135f, intArrayOf(withAlpha(0xFFFFE4EC.toInt(), alpha), withAlpha(0xFFF8C3D4.toInt(), alpha), withAlpha(0xFFF1A8C0.toInt(), alpha)), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawPath(path, p)
    canvas.drawPath(path, strokePaint(withAlpha(Color.WHITE, alpha * 0.5f), 2f))
    canvas.save()
    canvas.rotate(-32f, 64f, 48f)
    canvas.drawOval(RectF(44f, 38f, 84f, 58f), fillPaint(withAlpha(Color.WHITE, alpha * 0.48f)))
    canvas.restore()
    canvas.restore()
}

private fun drawDecorFlower(canvas: Canvas, cx: Float, cy: Float, width: Float, alpha: Float) {
    val s = width / 80f
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(-12f)
    canvas.scale(s, s)
    canvas.translate(-40f, -40f)
    val petalP = fillPaint(withAlpha(0xFFFFD5E2.toInt(), alpha))
    val stroke = strokePaint(withAlpha(Color.WHITE, alpha * 0.5f), 1.2f)
    for (k in 0 until 5) {
        canvas.save()
        canvas.rotate(k * 72f, 40f, 40f)
        canvas.drawOval(RectF(27.5f, 3.5f, 52.5f, 34.5f), petalP)
        canvas.drawOval(RectF(27.5f, 3.5f, 52.5f, 34.5f), stroke)
        canvas.restore()
    }
    canvas.drawCircle(40f, 40f, 11f, fillPaint(withAlpha(0xFFFFE8C4.toInt(), alpha)))
    canvas.drawCircle(40f, 40f, 11f, stroke)
    canvas.save()
    canvas.rotate(-28f, 36f, 36f)
    canvas.drawOval(RectF(32f, 33.6f, 40f, 38.4f), fillPaint(withAlpha(Color.WHITE, alpha * 0.55f)))
    canvas.restore()
    canvas.restore()
}

internal fun SnapView.drawStageContent(canvas: Canvas, now: Long, export: Boolean) {
    if (!export) {
        if (stageDecorCache == null) stageDecorCache = buildStageDecorCache()
        val cache = stageDecorCache
        if (cache != null) {
            canvas.drawBitmap(cache, null, RectF(0f, 0f, stageW, stageH), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            drawStageDecor(canvas, stageW, stageH, false)
        }
    } else {
        drawStageDecor(canvas, stageW, stageH, true)
    }

    val cameraOnTop = camDragActive
    val camCenter = effectiveCameraCenter(now)
    if (!cameraOnTop && cameraPos != null && layout.camW > 0f) {
        drawWallCamera(canvas, camCenter, now, false)
    }

    val sorted = photos.sortedBy { it.z }
    for (p in sorted) {
        if (photoDragActive && photoTouchId == p.id) continue
        drawPhotoItem(canvas, p, now, export)
    }
    for (job in printJobs) drawPrintJob(canvas, job, now, export)
    if (photoDragActive) {
        photos.find { it.id == photoTouchId }?.let { drawPhotoItem(canvas, it, now, export) }
    }
    if (cameraOnTop && cameraPos != null && layout.camW > 0f) {
        drawWallCamera(canvas, camCenter, now, true)
    }
    if (!export && flashStart > 0L) drawWallFlash(canvas, now)
}

private fun SnapView.drawWallCamera(canvas: Canvas, center: android.graphics.PointF, now: Long, onTop: Boolean) {
    val camW = layout.camW
    if (camW <= 0f) return
    val floatDy = cameraFloatDy(now)
    val floatRot = cameraFloatRot(now)
    val rot = CAMERA_TILT + (if (camDragActive) camTilt else 0f)
    val shootT = if (shutterStart > 0L && now - shutterStart < 620L) (now - shutterStart) / 620f else -1f
    val enterMs = now - phaseStart
    var eDy = 0f
    var eScale = 1f
    var eRot = 0f
    var alpha = 1f
    if (enterMs in 0 until 850L) {
        val t = (enterMs / 850f).coerceIn(0f, 1f)
        val e = springEnter.getInterpolation(t)
        eDy = keyframe(e, floatArrayOf(0f, 0.62f, 1f), floatArrayOf(30f, -6f, 0f))
        eScale = keyframe(e, floatArrayOf(0f, 0.62f, 1f), floatArrayOf(0.84f, 1.028f, 1f))
        eRot = keyframe(e, floatArrayOf(0f, 0.62f, 1f), floatArrayOf(-3f, 0.8f, 0f))
        alpha = if (t < 0.45f) t / 0.45f else 1f
    }
    drawCameraDesign(
        canvas = canvas,
        cx = center.x,
        cy = center.y + floatDy,
        camW = camW,
        rotationDeg = rot,
        floatRot = floatRot,
        enterDy = eDy,
        enterScale = eScale,
        enterRot = eRot,
        shootingT = shootT,
        demo = false,
        interactive = true,
        now = now,
        pressShutter = pressKey == "shutter",
        wakeRequesting = cameraStatus == CameraStatus.REQUESTING,
        alpha = alpha,
    )
}

private val springEnter = PathInterpolator(0.2f, 1.3f, 0.35f, 1f)

internal fun SnapView.drawCameraDesign(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    camW: Float,
    rotationDeg: Float,
    floatRot: Float = 0f,
    enterDy: Float = 0f,
    enterScale: Float = 1f,
    enterRot: Float = 0f,
    shootingT: Float = -1f,
    demo: Boolean = false,
    interactive: Boolean = false,
    now: Long = 0L,
    pressShutter: Boolean = false,
    wakeRequesting: Boolean = false,
    alpha: Float = 1f,
) {
    val H = 300f * CAMERA_ASPECT
    val s = camW / 300f
    val dragging = interactive && camDragActive
    val shoot = if (shootingT in 0f..1f) shootingT else -1f
    val su = if (shoot >= 0f) shootEase.getInterpolation(shoot) else 0f
    val ku = if (shoot >= 0f) kickEase.getInterpolation(shoot) else 0f
    val kick = if (shoot >= 0f) keyframe(ku, floatArrayOf(0f, 0.16f, 0.42f, 0.70f, 1f), floatArrayOf(0f, 3f, -3f, 1f, 0f)) else 0f
    val kickSc = if (shoot >= 0f) keyframe(ku, floatArrayOf(0f, 0.16f, 0.42f, 0.70f, 1f), floatArrayOf(1f, 0.985f, 1.012f, 0.997f, 1f)) else 1f
    val barrelSc = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.18f, 0.46f, 0.72f, 1f), floatArrayOf(1f, 0.9f, 1.035f, 0.994f, 1f)) else 1f
    val barrelRot = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.18f, 0.46f, 0.72f, 1f), floatArrayOf(0f, -7f, 4f, -1f, 0f)) else 0f
    val bladeRot = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.32f, 1f), floatArrayOf(0f, 34f, 58f)) else 0f
    val bladeSc = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.32f, 1f), floatArrayOf(1f, 0.8f, 1f)) else 1f
    val glassBright = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.22f, 0.55f, 1f), floatArrayOf(0f, 1f, 0.15f, 0f)) else 0f
    val ringBright = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.2f, 0.48f, 1f), floatArrayOf(0f, -0.4f, 0.4f, 0f)) else 0f
    val ringSc = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.2f, 0.48f, 1f), floatArrayOf(1f, 0.985f, 1.018f, 1f)) else 1f
    val flashF = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.16f, 0.42f, 1f), floatArrayOf(0f, 1f, 0.25f, 0f)) else 0f
    val shutSc = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.14f, 0.36f, 0.55f, 1f), floatArrayOf(1f, 0.9f, 1.04f, 0.99f, 1f)) else 1f
    val shutDy = if (shoot >= 0f) keyframe(su, floatArrayOf(0f, 0.14f, 0.36f, 0.55f, 1f), floatArrayOf(0f, 1f, 0f, 0f, 0f)) else 0f

    canvas.save()
    var layer = false
    if (alpha < 0.999f) {
        canvas.saveLayerAlpha(cx - camW * 1.15f, cy - camW * 1.15f, cx + camW * 1.15f, cy + camW * 1.2f + 40f, (alpha.coerceIn(0f, 1f) * 255f).toInt())
        layer = true
    }
    val extraScale = (if (dragging) 1.04f else 1f) * enterScale * kickSc
    canvas.translate(cx, cy + enterDy + kick * s)
    canvas.rotate(rotationDeg + floatRot + enterRot)
    canvas.scale(s * extraScale, s * extraScale)
    canvas.translate(-150f, -H / 2f)

    val faceX = 13f
    val faceY = 12f
    val faceW = 274f
    val faceH = H - 34f

    // Grip bulge behind the right edge.
    softShadowRR(canvas, 267f, 74f, 305f, 196f, 19f, 0xFFA04C6A.toInt(), 0.32f, 16f, 6f, 12f)
    val gripP = Paint(Paint.ANTI_ALIAS_FLAG)
    gripP.shader = cssGradient(267f, 74f, 305f, 196f, 150f, intArrayOf(0xFFFFD4E1.toInt(), 0xFFF9AAC4.toInt(), 0xFFEC89AC.toInt()), floatArrayOf(0f, 0.45f, 1f))
    canvas.drawRoundRect(267f, 74f, 305f, 196f, 19f, 19f, gripP)
    canvas.drawRoundRect(272f, 82f, 300f, 188f, 14f, 14f, strokePaint(withAlpha(Color.WHITE, 0.28f), 2f))

    // Body shadow + clay body.
    softShadowRR(canvas, 0f, 0f, 300f, H, 48f, 0xFF9E4C69.toInt(), if (dragging) 0.6f else 0.48f, 42f, 0f, if (dragging) 40f else 28f)
    val bodyP = Paint(Paint.ANTI_ALIAS_FLAG)
    bodyP.shader = cssGradient(0f, 0f, 300f, H, 152f, intArrayOf(0xFFFFD9E4.toInt(), 0xFFFBB5CB.toInt(), 0xFFF59FBD.toInt(), 0xFFEA86AA.toInt()), floatArrayOf(0f, 0.34f, 0.64f, 1f))
    canvas.drawRoundRect(0f, 0f, 300f, H, 48f, 48f, bodyP)
    canvas.clipRR(0f, 0f, 300f, H, 48f) {
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        sheen.shader = radialGradient(72f, 22f, 150f, intArrayOf(withAlpha(Color.WHITE, 0.62f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 1f))
        canvas.drawRect(0f, 0f, 300f, H, sheen)
        val shade = Paint(Paint.ANTI_ALIAS_FLAG)
        shade.shader = cssGradient(0f, 0f, 300f, H, 152f, intArrayOf(withAlpha(0xFFAF4C70.toInt(), 0f), withAlpha(0xFFAF4C70.toInt(), 0.24f)))
        canvas.drawRect(0f, 0f, 300f, H, shade)
    }
    val bodyRim = Paint(Paint.ANTI_ALIAS_FLAG)
    bodyRim.style = Paint.Style.STROKE
    bodyRim.strokeWidth = 2f
    bodyRim.shader = cssGradient(0f, 0f, 0f, H, 180f, intArrayOf(withAlpha(Color.WHITE, 0.72f), withAlpha(Color.WHITE, 0f)))
    canvas.drawRoundRect(1f, 1f, 299f, H - 1f, 47f, 47f, bodyRim)

    // Creamy clay face panel.
    softShadowRR(canvas, faceX, faceY, faceX + faceW, faceY + faceH, 37f, 0xFFA4556E.toInt(), 0.18f, 5f, 0f, 3f)
    val faceP = Paint(Paint.ANTI_ALIAS_FLAG)
    faceP.shader = cssGradient(faceX, faceY, faceX + faceW, faceY + faceH, 155f, intArrayOf(0xFFFFFDF9.toInt(), 0xFFFFF6F1.toInt(), 0xFFFFE9EB.toInt()), floatArrayOf(0f, 0.48f, 1f))
    canvas.drawRoundRect(faceX, faceY, faceX + faceW, faceY + faceH, 37f, 37f, faceP)
    canvas.clipRR(faceX, faceY, faceX + faceW, faceY + faceH, 37f) {
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        sheen.shader = radialGradient(faceX + faceW * 0.26f, faceY + faceH * 0.08f, faceW * 1.1f, intArrayOf(withAlpha(Color.WHITE, 0.75f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.55f))
        canvas.drawRect(faceX, faceY, faceX + faceW, faceY + faceH, sheen)
        val shade = Paint(Paint.ANTI_ALIAS_FLAG)
        shade.shader = cssGradient(faceX, faceY, faceX + faceW, faceY + faceH, 155f, intArrayOf(withAlpha(0xFFE192A8.toInt(), 0f), withAlpha(0xFFE192A8.toInt(), 0.22f)))
        canvas.drawRect(faceX, faceY, faceX + faceW, faceY + faceH, shade)
    }
    val faceRim = Paint(Paint.ANTI_ALIAS_FLAG)
    faceRim.style = Paint.Style.STROKE
    faceRim.strokeWidth = 1.6f
    faceRim.shader = cssGradient(faceX, faceY, faceX + faceW, faceY + faceH, 180f, intArrayOf(withAlpha(Color.WHITE, 0.9f), withAlpha(Color.WHITE, 0.15f)))
    canvas.drawRoundRect(faceX + 1f, faceY + 1f, faceX + faceW - 1f, faceY + faceH - 1f, 36f, 36f, faceRim)

    // Flash.
    val fx = faceX + 20f
    val fy = faceY + 16f
    val fw = 46f
    val fh = 23f
    softShadowRR(canvas, fx, fy, fx + fw, fy + fh, fh / 2f, 0xFF9E6A58.toInt(), 0.28f, 6f, 0f, 4f)
    if (flashF > 0f) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = radialGradient(fx + fw / 2f, fy + fh / 2f, 30f + 24f * flashF, intArrayOf(withAlpha(0xFFFFF7E0.toInt(), 0.95f * flashF), withAlpha(0xFFFFF3D4.toInt(), 0.45f * flashF), withAlpha(0xFFFFF3D4.toInt(), 0f)), floatArrayOf(0f, 0.45f, 1f))
        canvas.drawCircle(fx + fw / 2f, fy + fh / 2f, 30f + 24f * flashF, glow)
    }
    val fp = Paint(Paint.ANTI_ALIAS_FLAG)
    fp.shader = cssGradient(fx, fy, fx, fy + fh, 180f, intArrayOf(0xFFFFFEF7.toInt(), 0xFFFFF2D8.toInt(), 0xFFFFE2B2.toInt()), floatArrayOf(0f, 0.48f, 1f))
    canvas.drawRoundRect(fx, fy, fx + fw, fy + fh, fh / 2f, fh / 2f, fp)
    for (dx in intArrayOf(-6, 0, 6)) {
        canvas.drawRoundRect(fx + fw / 2f + dx - 0.8f, fy + fh * 0.23f, fx + fw / 2f + dx + 0.8f, fy + fh * 0.77f, 0.8f, 0.8f, fillPaint(withAlpha(0xFFD1A06E.toInt(), 0.38f)))
    }
    if (flashF > 0f) {
        canvas.drawRoundRect(fx, fy, fx + fw, fy + fh, fh / 2f, fh / 2f, fillPaint(withAlpha(Color.WHITE, 0.75f * flashF)))
    }

    // Heart emboss.
    canvas.save()
    canvas.translate(faceX + 119f + 7.5f, faceY + 17f + 7.5f)
    canvas.rotate(-10f)
    drawHeartIcon(canvas, 0f, 0f, 15f, withAlpha(0xFFF7B0C6.toInt(), 0.85f))
    canvas.restore()

    // Big clay lens (face-relative left 10, top 52, 138 x 138).
    val lensCx = faceX + 79f
    val lensCy = faceY + 121f
    canvas.save()
    canvas.translate(lensCx, lensCy)
    softShadowCircle(canvas, 0f, 12f, 67f, 0xFF984261.toInt(), if (dragging) 0.5f else 0.4f, 18f, 0f, 11f)
    canvas.save()
    canvas.scale(ringSc, ringSc)
    val outerP = Paint(Paint.ANTI_ALIAS_FLAG)
    outerP.shader = radialGradient(-20f, -28f, 100f, intArrayOf(0xFFFFF6F9.toInt(), 0xFFFFDBE6.toInt(), 0xFFF8AEC7.toInt(), 0xFFE98CAE.toInt(), 0xFFF3A5C0.toInt()), floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f))
    canvas.drawCircle(0f, 0f, 69f, outerP)
    canvas.clipRR(-69f, -69f, 69f, 69f, 69f) {
        val ringSheen = Paint(Paint.ANTI_ALIAS_FLAG)
        ringSheen.shader = cssGradient(-69f, -69f, 69f, 69f, 150f, intArrayOf(withAlpha(Color.WHITE, 0.5f), withAlpha(Color.WHITE, 0f), withAlpha(0xFFA33E62.toInt(), 0.22f)), floatArrayOf(0f, 0.36f, 1f))
        canvas.drawRect(-72f, -72f, 72f, 72f, ringSheen)
        if (ringBright > 0f) canvas.drawCircle(0f, 0f, 66f, fillPaint(withAlpha(Color.WHITE, 0.16f * ringBright)))
    }
    canvas.drawCircle(0f, 0f, 65.5f, strokePaint(withAlpha(Color.WHITE, 0.35f), 1.3f))
    // Lens ticks.
    softShadowCircle(canvas, -32f, -55.5f, 2.5f, 0xFF965A5F.toInt(), 0.35f, 3f, 0f, 2f)
    canvas.drawCircle(-32f, -55.5f, 2.5f, fillPaint(withAlpha(Color.WHITE, 0.84f)))
    softShadowCircle(canvas, 37.5f, 54.1f, 2.5f, 0xFF965A5F.toInt(), 0.35f, 3f, 0f, 2f)
    canvas.drawCircle(37.5f, 54.1f, 2.5f, fillPaint(withAlpha(Color.WHITE, 0.84f)))
    canvas.restore()

    // Barrel.
    canvas.save()
    canvas.rotate(barrelRot)
    canvas.scale(barrelSc, barrelSc)
    softShadowCircle(canvas, 0f, 6f, 54f, 0xFF4F2237.toInt(), 0.45f, 9f, 0f, 5f)
    val barrelP = Paint(Paint.ANTI_ALIAS_FLAG)
    barrelP.shader = SweepGradient(0f, 0f, intArrayOf(0xFF5D3F52.toInt(), 0xFFA5768E.toInt(), 0xFF4B3142.toInt(), 0xFF8F647B.toInt(), 0xFF3E2A3A.toInt(), 0xFFA87A91.toInt(), 0xFF5D3F52.toInt()), floatArrayOf(0f, 0.14f, 0.28f, 0.42f, 0.56f, 0.69f, 1f))
    canvas.drawCircle(0f, 0f, 55.9f, barrelP)
    canvas.drawCircle(0f, 0f, 51.5f, strokePaint(withAlpha(0xFF1E1018.toInt(), 0.4f), 2f))
    canvas.drawCircle(0f, 0f, 52.3f, strokePaint(withAlpha(Color.WHITE, 0.12f), 1.4f))
    canvas.restore()

    // Blades.
    canvas.save()
    canvas.rotate(bladeRot)
    canvas.scale(bladeSc, bladeSc)
    val bladeP = Paint(Paint.ANTI_ALIAS_FLAG)
    bladeP.shader = SweepGradient(0f, 0f, intArrayOf(0xFF4A3448.toInt(), 0xFF2A1D2C.toInt(), 0xFF594253.toInt(), 0xFF4A3448.toInt(), 0xFF2A1D2C.toInt(), 0xFF594253.toInt(), 0xFF4A3448.toInt()), floatArrayOf(0f, 0.09f, 0.17f, 0.33f, 0.42f, 0.5f, 0.66f))
    canvas.drawCircle(0f, 0f, 38.6f, bladeP)
    canvas.restore()

    // Glass.
    canvas.clipRR(-38.6f, -38.6f, 38.6f, 38.6f, 38.6f) { }
    canvas.save()
    canvas.clipPath(Path().apply { addCircle(0f, 0f, 38.6f, Path.Direction.CW) })
    val glassP = Paint(Paint.ANTI_ALIAS_FLAG)
    glassP.shader = radialGradient(0f, 0f, 38.6f, intArrayOf(0xFF82567A.toInt(), 0xFF321F33.toInt(), 0xFF1D1320.toInt(), 0xFF120B15.toInt()), floatArrayOf(0f, 0.48f, 0.78f, 1f))
    canvas.drawRect(-40f, -40f, 40f, 40f, glassP)
    val hlP = Paint(Paint.ANTI_ALIAS_FLAG)
    hlP.shader = radialGradient(-12f, -14f, 30f, intArrayOf(withAlpha(Color.WHITE, 0.78f), withAlpha(Color.WHITE, 0.2f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.3f, 1f))
    canvas.drawCircle(-12f, -14f, 30f, hlP)
    val pinkGlow = Paint(Paint.ANTI_ALIAS_FLAG)
    pinkGlow.shader = radialGradient(13f, 17f, 26f, intArrayOf(withAlpha(0xFFFFA6CC.toInt(), 0.5f), withAlpha(0xFFFFA6CC.toInt(), 0f)))
    canvas.drawCircle(13f, 17f, 26f, pinkGlow)
    // Conic sheen in the glass.
    val sheenP = Paint(Paint.ANTI_ALIAS_FLAG)
    sheenP.shader = SweepGradient(0f, 0f, intArrayOf(withAlpha(Color.WHITE, 0.08f), withAlpha(Color.BLACK, 0.16f), withAlpha(Color.TRANSPARENT, 0f), withAlpha(Color.WHITE, 0.08f), withAlpha(Color.BLACK, 0.16f), withAlpha(Color.TRANSPARENT, 0f), withAlpha(Color.WHITE, 0.08f)), floatArrayOf(0f, 0.08f, 0.2f, 0.34f, 0.42f, 0.54f, 0.68f))
    sheenP.alpha = 160
    canvas.drawCircle(0f, 0f, 38.6f, sheenP)
    if (glassBright > 0f) canvas.drawCircle(0f, 0f, 38.6f, fillPaint(withAlpha(Color.WHITE, 0.55f * glassBright)))
    // Glints breathe softly.
    val breathe = (sin((now / 1000f) * (2.0 * Math.PI / 6.5) + 0.2).toFloat() + 1f) / 2f
    canvas.save()
    canvas.translate(-10f, -12f)
    canvas.rotate(-28f - 3f * breathe)
    canvas.scale(0.96f + 0.05f * breathe, 0.96f + 0.05f * breathe)
    canvas.drawOval(RectF(-14f, -8.5f, 14f, 8.5f), fillPaint(withAlpha(Color.WHITE, 0.7f + 0.16f * breathe)))
    canvas.restore()
    canvas.save()
    canvas.translate(11f, 14.5f)
    canvas.rotate(-20f)
    canvas.drawOval(RectF(-5.5f, -3.5f, 5.5f, 3.5f), fillPaint(withAlpha(0xFFFFE7F2.toInt(), 0.5f)))
    canvas.restore()
    canvas.restore()
    canvas.drawCircle(0f, 0f, 38.6f, strokePaint(withAlpha(0xFF190E17.toInt(), 0.6f), 2f))
    canvas.restore()

    // Viewfinder (face-relative left 163, top 36, 100 x 100, padding 7).
    val vx = faceX + 163f
    val vy = faceY + 36f
    val vs = 100f
    softShadowRR(canvas, vx, vy, vx + vs, vy + vs, 18f, 0xFF90425E.toInt(), 0.4f, 10f, 0f, 6f)
    val vp = Paint(Paint.ANTI_ALIAS_FLAG)
    vp.shader = cssGradient(vx, vy, vx + vs, vy + vs, 150f, intArrayOf(0xFFFFFAF6.toInt(), 0xFFFFECEF.toInt(), 0xFFF9CDDB.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(vx, vy, vx + vs, vy + vs, 18f, 18f, vp)
    canvas.drawRoundRect(vx + 1f, vy + 1f, vx + vs - 1f, vy + vs - 1f, 17f, 17f, strokePaint(withAlpha(Color.WHITE, 0.8f), 1.4f))
    val il = vx + 7f
    val it = vy + 7f
    val iw = 86f
    val ih = 86f
    val ir = 11f
    softShadowRR(canvas, il, it, il + iw, it + ih, ir, 0xFF1E0F18.toInt(), 0.45f, 6f, 0f, 3f)
    canvas.drawRoundRect(il, it, il + iw, it + ih, ir, ir, fillPaint(0xFF3C2838.toInt()))
    canvas.clipRR(il, it, il + iw, it + ih, ir) {
        if (demo) {
            drawDemoViewfinder(canvas, il, it, iw, ih, now)
        } else if (frameBitmap != null) {
            canvas.drawBitmap(frameBitmap!!, null, RectF(il, it, il + iw, it + ih), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        sheen.shader = cssGradient(il, it, il + iw, it + ih, 132f, intArrayOf(withAlpha(Color.WHITE, 0.34f), withAlpha(Color.WHITE, 0.08f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.22f, 0.42f))
        canvas.drawRect(il, it, il + iw, it + ih, sheen)
        val dark = Paint(Paint.ANTI_ALIAS_FLAG)
        dark.shader = cssGradient(il, it, il, it + ih, 180f, intArrayOf(withAlpha(0xFF321826.toInt(), 0f), withAlpha(0xFF321826.toInt(), 0f), withAlpha(0xFF321826.toInt(), 0.2f)), floatArrayOf(0f, 0.68f, 1f))
        canvas.drawRect(il, it, il + iw, it + ih, dark)
        canvas.drawRoundRect(il + 1f, it + 1f, il + iw - 1f, it + ih - 1f, ir - 1f, ir - 1f, strokePaint(withAlpha(0xFF3A2133.toInt(), 0.65f), 2f))
        // Viewfinder corner marks.
        val m = strokePaint(withAlpha(Color.WHITE, 0.8f), 1.5f)
        val insetM = iw * 0.09f
        val len = iw * 0.13f
        val l0 = il + insetM; val t0 = it + insetM; val r0 = il + iw - insetM; val b0 = it + ih - insetM
        canvas.drawLine(l0, t0, l0 + len, t0, m); canvas.drawLine(l0, t0, l0, t0 + len, m)
        canvas.drawLine(r0, t0, r0 - len, t0, m); canvas.drawLine(r0, t0, r0, t0 + len, m)
        canvas.drawLine(l0, b0, l0 + len, b0, m); canvas.drawLine(l0, b0, l0, b0 - len, m)
        canvas.drawLine(r0, b0, r0 - len, b0, m); canvas.drawLine(r0, b0, r0, b0 - len, m)
        if (!demo && interactive && cameraStatus == CameraStatus.LIVE && frameBitmap != null) {
            val badgeFont = max(6f, 7f * s) / s
            val bp = textPaint(Fonts.nunito(800), badgeFont, 0xFFFFF7F5.toInt(), 0.07f)
            val label = "LIVE"
            val tw = bp.measureText(label)
            val dotD = max(4f, 4.5f * s) / s
            val bh = badgeFont * 1.45f
            val bwid = 4f / s + dotD + 3f / s + tw + 5f / s
            val bl = il + iw * 0.12f
            val bb = it + ih * 0.91f
            val bt = bb - bh
            canvas.drawRoundRect(bl, bt, bl + bwid, bb, bh / 2f, bh / 2f, fillPaint(withAlpha(0xFF3B202F.toInt(), 0.6f)))
            val blink = ((sin((now / 1000f) * (2.0 * Math.PI / 2.2)).toFloat() + 1f) / 2f)
            canvas.drawCircle(bl + 4f / s + dotD / 2f, (bt + bb) / 2f, dotD * (0.41f + 0.09f * blink), fillPaint(withAlpha(0xFFFFA2C0.toInt(), 1f - 0.55f * blink)))
            canvas.drawText(label, bl + 4f / s + dotD + 3f / s, (bt + bb) / 2f - (bp.fontMetrics.ascent + bp.fontMetrics.descent) / 2f, bp)
        }
    }
    // Wake button over the viewfinder when the camera is not live.
    if (interactive && !demo && cameraStatus != CameraStatus.LIVE) {
        val wl = il + iw * 0.09f
        val wt = it + ih * 0.09f
        val wr = il + iw * 0.91f
        val wb = it + ih * 0.91f
        val pressed = pressKey == "wake"
        if (pressed) {
            canvas.save()
            canvas.translate((wl + wr) / 2f, (wt + wb) / 2f)
            canvas.scale(0.96f, 0.96f)
            canvas.translate(-(wl + wr) / 2f, -(wt + wb) / 2f)
        }
        softShadowRR(canvas, wl, wt, wr, wb, 8f, 0xFF1E0F18.toInt(), 0.4f, 6f, 0f, 4f)
        val wp = Paint(Paint.ANTI_ALIAS_FLAG)
        wp.shader = cssGradient(wl, wt, wr, wb, 160f, intArrayOf(0xFFFFF9F5.toInt(), 0xFFFFE0E9.toInt()))
        canvas.drawRoundRect(wl, wt, wr, wb, 8f, 8f, wp)
        canvas.drawRoundRect(wl + 0.7f, wt + 0.7f, wr - 0.7f, wb - 0.7f, 7.5f, 7.5f, strokePaint(withAlpha(Color.WHITE, 0.85f), 1.2f))
        val iconSize = 15f / s
        val fontDesign = max(7f, 8f * s) / s
        val label = if (wakeRequesting) "waking…" else "wake camera"
        val lp = textPaint(Fonts.nunito(900), fontDesign, 0xFF8A4360.toInt())
        val gap = 3f / s
        val totalH = iconSize + gap + fontDesign * 1.15f
        val midX = (wl + wr) / 2f
        val midY = (wt + wb) / 2f
        drawCameraGlyph(canvas, midX, midY - totalH / 2f + iconSize / 2f, iconSize, 0xFF8A4360.toInt(), 0xFFFFF6F2.toInt())
        drawTextCentered(canvas, label, midX, midY - totalH / 2f + iconSize + gap - lp.fontMetrics.ascent, lp)
        if (pressed) canvas.restore()
    }

    // Brand.
    canvas.save()
    canvas.translate(faceX + 165f, faceY + 140f)
    canvas.rotate(-1.5f)
    val brandP = textPaint(Fonts.fraunces(750), 25f, 0xFFC16E90.toInt(), 0.0f)
    canvas.drawText("SNAP!", 0.7f, 20.5f + 1f, fillPaint(withAlpha(Color.WHITE, 0.85f)))
    canvas.drawText("SNAP!", 0f, 20.5f, brandP)
    val subP = textPaint(Fonts.fraunces(500, italic = true), 9f, 0xFFC999A8.toInt(), 0.02f)
    canvas.drawText("little moments", 2f, 20.5f + 13f, subP)
    canvas.restore()

    // Status LEDs.
    val ledX = faceX + 168f
    val ledY = faceY + 193f
    val pulse = (sin((now / 1000f) * (2.0 * Math.PI / 3.4)).toFloat() + 1f) / 2f
    val glowP = Paint(Paint.ANTI_ALIAS_FLAG)
    glowP.shader = radialGradient(ledX + 3.5f, ledY + 3.5f, 10f, intArrayOf(withAlpha(0xFFF57EA1.toInt(), 0.55f + 0.25f * pulse), withAlpha(0xFFF57EA1.toInt(), 0f)))
    canvas.drawCircle(ledX + 3.5f, ledY + 3.5f, 10f, glowP)
    val ledP = Paint(Paint.ANTI_ALIAS_FLAG)
    ledP.shader = radialGradient(ledX + 2.2f, ledY + 2.2f, 5f, intArrayOf(0xFFFFD0DF.toInt(), 0xFFF278A0.toInt(), 0xFFC8547C.toInt()), floatArrayOf(0f, 0.6f, 1f))
    ledP.alpha = (175 + 80 * pulse).toInt()
    canvas.drawCircle(ledX + 3.5f, ledY + 3.5f, 3.5f, ledP)
    canvas.drawCircle(ledX + 3.5f + 12f, ledY + 3.5f, 2f, fillPaint(0xFFE7AFC0.toInt()))
    canvas.drawCircle(ledX + 3.5f + 20f, ledY + 3.5f, 2f, fillPaint(0xFFE7AFC0.toInt()))

    // Charms.
    canvas.save()
    canvas.translate(faceX + 13f + 10.5f, faceY + faceH - 13f - 10.5f)
    canvas.rotate(-14f)
    softShadowCircle(canvas, 0.8f, 1.6f, 8f, 0xFFAD5D76.toInt(), 0.3f, 4f, 0f, 2f)
    drawHeartIcon(canvas, 0f, 0f, 21f, 0xFFF392B3.toInt())
    canvas.restore()
    canvas.save()
    canvas.translate(faceX + 41f + 6f, faceY + faceH - 10f - 6f)
    canvas.rotate(12f)
    drawStarIcon(canvas, 0f, 0f, 12f, 0xFFFFD1A3.toInt())
    canvas.restore()

    // Printer slot.
    val sx = 79f
    val sy = H - 34f
    val sw = 142f
    val sh = 20f
    softShadowRR(canvas, sx, sy, sx + sw, sy + sh, 10f, 0xFF853654.toInt(), 0.38f, 8f, 0f, 4f)
    val slotP = Paint(Paint.ANTI_ALIAS_FLAG)
    slotP.shader = cssGradient(sx, sy, sx, sy + sh, 180f, intArrayOf(0xFFFFD8E3.toInt(), 0xFFF5A5C1.toInt(), 0xFFE98CB0.toInt()), floatArrayOf(0f, 0.45f, 1f))
    canvas.drawRoundRect(sx, sy, sx + sw, sy + sh, 10f, 10f, slotP)
    canvas.drawRoundRect(sx + 0.8f, sy + 0.8f, sx + sw - 0.8f, sy + sh - 0.8f, 9f, 9f, strokePaint(withAlpha(Color.WHITE, 0.55f), 1.2f))
    val ox = sx + 10f
    val oy = sy + 6f
    val openP = Paint(Paint.ANTI_ALIAS_FLAG)
    openP.shader = cssGradient(ox, oy, ox, oy + 8f, 180f, intArrayOf(0xFF472B3D.toInt(), 0xFF2B1926.toInt(), 0xFF593548.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(ox, oy, ox + 122f, oy + 8f, 4f, 4f, openP)
    canvas.drawRoundRect(sx + sw / 2f - 9f, sy + sh + 3f, sx + sw / 2f + 9f, sy + sh + 7f, 2f, 2f, fillPaint(withAlpha(Color.WHITE, 0.55f)))

    // Shutter mount + button.
    val mx = 217f
    val my = 1f
    softShadowRR(canvas, mx, my, mx + 72f, my + 40f, 20f, 0xFF8F3E5B.toInt(), 0.42f, 10f, 0f, 6f)
    val mountP = Paint(Paint.ANTI_ALIAS_FLAG)
    mountP.shader = cssGradient(mx, my, mx, my + 40f, 180f, intArrayOf(0xFFFFF8F4.toInt(), 0xFFFFE3EA.toInt(), 0xFFF7B6CC.toInt()), floatArrayOf(0f, 0.4f, 1f))
    canvas.drawRoundRect(mx, my, mx + 72f, my + 40f, 20f, 20f, mountP)

    val btnCx = 254f
    val btnCy = 18f
    val capPress = if (pressShutter) 0.9f else 1f
    val sc = shutSc * capPress
    val dy = shutDy * 56f * 0.17f + (if (pressShutter) 2f else 0f)
    canvas.save()
    canvas.translate(btnCx, btnCy + dy)
    canvas.scale(sc, sc)
    softShadowCircle(canvas, 0f, 9f, 27f, 0xFF8A3958.toInt(), 0.5f, 13f, 0f, 8f)
    canvas.drawCircle(0f, 3f, 28f, fillPaint(0xFFC9658B.toInt()))
    val btnP = Paint(Paint.ANTI_ALIAS_FLAG)
    btnP.shader = cssGradient(-28f, -28f, 28f, 28f, 150f, intArrayOf(0xFFFFF6F8.toInt(), 0xFFFFD3E0.toInt(), 0xFFF69FBD.toInt(), 0xFFE781A6.toInt()), floatArrayOf(0f, 0.35f, 0.72f, 1f))
    canvas.drawCircle(0f, 0f, 28f, btnP)
    canvas.drawCircle(0f, 0f, 27.2f, strokePaint(withAlpha(Color.WHITE, 0.75f), 1.3f))
    val capP = Paint(Paint.ANTI_ALIAS_FLAG)
    capP.shader = radialGradient(-6f, -8f, 24f, intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFDAE5.toInt(), 0xFFF79FBE.toInt(), 0xFFEA83A9.toInt()), floatArrayOf(0f, 0.24f, 0.56f, 1f))
    canvas.drawCircle(0f, 0f, 19f, capP)
    canvas.drawCircle(0f, 0f, 19f, strokePaint(withAlpha(0xFF7A2C4A.toInt(), 0.25f), 1.2f))
    canvas.restore()

    canvas.restore()
    if (layer) canvas.restore()
}

private fun drawDemoViewfinder(canvas: Canvas, l: Float, t: Float, w: Float, h: Float, now: Long) {
    val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    bg.shader = cssGradient(l, t, l, t + h, 180f, intArrayOf(0xFFFFEAE2.toInt(), 0xFFFFD7DC.toInt(), 0xFFF8BFD2.toInt()), floatArrayOf(0f, 0.46f, 1f))
    canvas.drawRect(l, t, l + w, t + h, bg)
    val sunX = l + w * 0.72f
    val sunY = t + h * 0.26f
    softShadowCircle(canvas, sunX, sunY, w * 0.12f, 0xFFFFE8B7.toInt(), 0.7f, 8f, 0f, 0f)
    val sunP = Paint(Paint.ANTI_ALIAS_FLAG)
    sunP.shader = radialGradient(sunX - w * 0.03f, sunY - w * 0.04f, w * 0.3f, intArrayOf(0xFFFFFCF0.toInt(), 0xFFFFE8B7.toInt(), 0xFFFFD091.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawCircle(sunX, sunY, w * 0.25f * 0.5f, sunP)
    canvas.drawRoundRect(l + w * 0.12f, t + h * 0.22f, l + w * 0.42f, t + h * 0.30f, 20f, 20f, fillPaint(withAlpha(0xFFFFFCF8.toInt(), 0.84f)))
    canvas.drawRoundRect(l + w * 0.55f, t + h * 0.42f, l + w * 0.75f, t + h * 0.50f, 20f, 20f, fillPaint(withAlpha(0xFFFFFCF8.toInt(), 0.6f)))
    val hill1 = Paint(Paint.ANTI_ALIAS_FLAG)
    hill1.shader = cssGradient(l, t + h * 0.4f, l + w, t + h, 180f, intArrayOf(0xFFF9ABC3.toInt(), 0xFFEF91B2.toInt()))
    canvas.drawOval(RectF(l - w * 0.78f, t + h * 0.68f, l + w * 0.84f, t + h * 1.38f), hill1)
    val hill2 = Paint(Paint.ANTI_ALIAS_FLAG)
    hill2.shader = cssGradient(l, t + h * 0.4f, l + w, t + h, 180f, intArrayOf(0xFFEC8CAE.toInt(), 0xFFDF789E.toInt()))
    canvas.drawOval(RectF(l + w * 0.26f, t + h * 0.76f, l + w * 1.30f, t + h * 1.46f), hill2)
    canvas.drawCircle(l + w * 0.18f, t + h * 0.16f, w * 0.035f, fillPaint(0xFFFFF7EC.toInt()))
    canvas.drawCircle(l + w * 0.62f, t + h * 0.76f, w * 0.024f, fillPaint(0xFFFFE2AC.toInt()))
}

internal fun SnapView.drawWallFlash(canvas: Canvas, now: Long) {
    val elapsed = now - flashStart
    if (elapsed < 0L || elapsed >= 440L) return
    val t = elapsed / 440f
    val alpha = keyframe(t, floatArrayOf(0f, 0.13f, 1f), floatArrayOf(0f, 1f, 0f))
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = radialGradient(stageW * 0.5f, stageH * 0.46f, max(stageW, stageH) * 0.75f, intArrayOf(withAlpha(0xFFFFFFFF.toInt(), 0.92f * alpha), withAlpha(0xFFFFF6F0.toInt(), 0.55f * alpha), withAlpha(0xFFFFF0EB.toInt(), 0f)), floatArrayOf(0f, 0.36f, 0.72f))
    canvas.drawRect(0f, 0f, stageW, stageH, p)
}

private fun SnapView.drawPaper(
    canvas: Canvas,
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    ps: Float,
    bitmap: android.graphics.Bitmap?,
    imageAlpha: Float,
    whiten: Float,
    shadowAlpha: Float,
    shadowDy: Float,
    drawShadow: Boolean = true,
) {
    val rad = 9f * ps
    if (drawShadow) softShadowRR(canvas, l, t, r, b, rad, 0xFF7C4052.toInt(), shadowAlpha, 24f * ps, 0f, shadowDy)
    val paperP = Paint(Paint.ANTI_ALIAS_FLAG)
    paperP.shader = cssGradient(l, t, r, b, 158f, intArrayOf(0xFFFFFEFC.toInt(), 0xFFFFFAF6.toInt(), 0xFFFDF2ED.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(l, t, r, b, rad, rad, paperP)
    canvas.drawRoundRect(l + 0.6f * ps, t + 0.6f * ps, r - 0.6f * ps, b - 0.6f * ps, rad, rad, strokePaint(withAlpha(Color.WHITE, 0.62f), 1f * ps))
    val pad = 10f * ps
    val il = l + pad
    val it = t + pad
    val ir = r - pad
    val ib = it + (r - l - 2f * pad)
    val irad = 4.5f * ps
    canvas.drawRoundRect(il, it, ir, ib, irad, irad, fillPaint(0xFFEFD3DA.toInt()))
    canvas.clipRR(il, it, ir, ib, irad) {
        if (bitmap != null && !bitmap.isRecycled) {
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            imgPaint.alpha = (imageAlpha.coerceIn(0f, 1f) * 255f).toInt()
            canvas.drawBitmap(bitmap, null, RectF(il, it, ir, ib), imgPaint)
            if (whiten > 0f) canvas.drawRect(il, it, ir, ib, fillPaint(withAlpha(Color.WHITE, whiten.coerceIn(0f, 1f))))
        }
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG)
        gloss.shader = cssGradient(il, it, ir, ib, 128f, intArrayOf(withAlpha(Color.WHITE, 0.22f), withAlpha(Color.WHITE, 0.05f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.18f, 0.34f))
        canvas.drawRect(il, it, ir, ib, gloss)
        val bottomGloss = Paint(Paint.ANTI_ALIAS_FLAG)
        bottomGloss.shader = cssGradient(il, it, il, ib, 180f, intArrayOf(withAlpha(0xFF3C1928.toInt(), 0f), withAlpha(0xFF3C1928.toInt(), 0.07f)), floatArrayOf(0.7f, 1f))
        canvas.drawRect(il, it, ir, ib, bottomGloss)
        canvas.drawRoundRect(il + 0.5f * ps, it + 0.5f * ps, ir - 0.5f * ps, ib - 0.5f * ps, irad, irad, strokePaint(withAlpha(Color.WHITE, 0.18f), 1f * ps))
    }
    canvas.drawRoundRect(il, it, ir, ib, irad, irad, strokePaint(withAlpha(0xFF743E50.toInt(), 0.12f), 1f * ps))
    // Caption: snap! + heart.
    val capCenterY = b - (47f * ps) / 2f
    val cp = textPaint(Fonts.fraunces(600, italic = true), 12f * ps, 0xFFD19DAB.toInt(), 0.01f)
    val tw = cp.measureText("snap!")
    val hs = 8f * ps
    val total = tw + 4f * ps + hs
    val sx0 = (l + r) / 2f - total / 2f
    canvas.drawText("snap!", sx0, baselineForCenter(cp, capCenterY), cp)
    drawHeartIcon(canvas, sx0 + tw + 4f * ps + hs / 2f, capCenterY, hs, withAlpha(0xFFEEA3BA.toInt(), 0.9f))
}

private fun SnapView.drawPhotoItem(canvas: Canvas, p: PhotoItem, now: Long, export: Boolean) {
    if (layout.photoW <= 0f) return
    val ps = layout.photoW / 166f
    val pw = layout.photoW
    val ph = layout.photoH
    val isDrag = photoDragActive && photoTouchId == p.id
    val clearStart = if (clearingAll) clearingAllStart else clearingStarts[p.id]
    var alpha = 1f
    var clearDy = 0f
    var clearScale = 1f
    var clearRot = 0f
    if (clearStart != null) {
        val t = ((now - clearStart) / 270f).coerceIn(0f, 1f)
        if (t >= 1f) return
        alpha = keyframe(t, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(1f, 0.7f, 0f))
        clearDy = keyframe(t, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(0f, -6f, 16f))
        clearScale = keyframe(t, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(1f, 0.94f, 0.55f))
        clearRot = keyframe(t, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(0f, -2f, -8f))
    }
    val cx = if (isDrag) photoCx else p.cx
    val cy = if (isDrag) photoCy else p.cy
    val rot = p.rotation + (if (isDrag) photoTilt else 0f) + clearRot
    val scale = (if (isDrag) 1.055f else 1f) * clearScale
    val settle = now - p.settleStart
    var innerDy = 0f
    var innerScale = 1f
    if (isDrag) {
        innerDy = -ph * 0.025f
        innerScale = 1.02f
    } else if (p.settleStart > 0L && settle in 0 until 430L) {
        val t = settle / 430f
        innerDy = keyframe(t, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(-4f, 1.5f, 0f))
        innerScale = keyframe(t, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1.03f, 0.992f, 1f))
    }
    canvas.save()
    if (alpha < 0.999f) {
        canvas.saveLayerAlpha(cx - pw * 1.2f, cy - ph * 1.35f, cx + pw * 1.2f, cy + ph * 1.5f, (alpha.coerceIn(0f, 1f) * 255f).toInt())
    }
    canvas.translate(cx, cy + clearDy)
    canvas.rotate(rot)
    canvas.scale(scale, scale)
    canvas.translate(0f, innerDy)
    canvas.scale(innerScale, innerScale)
    val pl = -pw / 2f
    val pt = -ph / 2f
    drawPaper(canvas, pl, pt, pl + pw, pt + ph, ps, p.bitmap, 1f, 0f, if (isDrag) 0.55f else 0.48f, if (isDrag) 34f * ps else 16f * ps)
    // Magnet pin.
    val mSize = max(24f, 34f * ps)
    val mTopOffset = max(12f, 16f * ps)
    val mCy = pt - mTopOffset + mSize / 2f
    var mScale = 1f
    var mRot = 0f
    var mAlpha = 1f
    if (p.settleStart > 0L && settle in 0 until 580L) {
        val t = settle / 580f
        mScale = keyframe(t, floatArrayOf(0f, 0.55f, 0.78f, 1f), floatArrayOf(0f, 1.2f, 0.94f, 1f))
        mRot = keyframe(t, floatArrayOf(0f, 0.55f, 0.78f, 1f), floatArrayOf(-24f, 8f, -3f, 0f))
        mAlpha = if (t < 0.3f) t / 0.3f else 1f
    }
    drawMagnet(canvas, p.magnet, 0f, mCy, mSize, mScale, mRot, mAlpha)
    // Delete control.
    if (!export && selectedId == p.id && clearStart == null) {
        val sizeD = max(28f, 29f * ps)
        val dl = pw / 2f - 7f * ps - sizeD
        val dt = pt + 7f * ps
        val dcx = dl + sizeD / 2f
        val dcy = dt + sizeD / 2f
        val pressed = pressKey == "delete:${p.id}"
        canvas.save()
        canvas.translate(dcx, dcy)
        if (pressed) canvas.scale(0.9f, 0.9f)
        softShadowCircle(canvas, 0f, 4f * ps, sizeD / 2f, 0xFF863B56.toInt(), 0.42f, 7f * ps, 0f, 4f * ps)
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        bp.shader = cssGradient(-sizeD / 2f, -sizeD / 2f, sizeD / 2f, sizeD / 2f, 160f, intArrayOf(0xFFFFFBF7.toInt(), 0xFFFFE4EB.toInt(), 0xFFF8C3D4.toInt()), floatArrayOf(0f, 0.55f, 1f))
        canvas.drawCircle(0f, 0f, sizeD / 2f, bp)
        canvas.drawCircle(0f, 0f, sizeD / 2f - 0.6f, strokePaint(withAlpha(Color.WHITE, 0.8f), 1.2f))
        drawCloseIcon(canvas, 0f, 0f, max(11f, 11f * ps), 0xFFB25B7A.toInt())
        canvas.restore()
    }
    if (alpha < 0.999f) canvas.restore()
    canvas.restore()
}

private fun SnapView.drawPrintJob(canvas: Canvas, job: PrintJob, now: Long, export: Boolean) {
    if (job.startTime <= 0L) return
    val elapsed = now - job.startTime
    if (elapsed < 0L) return
    val pw = layout.photoW
    val ph = layout.photoH
    if (pw <= 0f) return
    val ps = pw / 166f
    val startX = job.slotX - pw / 2f
    val startY = job.slotY - max(2f, pw * 0.016f)
    val hangY = startY + max(4f, pw * 0.03f)
    val targetX = job.targetCx - pw / 2f
    val targetY = job.targetCy - ph / 2f
    var tx = startX
    var ty = startY
    var rot = CAMERA_TILT
    var sc = 0.985f
    var reveal = 1f
    var imgAlpha = 1f
    var whiten = 0f
    if (elapsed < 820f) {
        val u = elapsed / 820f
        val e = printExtendInterp.getInterpolation(u)
        tx = keyframe(e, floatArrayOf(0f, 0.36f, 0.74f, 1f), floatArrayOf(startX, startX + 1.5f, startX - 1f, startX))
        ty = keyframe(e, floatArrayOf(0f, 0.36f, 0.74f, 1f), floatArrayOf(startY, startY + max(2f, pw * 0.012f), hangY, hangY))
        rot = keyframe(e, floatArrayOf(0f, 0.36f, 0.74f, 1f), floatArrayOf(CAMERA_TILT, CAMERA_TILT - 1.4f, CAMERA_TILT + 0.8f, 0f))
        sc = keyframe(e, floatArrayOf(0f, 0.36f, 1f), floatArrayOf(0.985f, 1f, 1f))
        reveal = printRevealInterp.getInterpolation(u).coerceIn(0f, 1f)
        imgAlpha = 0.04f + 0.32f * u
        whiten = 0.72f * (1f - 0.5f * u)
    } else if (elapsed < 1340f) {
        val u = (elapsed - 820f) / 520f
        tx = startX
        ty = keyframe(u, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(hangY, hangY + max(2f, pw * 0.018f), hangY + 1f))
        rot = keyframe(u, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(0f, 0.7f, 0f))
        sc = keyframe(u, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(1f, 0.997f, 1f))
        reveal = 1f
        imgAlpha = keyframe(u, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.36f, 0.86f, 1f))
        whiten = keyframe(u, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.55f, 0.18f, 0f))
    } else {
        val u = ((elapsed - 1340f) / 620f).coerceIn(0f, 1f)
        val e = printFlyInterp.getInterpolation(u)
        tx = keyframe(e, floatArrayOf(0f, 0.6f, 1f), floatArrayOf(startX, targetX, targetX))
        ty = keyframe(e, floatArrayOf(0f, 0.6f, 0.83f, 1f), floatArrayOf(hangY + 1f, targetY - max(5f, ph * 0.04f), targetY + 2.5f, targetY))
        rot = keyframe(e, floatArrayOf(0f, 0.6f, 0.83f, 1f), floatArrayOf(0f, job.rotation * 0.4f, job.rotation - 0.7f, job.rotation))
        sc = keyframe(e, floatArrayOf(0f, 0.6f, 0.83f, 1f), floatArrayOf(1f, 1.035f, 0.992f, 1f))
    }
    canvas.save()
    canvas.translate(tx, ty)
    canvas.rotate(rot)
    canvas.scale(sc, sc)
    canvas.clipRect(0f, 0f, pw, ph * reveal.coerceIn(0f, 1f))
    drawPaper(canvas, 0f, 0f, pw, ph, ps, job.bitmap, imgAlpha, whiten, 0.5f, 22f * ps)
    canvas.restore()
}
