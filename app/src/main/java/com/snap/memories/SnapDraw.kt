package com.snap.memories

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------
// App background
// ---------------------------------------------------------------------------

internal fun SnapView.drawAppBackground(canvas: Canvas, now: Long) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = cssGradient(0f, 0f, viewW, viewH, 162f, intArrayOf(0xFFFCEEF1.toInt(), 0xFFF8DFE7.toInt(), 0xFFF3D2DD.toInt()), floatArrayOf(0f, 0.5f, 1f))
    canvas.drawRect(0f, 0f, viewW, viewH, p)
    val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    hi.shader = radialGradient(viewW * 0.1f, viewH * 0.02f, viewW * 0.9f, intArrayOf(withAlpha(0xFFFFFBF7.toInt(), 0.85f), withAlpha(0xFFFFFBF7.toInt(), 0f)), floatArrayOf(0f, 0.6f))
    canvas.drawRect(0f, 0f, viewW, viewH, hi)
    val lo = Paint(Paint.ANTI_ALIAS_FLAG)
    lo.shader = radialGradient(viewW * 0.95f, viewH * 0.92f, viewW * 0.9f, intArrayOf(withAlpha(0xFFF0B9CC.toInt(), 0.55f), withAlpha(0xFFF0B9CC.toInt(), 0f)), floatArrayOf(0f, 0.6f))
    canvas.drawRect(0f, 0f, viewW, viewH, lo)
}

// ---------------------------------------------------------------------------
// Welcome screen
// ---------------------------------------------------------------------------

private class StepPlan(val num: Int, val layout: StaticLayout, val h: Float)

private class HelpPlan(
    val width: Float,
    val padH: Float,
    val padTop: Float,
    val padBottom: Float,
    val radius: Float,
    val iconW: Float,
    val iconH: Float,
    val gap: Float,
    val titleLayout: StaticLayout,
    val titleH: Float,
    val msgLayout: StaticLayout,
    val msgH: Float,
    val msgGap: Float,
    val topH: Float,
    val steps: List<StepPlan>,
    val stepGap: Float,
    val stepsTopGap: Float,
    val stepNumD: Float,
    val stepTextGap: Float,
    val hintLayout: StaticLayout?,
    val hintTopGap: Float,
    val retryW: Float,
    val retryH: Float,
    val retryTopGap: Float,
    val retryP: TextPaint,
    val totalH: Float,
    val compact: Boolean,
)

private class CopyPlan(
    val compact: Boolean,
    val eyebrowH: Float,
    val eyebrowMb: Float,
    val eyebrowP: TextPaint,
    val eyebrowW: Float,
    val titleSize: Float,
    val lineH: Float,
    val title1: TextPaint,
    val titleSoft: TextPaint,
    val titleHl: TextPaint,
    val titleMb: Float,
    val subLayout: StaticLayout,
    val subMb: Float,
    val hasError: Boolean,
    val help: HelpPlan?,
    val busy: Boolean,
    val btnLabel: String,
    val btnP: TextPaint,
    val btnW: Float,
    val btnH: Float,
    val btnFont: Float,
    val iconD: Float,
    val orbD: Float,
    val padL: Float,
    val padR: Float,
    val btnGap: Float,
    val privacyLayout: StaticLayout?,
    val privacyP: TextPaint,
    val privacyTop: Float,
    val actionsH: Float,
    val totalH: Float,
    val width: Float,
)

private fun helpInfoFor(status: CameraStatus): Triple<String, String, List<String>> = when (status) {
    CameraStatus.DENIED -> Triple(
        "The camera is feeling a little shy.",
        "Your phone did not allow camera access. That is easy to fix:",
        listOf(
            "Open your phone’s Settings app.",
            "Go to Apps, then find SNAP!.",
            "Choose Permissions, then set Camera to Allow.",
        ),
    )
    CameraStatus.NOT_FOUND -> Triple(
        "No camera found yet.",
        "This device does not report a camera. Check that a camera is turned on, then try again.",
        emptyList(),
    )
    CameraStatus.BUSY -> Triple(
        "Another app is using the camera.",
        "Close the other app that is using your camera. Then try again.",
        emptyList(),
    )
    else -> Triple(
        "The camera did not wake up.",
        "Check that your camera is free to use. Then try again.",
        emptyList(),
    )
}

private fun buildHelpPlan(status: CameraStatus, availW: Float, compact: Boolean): HelpPlan {
    val (title, message, stepTexts) = helpInfoFor(status)
    val hint: String? = when (status) {
        CameraStatus.DENIED -> "Come back here and press Try Again. If your phone asks again, tap Allow."
        CameraStatus.NOT_FOUND -> "On an emulator, check that a camera is enabled."
        CameraStatus.BUSY -> null
        else -> "If the problem stays, close SNAP! and open it again."
    }
    val w = min(availW, 520f)
    val padH = if (compact) 16f else 22f
    val padTop = if (compact) 16f else 20f
    val padBottom = if (compact) 18f else 22f
    val radius = if (compact) 26f else 30f
    val iconW = if (compact) 70f else 88f
    val iconH = if (compact) 56f else 68f
    val gap = if (compact) 10f else 14f
    val innerW = w - padH * 2f
    val textW = max(80f, innerW - iconW - gap)

    val titleP = textPaint(Fonts.fraunces(600), if (compact) 18f else 19.8f, 0xFF553640.toInt(), -0.012f)
    val titleL = paragraph(title, titleP, textW, if (compact) 22f else 24f)
    val msgP = textPaint(Fonts.nunito(600), if (compact) 13.8f else 14.4f, 0xFF83606B.toInt())
    val msgL = paragraph(message, msgP, textW, if (compact) 21f else 21.8f)
    val msgGap = if (compact) 4f else 5f
    val titleH = titleL.height.toFloat()
    val msgH = msgL.height.toFloat()
    val topH = max(iconH, titleH + msgGap + msgH)

    val stepPaint = textPaint(Fonts.nunito(700), if (compact) 13.6f else 14.2f, 0xFF5F404A.toInt())
    val stepLineH = if (compact) 19.2f else 20.2f
    val stepNumD = if (compact) 22f else 23f
    val stepTextGap = if (compact) 8f else 10f
    val stepTextW = max(80f, innerW - stepNumD - stepTextGap)
    val steps = stepTexts.mapIndexed { i, s ->
        val l = paragraph(s, stepPaint, stepTextW, stepLineH)
        StepPlan(i + 1, l, max(stepNumD, l.height.toFloat()))
    }
    val stepGap = if (compact) 8f else 9f
    val stepsTopGap = if (compact) 13f else 16f

    val hintP = textPaint(Fonts.nunito(600), if (compact) 12.3f else 12.6f, 0xFF9C7884.toInt())
    val hintL = hint?.let { paragraph(it, hintP, innerW, if (compact) 18f else 18.8f) }
    val hintTopGap = if (compact) 10f else 12f

    val retryFont = if (compact) 12f else 12.5f
    val retryP = textPaint(Fonts.nunito(900), retryFont, 0xFF4C2634.toInt(), 0.096f)
    val retryLabel = "TRY AGAIN"
    val retryH = if (compact) 42f else 46f
    val retryW = 15f + 26f + 9f + retryP.measureText(retryLabel) + 22f
    val retryTopGap = if (compact) 13f else 16f

    var total = padTop + topH
    if (steps.isNotEmpty()) {
        total += stepsTopGap
        for ((i, s) in steps.withIndex()) {
            if (i > 0) total += stepGap
            total += s.h
        }
    }
    if (hintL != null) total += hintTopGap + hintL.height
    total += retryTopGap + retryH + padBottom

    return HelpPlan(
        width = w, padH = padH, padTop = padTop, padBottom = padBottom, radius = radius,
        iconW = iconW, iconH = iconH, gap = gap,
        titleLayout = titleL, titleH = titleH, msgLayout = msgL, msgH = msgH, msgGap = msgGap, topH = topH,
        steps = steps, stepGap = stepGap, stepsTopGap = stepsTopGap, stepNumD = stepNumD, stepTextGap = stepTextGap,
        hintLayout = hintL, hintTopGap = hintTopGap,
        retryW = retryW, retryH = retryH, retryTopGap = retryTopGap, retryP = retryP,
        totalH = total, compact = compact,
    )
}

private fun buildCopyPlan(width: Float, compact: Boolean, status: CameraStatus): CopyPlan {
    val eyebrowFont = if (compact) 10f else 11.5f
    val eyebrowP = textPaint(Fonts.nunito(800), eyebrowFont, 0xFFB5577B.toInt(), 0.125f)
    val eyebrowW = 10f + 12f + 7f + eyebrowP.measureText("A TINY INSTANT CAMERA") + 13f
    val eyebrowH = if (compact) 30f else 33f
    val eyebrowMb = if (compact) 15f else 22f

    val baseT = if (compact) clampValue(width * 0.135f, 30f, 52f) else clampValue(width * 0.105f, 44f, 62f)
    var tSize = baseT
    val line1 = "A little camera,"
    val softText = "a lot of"
    val hlText = "memories."
    val probe1 = textPaint(Fonts.fraunces(600), tSize, 0xFF472D35.toInt(), -0.032f)
    val probeSoft = textPaint(Fonts.fraunces(500, italic = true), tSize, 0xFF6D4B56.toInt(), -0.02f)
    val probeHl = textPaint(Fonts.fraunces(650, italic = true), tSize, 0xFFE0759D.toInt(), -0.02f)
    val w1 = probe1.measureText(line1)
    val w2 = probeSoft.measureText(softText) + tSize * 0.24f + probeHl.measureText(hlText)
    val wMax = max(w1, w2)
    if (wMax > width) tSize *= width / wMax

    val title1 = textPaint(Fonts.fraunces(600), tSize, 0xFF472D35.toInt(), -0.032f)
    val titleSoft = textPaint(Fonts.fraunces(500, italic = true), tSize, 0xFF6D4B56.toInt(), -0.02f)
    val titleHl = textPaint(Fonts.fraunces(650, italic = true), tSize, 0xFFE0759D.toInt(), -0.02f)
    val lineH = tSize * 0.99f
    val titleMb = if (compact) 13f else 22f

    val subPaint = textPaint(Fonts.nunito(600), if (compact) 16f else 18f, 0xFF7E5A65.toInt())
    val subLayout = paragraph(
        "Let’s take some pictures and make something lovely.",
        subPaint,
        min(width, 480f),
        if (compact) 24.4f else 28f,
    )
    val subMb = if (compact) 18f else 26f

    val busy = status == CameraStatus.REQUESTING
    val hasError = status != CameraStatus.IDLE && status != CameraStatus.REQUESTING && status != CameraStatus.LIVE
    val btnFont = if (compact) 14.5f else 16f
    val btnLabel = if (busy) "WAKING THE CAMERA" else "LET’S START"
    val btnP = textPaint(Fonts.nunito(900), btnFont, 0xFF4C2634.toInt(), 0.085f)
    val iconD = if (compact) 34f else 38f
    val orbD = if (compact) 30f else 34f
    val padL = if (compact) 11f else 14f
    val padR = if (compact) 13f else 16f
    val btnGap = if (compact) 10f else 12f
    val btnLabelW = btnP.measureText(btnLabel)
    var btnW = padL + iconD + btnGap + btnLabelW + padR
    if (!busy) btnW += btnGap + orbD
    val btnH = if (compact) 54f else 60f

    val help = if (hasError) buildHelpPlan(status, width, compact) else null
    val privacyP = textPaint(Fonts.nunito(700), if (compact) 11.5f else 12.5f, 0xFF987480.toInt())
    val privacyLayout = if (hasError) null else paragraph(
        "Your camera stays on this device. Nothing is uploaded.",
        privacyP,
        max(80f, width - 22f),
        if (compact) 16.5f else 18f,
    )
    val privacyTop = if (compact) 15f else 20f
    val actionsH = if (help != null) help.totalH else btnH + privacyTop + (privacyLayout?.height?.toFloat() ?: 0f)
    val total = eyebrowH + eyebrowMb + lineH * 2f + titleMb + subLayout.height + subMb + actionsH

    return CopyPlan(
        compact = compact, eyebrowH = eyebrowH, eyebrowMb = eyebrowMb, eyebrowP = eyebrowP, eyebrowW = eyebrowW,
        titleSize = tSize, lineH = lineH, title1 = title1, titleSoft = titleSoft, titleHl = titleHl, titleMb = titleMb,
        subLayout = subLayout, subMb = subMb, hasError = hasError, help = help, busy = busy,
        btnLabel = btnLabel, btnP = btnP, btnW = btnW, btnH = btnH, btnFont = btnFont,
        iconD = iconD, orbD = orbD, padL = padL, padR = padR, btnGap = btnGap,
        privacyLayout = privacyLayout, privacyP = privacyP, privacyTop = privacyTop,
        actionsH = actionsH, totalH = total, width = width,
    )
}

private fun SnapView.buildWelcomeBg(): Bitmap? {
    if (viewW <= 0f || viewH <= 0f) return null
    val bw = (viewW * density).roundToInt().coerceAtLeast(1)
    val bh = (viewH * density).roundToInt().coerceAtLeast(1)
    if (bw > 4096 || bh > 4096) return null
    return try {
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(bw / viewW, bh / viewH)
        val base = Paint(Paint.ANTI_ALIAS_FLAG)
        base.shader = cssGradient(0f, 0f, viewW, viewH, 155f, intArrayOf(0xFFFCECEF.toInt(), 0xFFF9E1E8.toInt(), 0xFFF5D5DF.toInt()), floatArrayOf(0f, 0.52f, 1f))
        c.drawRect(0f, 0f, viewW, viewH, base)

        val blob1 = Paint(Paint.ANTI_ALIAS_FLAG)
        blob1.shader = radialGradient(viewW * 0.82f, viewH * -0.04f, min(viewW, viewH) * 0.95f, intArrayOf(0xFFFFF6F1.toInt(), 0xFFFFE2E9.toInt(), withAlpha(0xFFFFE2E9.toInt(), 0f)), floatArrayOf(0f, 0.46f, 1f))
        c.drawCircle(viewW * 0.82f, viewH * -0.04f, min(viewW, viewH) * 0.95f, blob1)
        val blob2 = Paint(Paint.ANTI_ALIAS_FLAG)
        blob2.shader = radialGradient(viewW * 0.08f, viewH * 0.94f, min(viewW, viewH) * 0.7f, intArrayOf(withAlpha(0xFFFFD6C4.toInt(), 0.68f), withAlpha(0xFFFFD6C4.toInt(), 0f)), floatArrayOf(0f, 1f))
        c.drawCircle(viewW * 0.08f, viewH * 0.94f, min(viewW, viewH) * 0.7f, blob2)
        val blob3 = Paint(Paint.ANTI_ALIAS_FLAG)
        blob3.shader = radialGradient(viewW * 0.48f, viewH * 0.06f, min(viewW, viewH) * 0.5f, intArrayOf(withAlpha(0xFFFFF1F3.toInt(), 0.85f), withAlpha(0xFFFFF1F3.toInt(), 0f)), floatArrayOf(0f, 1f))
        c.drawCircle(viewW * 0.48f, viewH * 0.06f, min(viewW, viewH) * 0.5f, blob3)

        // Dotted band in the middle of the page, like a soft diagonal ribbon.
        val dotPaint = fillPaint(withAlpha(0xFFCE8098.toInt(), 0.16f))
        val dxDir = cos(Math.toRadians(28.0)).toFloat()
        val dyDir = sin(Math.toRadians(28.0)).toFloat()
        val diagLen = viewW * dxDir + viewH * dyDir
        var yy = 14f
        while (yy < viewH) {
            var xx = 14f
            while (xx < viewW) {
                val proj = (xx * dxDir + yy * dyDir) / diagLen
                val band = when {
                    proj < 0.2f -> 0f
                    proj < 0.42f -> (proj - 0.2f) / 0.22f
                    proj < 0.62f -> 1f
                    proj < 0.86f -> (0.86f - proj) / 0.24f
                    else -> 0f
                }
                if (band > 0.02f) {
                    dotPaint.alpha = (0.11f * band * 255f).toInt()
                    c.drawCircle(xx, yy, 1.6f, dotPaint)
                }
                xx += 28f
            }
            yy += 28f
        }
        drawGrain(c, 0f, 0f, viewW, viewH, 0.34f)
        bmp
    } catch (_: Throwable) {
        null
    }
}

private var copyPlanCache: CopyPlan? = null
private var copyPlanKey: String? = null

private fun SnapView.cachedCopyPlan(width: Float, compact: Boolean, status: CameraStatus): CopyPlan {
    val key = "$width|$compact|$status"
    val cached = copyPlanCache
    if (cached != null && copyPlanKey == key) return cached
    val plan = buildCopyPlan(width, compact, status)
    copyPlanCache = plan
    copyPlanKey = key
    return plan
}

internal fun SnapView.drawWelcome(canvas: Canvas, now: Long) {
    welcomeBgCache?.let { cache ->
        if (!cache.isRecycled) canvas.drawBitmap(cache, null, RectF(0f, 0f, viewW, viewH), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    if (welcomeBgCache == null) {
        welcomeBgCache = buildWelcomeBg()
        welcomeBgCache?.let { canvas.drawBitmap(it, null, RectF(0f, 0f, viewW, viewH), Paint(Paint.FILTER_BITMAP_FLAG)) }
        if (welcomeBgCache == null) drawAppBackground(canvas, now)
    }

    // Background doodles.
    val mobile = viewW < 520f
    val doodle = if (mobile) 0.55f else 0.8f
    canvas.save()
    canvas.translate(max(clampValue(viewW * 0.045f, 16f, 46f), insetLeft + 12f) + 14f, max(insetTop + 2f, viewH * 0.03f) + 14f)
    canvas.rotate(-12f)
    drawSparkleIcon(canvas, 0f, 0f, if (mobile) 24f else 34f, withAlpha(0xFFFAE0A6.toInt(), doodle))
    canvas.restore()
    if (!mobile) {
        canvas.save()
        canvas.translate(viewW * 0.46f, viewH * 0.12f)
        canvas.rotate(16f)
        drawHeartIcon(canvas, 0f, 0f, 22f, withAlpha(0xFFF7A4C0.toInt(), 0.5f))
        canvas.restore()
    }
    canvas.save()
    canvas.translate(viewW - max(clampValue(viewW * 0.06f, 18f, 40f), insetRight + 14f) - 12f, viewH - max(clampValue(viewH * 0.07f, 26f, 60f), insetBottom + 16f) - 12f)
    canvas.rotate(14f)
    drawStarIcon(canvas, 0f, 0f, if (mobile) 20f else 28f, withAlpha(0xFFFFC9AA.toInt(), doodle))
    canvas.restore()

    startHit = null
    retryHit = null

    val prevH = welcomeContentH
    if (prevH > 0f) {
        val maxScroll = max(0f, prevH - viewH)
        if (welcomeScroll > maxScroll) welcomeScroll = maxScroll
    }

    val twoCol = viewW >= 840f || (viewW > viewH && viewW >= 640f)
    if (twoCol) {
        val compact = viewH < 620f || viewW < 900f
        val padSide = max(clampValue(viewW * 0.045f, 24f, 72f), 0f)
        val left = max(padSide, insetLeft + 20f)
        val right = max(padSide, insetRight + 20f)
        val contentW = min(viewW - left - right, 1180f)
        val colGap = if (viewW < 900f) 22f else 40f
        val copyW = min(600f, contentW * 0.56f)
        val artW = min(contentW - copyW - colGap, 440f)
        val totalW = copyW + colGap + artW
        val startX = left + (viewW - left - right - totalW) / 2f
        val plan = cachedCopyPlan(copyW, compact, cameraStatus)
        val artH = artW * 0.86f
        val blockH = max(plan.totalH, artH)
        val topBase = max(insetTop + 10f, (viewH - blockH) / 2f)
        val maxScroll = max(0f, blockH + max(insetTop, 12f) + max(insetBottom, 12f) - viewH)
        if (welcomeScroll > maxScroll) welcomeScroll = maxScroll
        canvas.save()
        canvas.translate(0f, topBase - welcomeScroll)
        drawCopyColumn(canvas, plan, startX, 0f, now, topBase - welcomeScroll)
        val artLeft = startX + copyW + colGap + (artW - artW) / 2f
        val artTop = (blockH - artH) / 2f
        drawWelcomeArt(canvas, artLeft, artTop, artW, artH, now)
        canvas.restore()
        welcomeContentH = topBase + blockH + max(insetBottom, 12f) + max(insetTop, 12f)
    } else {
        val padH = max(clampValue(viewW * 0.055f, 18f, 46f), 0f)
        val left = max(padH, insetLeft + 18f)
        val right = max(padH, insetRight + 18f)
        val colW = max(120f, viewW - left - right)
        val compact = viewW < 520f
        val plan = cachedCopyPlan(colW, compact, cameraStatus)
        val artW = min(colW, if (compact) 380f else 430f)
        val artH = artW * 0.86f
        val artGap = if (compact) 6f else 10f
        val totalH = plan.totalH + artGap + artH
        val topPad = max(insetTop + (if (compact) 12f else 20f), if (viewH > 760f) 22f else 14f)
        val bottomPad = max(insetBottom + 14f, 16f)
        val contentH = topPad + totalH + bottomPad
        val centerOffset = if (contentH < viewH) (viewH - contentH) * 0.3f else 0f
        val maxScroll = max(0f, contentH - viewH)
        if (welcomeScroll > maxScroll) welcomeScroll = maxScroll
        canvas.save()
        canvas.translate(0f, centerOffset - welcomeScroll)
        val hitDy = centerOffset - welcomeScroll
        val endY = drawCopyColumn(canvas, plan, left + (colW - plan.width) / 2f, topPad, now, hitDy)
        drawWelcomeArt(canvas, (viewW - artW) / 2f, endY + artGap, artW, artH, now)
        canvas.restore()
        welcomeContentH = topPad + totalH + bottomPad
    }
}

/** Draws the copy column at (x, top) and returns the y just after the actions. */
private fun SnapView.drawCopyColumn(canvas: Canvas, plan: CopyPlan, x: Float, top: Float, now: Long, hitDy: Float): Float {
    var y = top

    // Eyebrow pill.
    val ecy = y + plan.eyebrowH / 2f
    canvas.save()
    canvas.rotate(-1.5f, x, ecy)
    softShadowRR(canvas, x, y, x + plan.eyebrowW, y + plan.eyebrowH, plan.eyebrowH / 2f, 0xFFB25C79.toInt(), 0.45f, 9f, 0f, 6f)
    val ep = Paint(Paint.ANTI_ALIAS_FLAG)
    ep.shader = cssGradient(x, y, x, y + plan.eyebrowH, 165f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF3F4.toInt(), 0xFFFBE4EA.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(x, y, x + plan.eyebrowW, y + plan.eyebrowH, plan.eyebrowH / 2f, plan.eyebrowH / 2f, ep)
    canvas.drawRoundRect(x + 1f, y + 1f, x + plan.eyebrowW - 1f, y + plan.eyebrowH - 1f, plan.eyebrowH / 2f, plan.eyebrowH / 2f, strokePaint(withAlpha(Color.WHITE, 0.7f), 1.1f))
    drawSparkleIcon(canvas, x + 10f + 6f, ecy, 12f, 0xFFE986A8.toInt())
    val epBase = baselineForCenter(plan.eyebrowP, ecy)
    canvas.drawText("A TINY INSTANT CAMERA", x + 10f + 12f + 7f, epBase, plan.eyebrowP)
    canvas.restore()
    y += plan.eyebrowH + plan.eyebrowMb

    // Title.
    val base1 = y - plan.title1.fontMetrics.ascent
    canvas.drawText("A little camera,", x + 0.5f, base1 + 1f, fillPaint(withAlpha(Color.WHITE, 0.55f)))
    canvas.drawText("A little camera,", x, base1, plan.title1)
    val base2 = base1 + plan.lineH
    val softW = plan.titleSoft.measureText("a lot of")
    val spaceW = plan.titleSize * 0.24f
    canvas.drawText("a lot of", x + 0.5f, base2 + 1f, fillPaint(withAlpha(Color.WHITE, 0.5f)))
    canvas.drawText("a lot of", x, base2, plan.titleSoft)
    val hlX = x + softW + spaceW
    val hlW = plan.titleHl.measureText("memories.")
    // Squiggle underline behind the highlighted word.
    canvas.save()
    canvas.translate(hlX - hlW * 0.005f, base2 + plan.titleSize * 0.03f)
    canvas.scale((hlW * 1.02f) / 260f, (plan.titleSize * 0.24f) / 24f)
    val sq = Path().apply {
        moveTo(8f, 16f)
        cubicTo(58f, 6f, 132f, 5f, 252f, 12f)
    }
    canvas.drawPath(sq, strokePaint(0xFFF8B3C8.toInt(), 9f, Paint.Cap.ROUND, Paint.Join.ROUND))
    canvas.restore()
    canvas.drawText("memories.", hlX + 0.5f, base2 + 1f, fillPaint(withAlpha(Color.WHITE, 0.5f)))
    canvas.drawText("memories.", hlX, base2, plan.titleHl)
    y += plan.lineH * 2f + plan.titleMb

    // Subtitle.
    drawParagraph(canvas, plan.subLayout, x, y)
    y += plan.subLayout.height + plan.subMb

    if (plan.hasError && plan.help != null) {
        drawHelpPlan(canvas, plan.help, x, y, hitDy)
        return y + plan.actionsH
    }

    // Start button.
    val btnLeft = x
    val btnTop = y
    val pressed = pressKey == "start" && !plan.busy
    val down = if (pressed) 5f else 0f
    val lipOffset = if (pressed) 3f else 7f
    softShadowRR(
        canvas, btnLeft, btnTop + 6f, btnLeft + plan.btnW, btnTop + plan.btnH + 8f, plan.btnH / 2f,
        0xFFCB5D83.toInt(), if (pressed) 0.4f else 0.55f, if (pressed) 12f else 22f, 0f, if (pressed) 8f else 14f,
    )
    // Clay lip.
    canvas.drawRoundRect(btnLeft, btnTop + lipOffset, btnLeft + plan.btnW, btnTop + plan.btnH + lipOffset, plan.btnH / 2f, plan.btnH / 2f, fillPaint(0xFFD87497.toInt()))
    val bodyTop = btnTop + down
    val bodyP = Paint(Paint.ANTI_ALIAS_FLAG)
    bodyP.shader = cssGradient(btnLeft, bodyTop, btnLeft, bodyTop + plan.btnH, 180f, intArrayOf(0xFFFFD5E1.toInt(), 0xFFF9AAC5.toInt(), 0xFFF18EB2.toInt()), floatArrayOf(0f, 0.46f, 1f))
    if (plan.busy) bodyP.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0.86f) })
    canvas.drawRoundRect(btnLeft, bodyTop, btnLeft + plan.btnW, bodyTop + plan.btnH, plan.btnH / 2f, plan.btnH / 2f, bodyP)
    canvas.clipRR(btnLeft, bodyTop, btnLeft + plan.btnW, bodyTop + plan.btnH, plan.btnH / 2f) {
        val shine = Paint(Paint.ANTI_ALIAS_FLAG)
        shine.shader = cssGradient(0f, bodyTop, 0f, bodyTop + plan.btnH * 0.55f, 180f, intArrayOf(withAlpha(Color.WHITE, if (pressed) 0.3f else 0.62f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(btnLeft, bodyTop, btnLeft + plan.btnW, bodyTop + plan.btnH, shine)
        val shade = Paint(Paint.ANTI_ALIAS_FLAG)
        shade.shader = cssGradient(0f, bodyTop + plan.btnH * 0.45f, 0f, bodyTop + plan.btnH, 180f, intArrayOf(withAlpha(0xFFA84164.toInt(), 0f), withAlpha(0xFFA84164.toInt(), if (pressed) 0.34f else 0.22f)))
        canvas.drawRect(btnLeft, bodyTop, btnLeft + plan.btnW, bodyTop + plan.btnH, shade)
    }
    canvas.drawRoundRect(btnLeft + 1.2f, bodyTop + 1.2f, btnLeft + plan.btnW - 1.2f, bodyTop + plan.btnH - 1.2f, plan.btnH / 2f, plan.btnH / 2f, strokePaint(withAlpha(Color.WHITE, if (pressed) 0.3f else 0.55f), 1.4f))

    val midY = bodyTop + plan.btnH / 2f
    // Left icon orb.
    val iconCx = btnLeft + plan.padL + plan.iconD / 2f
    softShadowCircle(canvas, iconCx, midY + 2f, plan.iconD / 2f, 0xFFA04463.toInt(), 0.25f, 4f, 0f, 3f)
    val orbP = Paint(Paint.ANTI_ALIAS_FLAG)
    orbP.shader = cssGradient(iconCx - plan.iconD / 2f, midY - plan.iconD / 2f, iconCx + plan.iconD / 2f, midY + plan.iconD / 2f, 160f, intArrayOf(0xFFFFFDF9.toInt(), 0xFFFFE7EE.toInt()))
    canvas.drawCircle(iconCx, midY, plan.iconD / 2f, orbP)
    canvas.drawCircle(iconCx, midY, plan.iconD / 2f - 1f, strokePaint(withAlpha(Color.WHITE, 0.7f), 1f))
    if (plan.busy) {
        val pulse = (sin((now / 1000f) * (2.0 * Math.PI / 1.0)).toFloat() + 1f) / 2f
        val sc = 0.94f + 0.08f * pulse
        drawCameraGlyph(canvas, iconCx, midY, 20f * sc, 0xFFD66A92.toInt(), 0xFFFFF6F2.toInt())
    } else {
        drawSparkleIcon(canvas, iconCx, midY, 18f, 0xFFD66A92.toInt())
    }
    // Label.
    val labelX = btnLeft + plan.padL + plan.iconD + plan.btnGap
    canvas.drawText(plan.btnLabel, labelX, baselineForCenter(plan.btnP, midY), plan.btnP)
    if (!plan.busy) {
        val orbCx = btnLeft + plan.btnW - plan.padR - plan.orbD / 2f
        val orb2 = Paint(Paint.ANTI_ALIAS_FLAG)
        orb2.shader = cssGradient(orbCx - plan.orbD / 2f, midY - plan.orbD / 2f, orbCx + plan.orbD / 2f, midY + plan.orbD / 2f, 160f, intArrayOf(0xFFFFFBF8.toInt(), 0xFFF6E7E4.toInt()))
        softShadowCircle(canvas, orbCx, midY + 2f, plan.orbD / 2f, 0xFF9B3F5E.toInt(), 0.22f, 4f, 0f, 2f)
        canvas.drawCircle(orbCx, midY, plan.orbD / 2f, orb2)
        canvas.drawCircle(orbCx, midY, plan.orbD / 2f - 1f, strokePaint(withAlpha(Color.WHITE, 0.7f), 1f))
        drawArrowRightIcon(canvas, orbCx, midY, 16f, 0xFF9F4667.toInt())
    }
    startHit = if (plan.busy) null else RectF(btnLeft - 4f, btnTop + hitDy - 4f, btnLeft + plan.btnW + 4f, btnTop + plan.btnH + 9f + hitDy)
    y += plan.btnH

    // Privacy note.
    if (plan.privacyLayout != null) {
        val noteTop = y + plan.privacyTop
        drawLockIcon(canvas, x + 3f + 6.5f, noteTop + 7.5f, 13f, 0xFFC48A9B.toInt())
        drawParagraph(canvas, plan.privacyLayout, x + 3f + 21f, noteTop)
        y = noteTop + plan.privacyLayout.height
    } else {
        y += plan.privacyTop
    }
    return y
}

private fun SnapView.drawHelpPlan(canvas: Canvas, plan: HelpPlan, x: Float, y: Float, hitDy: Float) {
    val w = plan.width
    softShadowRR(canvas, x, y, x + w, y + plan.totalH, plan.radius, 0xFF9B5169.toInt(), 0.48f, 20f, 0f, 14f)
    val cardP = Paint(Paint.ANTI_ALIAS_FLAG)
    cardP.shader = cssGradient(x, y, x + w, y + plan.totalH, 160f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF4F5.toInt(), 0xFFFDE7ED.toInt()), floatArrayOf(0f, 0.56f, 1f))
    canvas.drawRoundRect(x, y, x + w, y + plan.totalH, plan.radius, plan.radius, cardP)
    canvas.clipRR(x, y, x + w, y + plan.totalH, plan.radius) {
        val hi = Paint(Paint.ANTI_ALIAS_FLAG)
        hi.shader = radialGradient(x + w * 0.22f, y, w * 0.8f, intArrayOf(withAlpha(Color.WHITE, 0.9f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.6f))
        canvas.drawRect(x, y, x + w, y + plan.totalH, hi)
    }
    canvas.drawRoundRect(x + 1.2f, y + 1.2f, x + w - 1.2f, y + plan.totalH - 1.2f, plan.radius - 1f, plan.radius - 1f, strokePaint(withAlpha(Color.WHITE, 0.85f), 1.6f))

    // Sleepy camera illustration.
    val iconTop = y + plan.padTop + (plan.topH - plan.iconH) / 2f
    drawSleepyCamera(canvas, x + plan.padH + max(0f, (plan.iconW - plan.iconH * 1.2f) / 2f), iconTop, min(plan.iconW, plan.iconH * 1.2f), plan.iconH)

    val textX = x + plan.padH + plan.iconW + plan.gap
    val titleTop = y + plan.padTop + (plan.topH - (plan.titleH + plan.msgGap + plan.msgH)) / 2f
    drawParagraph(canvas, plan.titleLayout, textX, titleTop)
    drawParagraph(canvas, plan.msgLayout, textX, titleTop + plan.titleH + plan.msgGap)

    var cy = y + plan.padTop + plan.topH
    if (plan.steps.isNotEmpty()) {
        cy += plan.stepsTopGap
        for ((i, step) in plan.steps.withIndex()) {
            if (i > 0) cy += plan.stepGap
            val ncx = x + plan.padH + plan.stepNumD / 2f
            val ncy = cy + plan.stepNumD / 2f
            softShadowCircle(canvas, ncx, ncy + 1.5f, plan.stepNumD / 2f, 0xFFA04966.toInt(), 0.25f, 3f, 0f, 2f)
            val np = Paint(Paint.ANTI_ALIAS_FLAG)
            np.shader = cssGradient(ncx - plan.stepNumD / 2f, ncy - plan.stepNumD / 2f, ncx + plan.stepNumD / 2f, ncy + plan.stepNumD / 2f, 160f, intArrayOf(0xFFFFEAF0.toInt(), 0xFFF9C2D4.toInt()))
            canvas.drawCircle(ncx, ncy, plan.stepNumD / 2f, np)
            canvas.drawCircle(ncx, ncy, plan.stepNumD / 2f - 0.9f, strokePaint(withAlpha(Color.WHITE, 0.7f), 1f))
            val numP = textPaint(Fonts.nunito(900), 11f, 0xFFA4496A.toInt())
            drawTextCentered(canvas, step.num.toString(), ncx, baselineForCenter(numP, ncy), numP)
            drawParagraph(canvas, step.layout, x + plan.padH + plan.stepNumD + plan.stepTextGap, cy)
            cy += step.h
        }
    }
    if (plan.hintLayout != null) {
        cy += plan.hintTopGap
        drawParagraph(canvas, plan.hintLayout, x + plan.padH, cy)
        cy += plan.hintLayout.height
    }

    // Retry button.
    cy += plan.retryTopGap
    val rl = x + plan.padH
    val rt = cy
    val pressed = pressKey == "retry"
    val down = if (pressed) 3f else 0f
    val lip = if (pressed) 2f else 5f
    softShadowRR(canvas, rl, rt + 5f, rl + plan.retryW, rt + plan.retryH + 6f, plan.retryH / 2f, 0xFFCB5D83.toInt(), if (pressed) 0.38f else 0.52f, if (pressed) 10f else 16f, 0f, if (pressed) 6f else 10f)
    canvas.drawRoundRect(rl, rt + lip, rl + plan.retryW, rt + plan.retryH + lip, plan.retryH / 2f, plan.retryH / 2f, fillPaint(0xFFD87497.toInt()))
    val bt = rt + down
    val bp = Paint(Paint.ANTI_ALIAS_FLAG)
    bp.shader = cssGradient(rl, bt, rl, bt + plan.retryH, 180f, intArrayOf(0xFFFFD5E1.toInt(), 0xFFF9AAC5.toInt(), 0xFFF18EB2.toInt()), floatArrayOf(0f, 0.48f, 1f))
    canvas.drawRoundRect(rl, bt, rl + plan.retryW, bt + plan.retryH, plan.retryH / 2f, plan.retryH / 2f, bp)
    canvas.clipRR(rl, bt, rl + plan.retryW, bt + plan.retryH, plan.retryH / 2f) {
        val shine = Paint(Paint.ANTI_ALIAS_FLAG)
        shine.shader = cssGradient(0f, bt, 0f, bt + plan.retryH * 0.55f, 180f, intArrayOf(withAlpha(Color.WHITE, if (pressed) 0.28f else 0.6f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(rl, bt, rl + plan.retryW, bt + plan.retryH, shine)
    }
    canvas.drawRoundRect(rl + 1.1f, bt + 1.1f, rl + plan.retryW - 1.1f, bt + plan.retryH - 1.1f, plan.retryH / 2f, plan.retryH / 2f, strokePaint(withAlpha(Color.WHITE, if (pressed) 0.3f else 0.5f), 1.3f))
    val rMid = bt + plan.retryH / 2f
    val rIconCx = rl + 15f + 13f
    val rOrb = Paint(Paint.ANTI_ALIAS_FLAG)
    rOrb.shader = cssGradient(rIconCx - 13f, rMid - 13f, rIconCx + 13f, rMid + 13f, 160f, intArrayOf(0xFFFFFBF7.toInt(), 0xFFFFEBEF.toInt()))
    canvas.drawCircle(rIconCx, rMid, 13f, rOrb)
    drawCameraGlyph(canvas, rIconCx, rMid, 17f, 0xFFB6567A.toInt(), 0xFFFFF6F2.toInt())
    canvas.drawText("TRY AGAIN", rl + 15f + 26f + 9f, baselineForCenter(plan.retryP, rMid), plan.retryP)
    retryHit = RectF(rl - 6f, rt + hitDy - 6f, rl + plan.retryW + 6f, rt + plan.retryH + 9f + hitDy)
}

private fun SnapView.drawWelcomeArt(canvas: Canvas, left: Float, top: Float, w: Float, h: Float, now: Long) {
    val scale = w / 360f
    canvas.save()
    canvas.translate(left, top)
    canvas.scale(scale, h / 310f)

    // Halo.
    val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    halo.shader = radialGradient(174f, 150f, 172f, intArrayOf(0xFFFFFBF6.toInt(), 0xFFFFE9EF.toInt(), withAlpha(0xFFFCCDDC.toInt(), 0.34f), withAlpha(0xFFFCCDDC.toInt(), 0f)), floatArrayOf(0f, 0.42f, 0.74f, 1f))
    canvas.drawCircle(174f, 150f, 172f, halo)

    // Soft blobs.
    drawArtBlob(canvas, 318f, 58f, 28f, 0xFFFFF5EF.toInt(), 0xFFFFD5C3.toInt())
    drawArtBlob(canvas, 30f, 262f, 18f, 0xFFFFF8FB.toInt(), 0xFFF9BFD3.toInt())

    val floatA = sin((now / 1000f) * (2.0 * Math.PI / 5.8) + 0.4).toFloat()
    // Photo: hello, sunshine.
    canvas.save()
    canvas.translate(62f + floatA * 2.5f, 76f + floatA * 2f)
    canvas.rotate(-11f)
    drawArtPhoto(canvas, 118f, 0, 1)
    canvas.restore()
    // Photo: little things.
    canvas.save()
    canvas.translate(298f - floatA * 2f, 226f + floatA * 2.5f)
    canvas.rotate(9.5f)
    drawArtPhoto(canvas, 122f, 1, now)
    canvas.restore()

    // Camera.
    val floatDy = -4.5f * (0.5f - 0.5f * cos((now / 1000f / 5.8) * 2.0 * Math.PI)).toFloat()
    drawCameraDesign(
        canvas = canvas,
        cx = 178f,
        cy = 158f + floatDy,
        camW = 232f,
        rotationDeg = 5f,
        demo = true,
        interactive = false,
        now = now,
    )

    // Confetti.
    canvas.save()
    canvas.translate(312f, 32f + floatA * 3f)
    canvas.rotate(-12f + floatA * 3f)
    drawSparkleIcon(canvas, 0f, 0f, 28f, 0xFFFFE3A8.toInt())
    canvas.restore()
    canvas.save()
    canvas.translate(28f, 272f - floatA * 3f)
    canvas.rotate(-14f)
    drawHeartIcon(canvas, 0f, 0f, 23f, 0xFFF596B7.toInt())
    canvas.restore()
    canvas.save()
    canvas.translate(26f, 166f + floatA * 2f)
    canvas.rotate(14f)
    drawStarIcon(canvas, 0f, 0f, 20f, 0xFFFFD1A3.toInt())
    canvas.restore()
    drawArtDot(canvas, 332f, 232f - floatA * 3f, 7f)
    drawArtDot(canvas, 12f, 138f + floatA * 2f, 4.2f)

    canvas.restore()
}

private fun drawArtBlob(canvas: Canvas, cx: Float, cy: Float, r: Float, c1: Int, c2: Int) {
    softShadowCircle(canvas, cx, cy + 4f, r, 0xFFB55F78.toInt(), 0.2f, 8f, 0f, 4f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = radialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.5f, intArrayOf(c1, c2, withAlpha(c2, 0f)), floatArrayOf(0f, 0.7f, 1f))
    canvas.drawCircle(cx, cy, r, p)
}

private fun drawArtDot(canvas: Canvas, cx: Float, cy: Float, r: Float) {
    softShadowCircle(canvas, cx, cy + 2f, r, 0xFFAD5B75.toInt(), 0.3f, 4f, 0f, 2f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = radialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.6f, intArrayOf(0xFFFFFBF8.toInt(), 0xFFF9C7D8.toInt()))
    canvas.drawCircle(cx, cy, r, p)
}

/** Decorative instant photo centered at the canvas origin (0,0). */
private fun drawArtPhoto(canvas: Canvas, paperW: Float, kind: Int, now: Long) {
    val ps = paperW / 166f
    val pw = paperW
    val ph = 203f * ps
    val l = -pw / 2f
    val t = -ph / 2f
    softShadowRR(canvas, l, t, l + pw, t + ph, 10f * ps, 0xFF7E3E52.toInt(), 0.5f, 24f * ps, 0f, 18f * ps)
    val pp = Paint(Paint.ANTI_ALIAS_FLAG)
    pp.shader = cssGradient(l, t, l + pw, t + ph, 160f, intArrayOf(0xFFFFFEFC.toInt(), 0xFFFFF9F5.toInt(), 0xFFFDF2ED.toInt()), floatArrayOf(0f, 0.58f, 1f))
    canvas.drawRoundRect(l, t, l + pw, t + ph, 10f * ps, 10f * ps, pp)
    canvas.drawRoundRect(l + 0.7f * ps, t + 0.7f * ps, l + pw - 0.7f * ps, t + ph - 0.7f * ps, 9.5f * ps, 9.5f * ps, strokePaint(withAlpha(Color.WHITE, 0.8f), 1f * ps))
    val pad = 9f * ps
    val il = l + pad
    val it = t + pad
    val ir = l + pw - pad
    val ib = ir - il + it
    val irad = 5f * ps
    canvas.clipRR(il, it, ir, ib, irad) {
        if (kind == 1) drawArtLoveScene(canvas, il, it, ir - il, ib - it, ps, now)
        else drawArtSunsetScene(canvas, il, it, ir - il, ib - it, ps)
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG)
        gloss.shader = cssGradient(il, it, ir, ib, 140f, intArrayOf(withAlpha(Color.WHITE, 0.2f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(il, it, ir, ib, gloss)
    }
    canvas.drawRoundRect(il, it, ir, ib, irad, irad, strokePaint(withAlpha(0xFF693444.toInt(), 0.14f), 1f * ps))
    // Caption.
    val capCy = ib + (t + ph - ib) / 2f
    val capP = textPaint(Fonts.fraunces(550, italic = true), 11f * ps, 0xFFC991A2.toInt(), 0.016f)
    drawTextCentered(canvas, if (kind == 1) "little things" else "hello, sunshine", 0f, baselineForCenter(capP, capCy), capP)
    // Pin magnet at the top center.
    val mSize = 32f * ps
    drawMagnet(canvas, if (kind == 1) Magnet.STAR else Magnet.HEART, 0f, t - 12f * ps + mSize / 2f - 2f * ps, mSize, 1f, -6f, 1f)
}

private fun drawArtSunsetScene(canvas: Canvas, l: Float, t: Float, w: Float, h: Float, ps: Float) {
    val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    bg.shader = cssGradient(l, t, l, t + h, 180f, intArrayOf(0xFFFFE9DA.toInt(), 0xFFFFD4C9.toInt(), 0xFFF8B6CA.toInt()), floatArrayOf(0f, 0.42f, 1f))
    canvas.drawRect(l, t, l + w, t + h, bg)
    // Sun.
    val sx = l + w * 0.7f
    val sy = t + h * 0.3f
    val sr = w * 0.135f
    val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    glow.shader = radialGradient(sx, sy, sr * 2.3f, intArrayOf(withAlpha(0xFFFFF0CC.toInt(), 0.8f), withAlpha(0xFFFFF0CC.toInt(), 0f)))
    canvas.drawCircle(sx, sy, sr * 2.3f, glow)
    val sun = Paint(Paint.ANTI_ALIAS_FLAG)
    sun.shader = radialGradient(sx - sr * 0.3f, sy - sr * 0.35f, sr * 1.6f, intArrayOf(0xFFFFFCF0.toInt(), 0xFFFFE9B9.toInt(), 0xFFFFD296.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawCircle(sx, sy, sr, sun)
    // Cloud.
    canvas.drawRoundRect(l + w * 0.12f, t + h * 0.25f, l + w * 0.12f + w * 0.28f, t + h * 0.25f + h * 0.07f, h, h, fillPaint(withAlpha(0xFFFFFBF7.toInt(), 0.82f)))
    canvas.drawCircle(l + w * 0.345f, t + h * 0.27f, h * 0.05f, fillPaint(withAlpha(0xFFFFFBF7.toInt(), 0.82f)))
    // Hills.
    val back = Paint(Paint.ANTI_ALIAS_FLAG)
    back.shader = cssGradient(l, t + h * 0.45f, l, t + h, 180f, intArrayOf(0xFFF9AAC2.toInt(), 0xFFF093B4.toInt()))
    canvas.drawOval(RectF(l - w * 0.82f, t + h * 0.74f, l + w * 0.88f, t + h * 1.55f), back)
    val front = Paint(Paint.ANTI_ALIAS_FLAG)
    front.shader = cssGradient(l, t + h * 0.45f, l, t + h, 180f, intArrayOf(0xFFEF8FB1.toInt(), 0xFFE37FA4.toInt()))
    canvas.drawOval(RectF(l + w * 0.24f, t + h * 0.82f, l + w * 1.32f, t + h * 1.62f), front)
}

private fun drawArtLoveScene(canvas: Canvas, l: Float, t: Float, w: Float, h: Float, ps: Float, now: Long) {
    val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    bg.shader = cssGradient(l, t, l + w, t + h, 155f, intArrayOf(0xFFFFE9F0.toInt(), 0xFFFBD0E0.toInt(), 0xFFF6BCD3.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRect(l, t, l + w, t + h, bg)
    val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    hi.shader = radialGradient(l + w * 0.2f, t + h * 0.18f, w * 0.6f, intArrayOf(withAlpha(Color.WHITE, 0.65f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.55f))
    canvas.drawRect(l, t, l + w, t + h, hi)
    canvas.drawCircle(l + w * 0.64f, t + h * 0.64f, w * 0.15f, fillPaint(withAlpha(0xFFF9B7CC.toInt(), 0.45f)))
    val beat = (sin((now / 1000f) * (2.0 * Math.PI / 4.4)).toFloat() + 1f) / 2f
    val hs = w * (0.44f + 0.03f * beat)
    canvas.save()
    canvas.translate(l + w * 0.5f, t + h * 0.5f)
    canvas.rotate(-8f + beat * 2.5f)
    softShadowCircle(canvas, 0f, 3f * ps, hs * 0.36f, 0xFFA04264.toInt(), 0.3f, 4f * ps, 0f, 2f * ps)
    drawHeartIcon(canvas, 0f, 0f, hs, 0xFFEA82A7.toInt())
    canvas.restore()
    canvas.drawCircle(l + w * 0.22f, t + h * 0.23f, w * 0.045f, fillPaint(0xFFFFF7EC.toInt()))
    canvas.drawCircle(l + w * 0.8f, t + h * 0.33f, w * 0.03f, fillPaint(0xFFFFD4C2.toInt()))
    canvas.drawCircle(l + w * 0.25f, t + h * 0.8f, w * 0.034f, fillPaint(0xFFFFE1A9.toInt()))
}

// ---------------------------------------------------------------------------
// Wall: top bar, dock, toast, dialog
// ---------------------------------------------------------------------------

private fun SnapView.drawPillBase(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, pressed: Boolean, scale: Float = 1f) {
    val cx = (l + r) / 2f
    val cy = (t + b) / 2f
    canvas.save()
    if (scale != 1f) {
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-cx, -cy)
    }
    if (!pressed) {
        softShadowRR(canvas, l, t, r, b, rad, 0xFF9D526A.toInt(), 0.5f, 9f, 0f, 7f)
        softShadowRR(canvas, l, t, r, b, rad, 0xFF9D526A.toInt(), 0.12f, 3f, 0f, 2f)
    }
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = cssGradient(l, t, l, b, 165f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF3F4.toInt(), 0xFFFBE5EB.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(l, t, r, b, rad, rad, p)
    canvas.clipRR(l, t, r, b, rad) {
        val topHi = Paint(Paint.ANTI_ALIAS_FLAG)
        topHi.shader = cssGradient(0f, t, 0f, t + (b - t) * 0.6f, 180f, intArrayOf(withAlpha(Color.WHITE, if (pressed) 0.35f else 0.8f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(l, t, r, b, topHi)
        val bottomShade = Paint(Paint.ANTI_ALIAS_FLAG)
        bottomShade.shader = cssGradient(0f, t + (b - t) * 0.5f, 0f, b, 180f, intArrayOf(withAlpha(0xFFD992A7.toInt(), 0f), withAlpha(0xFFD992A7.toInt(), if (pressed) 0.45f else 0.22f)))
        canvas.drawRect(l, t, r, b, bottomShade)
    }
    canvas.drawRoundRect(l + 1f, t + 1f, r - 1f, b - 1f, rad, rad, strokePaint(withAlpha(Color.WHITE, if (pressed) 0.35f else 0.78f), 1.2f))
    canvas.restore()
}

private fun SnapView.drawTopBar(canvas: Canvas, now: Long) {
    val compact = viewH < 560f
    val mobile = viewW < 480f
    val cy = topBarCenterY
    if (cy <= 0f) return
    val left = max(if (mobile) 14f else clampValue(viewW * 0.024f, 14f, 30f), insetLeft + 12f)
    val right = max(if (mobile) 14f else clampValue(viewW * 0.024f, 14f, 30f), insetRight + 12f)

    // Brand mark.
    val mark = if (compact) 32f else if (mobile) 34f else 38f
    val mcx = left + mark / 2f
    canvas.save()
    canvas.translate(mcx, cy)
    canvas.rotate(-4f)
    softShadowRR(canvas, -mark / 2f, -mark / 2f, mark / 2f, mark / 2f, mark * 0.34f, 0xFFBA5478.toInt(), 0.55f, mark * 0.22f, 0f, mark * 0.16f)
    val mp = Paint(Paint.ANTI_ALIAS_FLAG)
    mp.shader = cssGradient(-mark / 2f, -mark / 2f, mark / 2f, mark / 2f, 150f, intArrayOf(0xFFFFC8D9.toInt(), 0xFFF59FBD.toInt(), 0xFFE987AC.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(-mark / 2f, -mark / 2f, mark / 2f, mark / 2f, mark * 0.34f, mark * 0.34f, mp)
    canvas.clipRR(-mark / 2f, -mark / 2f, mark / 2f, mark / 2f, mark * 0.34f) {
        val sh = Paint(Paint.ANTI_ALIAS_FLAG)
        sh.shader = cssGradient(0f, -mark / 2f, 0f, mark / 2f, 180f, intArrayOf(withAlpha(Color.WHITE, 0.55f), withAlpha(Color.WHITE, 0f), withAlpha(0xFFA03E60.toInt(), 0.28f)), floatArrayOf(0f, 0.4f, 1f))
        canvas.drawRect(-mark / 2f, -mark / 2f, mark / 2f, mark / 2f, sh)
    }
    drawCameraGlyph(canvas, 0f, 0f, mark * 0.56f, 0xFFFFF7F3.toInt(), 0xFFFFF3F0.toInt())
    canvas.restore()

    // Brand word.
    var toolsLimit = left + mark + 8f
    if (viewW >= 350f) {
        val wordSize = if (compact) 24f else if (mobile) 26f else 28f
        val wordP = textPaint(Fonts.fraunces(750), wordSize, 0xFF4C3039.toInt(), 0.004f)
        val bangP = textPaint(Fonts.fraunces(750, italic = true), wordSize, 0xFFEA80A6.toInt(), 0.004f)
        val wx = left + mark + (if (compact) 8f else 10f)
        val wb = baselineForCenter(wordP, cy)
        val snapW = wordP.measureText("SNAP")
        canvas.drawText("SNAP", wx + 0.5f, wb + 1f, fillPaint(withAlpha(Color.WHITE, 0.7f)))
        canvas.drawText("SNAP", wx, wb, wordP)
        canvas.drawText("!", wx + snapW + 1f, wb, bangP)
        toolsLimit = wx + snapW + bangP.measureText("!") + 6f
    }

    // Tools (right to left).
    val sD = if (compact) 38f else if (mobile) 42f else 44f
    val gap = if (compact) 5f else if (mobile) 6f else 9f
    val pillH = if (compact) 34f else if (mobile) 36f else 40f
    val pillPad = if (compact) 10f else if (mobile) 11f else 15f
    val pillFont = if (compact) 11f else if (mobile) 11.5f else 12.5f
    val iconS = if (compact) 13f else 14.5f

    val soundCx = viewW - right - sD / 2f
    val soundPressed = pressKey == "sound"
    canvas.save()
    if (soundPressed) {
        canvas.translate(soundCx, cy + 3f)
        canvas.scale(0.94f, 0.94f)
        canvas.translate(-soundCx, -cy)
    }
    if (!soundPressed) softShadowRR(canvas, soundCx - sD / 2f, cy - sD / 2f, soundCx + sD / 2f, cy + sD / 2f, sD / 2f, 0xFF9D526A.toInt(), 0.5f, 8f, 0f, 6f)
    val sp = Paint(Paint.ANTI_ALIAS_FLAG)
    if (soundOn) sp.shader = cssGradient(soundCx - sD / 2f, cy - sD / 2f, soundCx + sD / 2f, cy + sD / 2f, 160f, intArrayOf(0xFFFFFDFA.toInt(), 0xFFFFF1F4.toInt(), 0xFFFADFE7.toInt()), floatArrayOf(0f, 0.5f, 1f))
    else sp.shader = cssGradient(soundCx - sD / 2f, cy - sD / 2f, soundCx + sD / 2f, cy + sD / 2f, 160f, intArrayOf(0xFFFBF1F3.toInt(), 0xFFF6E3E8.toInt()))
    canvas.drawCircle(soundCx, cy, sD / 2f, sp)
    canvas.clipRR(soundCx - sD / 2f, cy - sD / 2f, soundCx + sD / 2f, cy + sD / 2f, sD / 2f) {
        val sh = Paint(Paint.ANTI_ALIAS_FLAG)
        sh.shader = cssGradient(0f, cy - sD / 2f, 0f, cy + sD / 2f, 180f, intArrayOf(withAlpha(Color.WHITE, 0.75f), withAlpha(Color.WHITE, 0f), withAlpha(0xFFD992A7.toInt(), 0.25f)), floatArrayOf(0f, 0.45f, 1f))
        canvas.drawRect(soundCx - sD / 2f, cy - sD / 2f, soundCx + sD / 2f, cy + sD / 2f, sh)
    }
    canvas.drawCircle(soundCx, cy, sD / 2f - 0.9f, strokePaint(withAlpha(Color.WHITE, 0.72f), 1.1f))
    drawSoundIcon(canvas, soundCx, cy, if (compact) 18f else 20f, if (soundOn) 0xFFB7607F.toInt() else 0xFFB99AA4.toInt(), soundOn)
    canvas.restore()
    soundHit = if (mobile) RectF(soundCx - sD / 2f - 2f, cy - sD / 2f - 2f, soundCx + sD / 2f + 2f, cy + sD / 2f + 2f) else null
    if (!mobile) soundHit = RectF(soundCx - sD / 2f - 2f, cy - sD / 2f - 2f, soundCx + sD / 2f + 2f, cy + sD / 2f + 2f)

    // Count pill.
    val countLabel = "${photos.size} ${if (photos.size == 1) "memory" else "memories"}"
    val countP = textPaint(Fonts.nunito(800), pillFont, 0xFF8A5D6B.toInt(), 0.01f)
    val countW = pillPad + iconS + 6f + countP.measureText(countLabel) + pillPad
    var countRight = soundCx - sD / 2f - gap
    var countLeft = countRight - countW
    // Clear pill (only when there are photos).
    var clearLeft = countLeft
    if (photos.isNotEmpty() && !clearingAll) {
        val clearP = textPaint(Fonts.nunito(800), pillFont, 0xFFA06B7A.toInt(), 0.01f)
        val clearLabelW = clearP.measureText("clear")
        val clearW = (pillPad - 1f) + iconS + 6f + clearLabelW + (pillPad + 3f)
        countRight -= 0f
        val clearRight = countLeft - gap
        clearLeft = clearRight - clearW
        val cl = clearLeft
        val ct = cy - pillH / 2f
        val pressed = pressKey == "clear"
        drawPillBase(canvas, cl, ct, clearRight, ct + pillH, pillH / 2f, pressed, if (pressed) 0.96f else 1f)
        val tdy = if (pressed) 2f else 0f
        drawTrashIcon(canvas, cl + pillPad - 1f + iconS / 2f, cy + tdy, iconS, 0xFFA06B7A.toInt())
        canvas.drawText("clear", cl + pillPad - 1f + iconS + 6f, baselineForCenter(clearP, cy + tdy), clearP)
        clearHit = RectF(cl - 4f, ct - 4f, clearRight + 4f, ct + pillH + 4f)
    } else {
        clearHit = null
    }
    val ct = cy - pillH / 2f
    drawPillBase(canvas, countLeft, ct, countRight, ct + pillH, pillH / 2f, false)
    drawPhotoIcon(canvas, countLeft + pillPad + iconS / 2f, cy, iconS, 0xFFDF7D9F.toInt())
    canvas.drawText(countLabel, countLeft + pillPad + iconS + 6f, baselineForCenter(countP, cy), countP)
}

private fun SnapView.drawDock(canvas: Canvas, now: Long) {
    val compact = viewH < 560f
    val mobile = viewW < 480f
    val saveH = if (compact) 46f else if (mobile) 54f else 62f
    val dockPadBottom = max(if (compact) 6f else if (mobile) 11f else 15f, insetBottom)
    val btnTopBase = viewH - dockPadBottom - saveH
    val btnW = if (compact) 166f else 208f
    val cx = viewW / 2f
    val left = cx - btnW / 2f
    val right = cx + btnW / 2f

    val savedMs = if (justSavedStart > 0L) now - justSavedStart else -1L
    val savedT = if (savedMs in 0L until 850L) savedMs / 850f else -1f
    var sDy = 0f
    var sSc = 1f
    var sRot = 0f
    if (savedT >= 0f) {
        val e = toastInterp.getInterpolation(savedT)
        sDy = keyframe(e, floatArrayOf(0f, 0.3f, 0.58f, 0.78f, 1f), floatArrayOf(0f, -8f, 0f, -2f, 0f))
        sSc = keyframe(e, floatArrayOf(0f, 0.3f, 0.58f, 0.78f, 1f), floatArrayOf(1f, 1.06f, 0.98f, 1.01f, 1f))
        sRot = if (e > 0.2f && e < 0.45f) -1.5f else 0f
    }
    val pressed = pressKey == "save" && !isSaving
    val down = if (pressed) 5f else 0f
    val lip = if (pressed) 3f else 7f
    val dyAll = sDy + down

    canvas.save()
    if (sSc != 1f || sRot != 0f) {
        canvas.translate(cx, btnTopBase + saveH / 2f)
        canvas.rotate(sRot)
        canvas.scale(sSc, sSc)
        canvas.translate(-cx, -(btnTopBase + saveH / 2f))
    }
    val top = btnTopBase + dyAll
    softShadowRR(canvas, left, btnTopBase + 7f + sDy, right, btnTopBase + saveH + 9f + sDy, saveH / 2f, 0xFFC6587E.toInt(), if (pressed) 0.45f else 0.6f, if (pressed) 14f else 24f, 0f, if (pressed) 10f else 16f)
    canvas.drawRoundRect(left, btnTopBase + lip + sDy, right, btnTopBase + saveH + lip + sDy, saveH / 2f, saveH / 2f, fillPaint(0xFFD87497.toInt()))
    val bp = Paint(Paint.ANTI_ALIAS_FLAG)
    bp.shader = cssGradient(left, top, left, top + saveH, 180f, intArrayOf(0xFFFFD3E0.toInt(), 0xFFF9A9C4.toInt(), 0xFFEF8DB1.toInt()), floatArrayOf(0f, 0.48f, 1f))
    if (isSaving) bp.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0.86f) })
    canvas.drawRoundRect(left, top, right, top + saveH, saveH / 2f, saveH / 2f, bp)
    canvas.clipRR(left, top, right, top + saveH, saveH / 2f) {
        val shine = Paint(Paint.ANTI_ALIAS_FLAG)
        shine.shader = cssGradient(0f, top, 0f, top + saveH * 0.55f, 180f, intArrayOf(withAlpha(Color.WHITE, if (pressed) 0.28f else 0.55f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(left, top, right, top + saveH, shine)
        val shade = Paint(Paint.ANTI_ALIAS_FLAG)
        shade.shader = cssGradient(0f, top + saveH * 0.5f, 0f, top + saveH, 180f, intArrayOf(withAlpha(0xFFA53C60.toInt(), 0f), withAlpha(0xFFA53C60.toInt(), if (pressed) 0.32f else 0.22f)))
        canvas.drawRect(left, top, right, top + saveH, shade)
    }
    canvas.drawRoundRect(left + 1.2f, top + 1.2f, right - 1.2f, top + saveH - 1.2f, saveH / 2f, saveH / 2f, strokePaint(withAlpha(Color.WHITE, if (pressed) 0.3f else 0.52f), 1.4f))

    val midY = top + saveH / 2f
    val iconD = if (compact) 30f else 36f
    val label = if (isSaving) "SAVING" else "SAVE"
    val labelP = textPaint(Fonts.nunito(900), if (compact) 14f else 17f, 0xFF4F2534.toInt(), 0.105f)
    val labelW = labelP.measureText(label)
    val heartD = if (compact) 16f else 20f
    val gap = if (compact) 8f else 11f
    val spinnerW = if (isSaving) 26f else 0f
    val total = iconD + gap + labelW + (if (isSaving) 0f else gap * 0.8f + heartD) + spinnerW
    var px = cx - total / 2f
    // Download circle.
    val icx = px + iconD / 2f
    softShadowCircle(canvas, icx, midY + 2f, iconD / 2f, 0xFF8E3A59.toInt(), 0.25f, 5f, 0f, 3f)
    val ip = Paint(Paint.ANTI_ALIAS_FLAG)
    ip.shader = cssGradient(icx - iconD / 2f, midY - iconD / 2f, icx + iconD / 2f, midY + iconD / 2f, 160f, intArrayOf(withAlpha(0xFFFFFAF6.toInt(), 0.72f), withAlpha(0xFFFFF0EC.toInt(), 0.72f)))
    canvas.drawCircle(icx, midY, iconD / 2f, ip)
    canvas.drawCircle(icx, midY, iconD / 2f - 0.9f, strokePaint(withAlpha(Color.WHITE, 0.72f), 1f))
    drawDownloadIcon(canvas, icx, midY, if (compact) 17f else 21f, 0xFF9C4565.toInt())
    px += iconD + gap
    canvas.drawText(label, px, baselineForCenter(labelP, midY), labelP)
    px += labelW
    if (!isSaving) {
        px += gap * 0.8f
        val hcx = px + heartD / 2f
        val hp = Paint(Paint.ANTI_ALIAS_FLAG)
        hp.shader = radialGradient(hcx - heartD * 0.2f, midY - heartD * 0.25f, heartD, intArrayOf(withAlpha(0xFFFFF7F2.toInt(), 0.72f), withAlpha(0xFFF6E2E2.toInt(), 0.72f)))
        canvas.drawCircle(hcx, midY, heartD / 2f, hp)
        canvas.drawCircle(hcx, midY, heartD / 2f - 0.7f, strokePaint(withAlpha(Color.WHITE, 0.65f), 0.9f))
        drawHeartIcon(canvas, hcx, midY, if (compact) 9f else 11f, 0xFFD76990.toInt())
    } else {
        px += gap * 0.4f
        val scx = px + 8f
        val ring = strokePaint(withAlpha(Color.WHITE, 0.42f), 2.5f, Paint.Cap.BUTT, Paint.Join.MITER)
        canvas.drawCircle(scx, midY, 7.5f, ring)
        val arc = strokePaint(0xFF8F3F5D.toInt(), 2.5f, Paint.Cap.ROUND, Paint.Join.ROUND)
        arc.style = Paint.Style.STROKE
        val rect = RectF(scx - 7.5f, midY - 7.5f, scx + 7.5f, midY + 7.5f)
        val start = ((now % 800L) / 800f) * 360f - 90f
        canvas.drawArc(rect, start, 110f, false, arc)
    }
    canvas.restore()
    saveHit = RectF(left - 6f, btnTopBase - 6f, right + 6f, btnTopBase + saveH + 10f)
}

private fun SnapView.drawToast(canvas: Canvas, now: Long) {
    val t = toast ?: return
    val elapsed = now - t.start
    if (elapsed < 0L || now >= t.until) return
    val inT = (elapsed / 550f).coerceIn(0f, 1f)
    val e = toastInterp.getInterpolation(inT)
    val alpha = (inT / 0.4f).coerceIn(0f, 1f)
    val dy = keyframe(e, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(18f, -4f, 0f))
    val sc = keyframe(e, floatArrayOf(0f, 0.55f, 1f), floatArrayOf(0.72f, 1.04f, 1f))
    val error = t.kind == "error"

    val maxPillW = min(viewW - 24f, 440f)
    val textMaxW = max(100f, maxPillW - 10f - 30f - 10f - 18f)
    val textP = textPaint(Fonts.nunito(800), 13.5f, 0xFF6F4452.toInt())
    val textL = paragraph(t.text, textP, textMaxW, 18.5f)
    val textW = textL.width.toFloat()
    val pillW = min(maxPillW, 10f + 30f + 10f + textW + 18f)
    val pillH = max(50f, textL.height + 20f)

    val bottom = viewH - (max(insetBottom, 16f) + (if (viewH < 560f) 74f else 92f))
    val cx = viewW / 2f
    val layer = canvas.saveLayerAlpha(0f, 0f, viewW, viewH, (alpha * 255f).toInt())
    canvas.save()
    canvas.translate(cx, bottom + dy)
    canvas.rotate(-0.5f)
    canvas.scale(sc, sc)
    val l = -pillW / 2f
    val top = -pillH
    softShadowRR(canvas, l, top, -l, 0f, pillH / 2f, 0xFF843A54.toInt(), 0.55f, 22f, 0f, 14f)
    val pp = Paint(Paint.ANTI_ALIAS_FLAG)
    pp.shader = cssGradient(l, top, -l, 0f, 160f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF3F5.toInt(), 0xFFFBE6EC.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(l, top, -l, 0f, pillH / 2f, pillH / 2f, pp)
    canvas.drawRoundRect(l + 1f, top + 1f, -l - 1f, -1f, pillH / 2f, pillH / 2f, strokePaint(withAlpha(Color.WHITE, 0.8f), 1.2f))
    val icx = l + 10f + 15f
    val icy = top + pillH / 2f
    softShadowCircle(canvas, icx, icy + 2f, 15f, 0xFFA03E60.toInt(), 0.3f, 5f, 0f, 3f)
    val ip = Paint(Paint.ANTI_ALIAS_FLAG)
    if (error) ip.shader = cssGradient(icx - 15f, icy - 15f, icx + 15f, icy + 15f, 150f, intArrayOf(0xFFFFD7C6.toInt(), 0xFFF4A383.toInt()))
    else ip.shader = cssGradient(icx - 15f, icy - 15f, icx + 15f, icy + 15f, 150f, intArrayOf(0xFFFFC1D4.toInt(), 0xFFF28EB0.toInt(), 0xFFE57A9F.toInt()), floatArrayOf(0f, 0.6f, 1f))
    canvas.drawCircle(icx, icy, 15f, ip)
    canvas.drawCircle(icx, icy, 14.2f, strokePaint(withAlpha(Color.WHITE, 0.55f), 1f))
    if (error) {
        val bangP = textPaint(Fonts.nunito(900), 16f, 0xFF7A3D2C.toInt())
        drawTextCentered(canvas, "!", icx, baselineForCenter(bangP, icy), bangP)
    } else {
        drawCheckIcon(canvas, icx, icy, 15f, 0xFFFFFAF7.toInt())
    }
    drawParagraph(canvas, textL, l + 10f + 30f + 10f, top + (pillH - textL.height) / 2f)
    canvas.restore()
    canvas.restore()
}

private fun SnapView.drawConfirmDialog(canvas: Canvas, now: Long) {
    val elapsed = now - dialogOpenStart
    val t = (elapsed / 450f).coerceIn(0f, 1f)
    val e = dialogSpring.getInterpolation(t)
    val appear = (t / 0.35f).coerceIn(0f, 1f)
    val backdropAlpha = 0.46f * appear

    val layer = canvas.saveLayerAlpha(0f, 0f, viewW, viewH, (appear * 255f).toInt())
    canvas.drawRect(0f, 0f, viewW, viewH, fillPaint(withAlpha(0xFF3B1D29.toInt(), backdropAlpha)))

    val compact = viewH < 560f
    val cardW = min(viewW - 36f, 386f)
    val padH = if (compact) 20f else 24f
    val innerW = cardW - padH * 2f
    val titleP = textPaint(Fonts.fraunces(600), if (compact) 21f else 24f, 0xFF4B2E37.toInt(), -0.014f)
    val titleL = paragraph("Clear the whole wall?", titleP, innerW, if (compact) 26f else 29f, Layout.Alignment.ALIGN_CENTER)
    val bodyText = if (photos.size == 1) "One little memory will float away. This cannot be undone."
    else "${photos.size} little memories will float away. This cannot be undone."
    val bodyP = textPaint(Fonts.nunito(600), if (compact) 13.8f else 14.5f, 0xFF7B5661.toInt())
    val bodyL = paragraph(bodyText, bodyP, innerW, if (compact) 20f else 21.8f, Layout.Alignment.ALIGN_CENTER)
    val iconD = if (compact) 46f else 54f
    val btnH = if (compact) 46f else 50f
    val padTop = if (compact) 18f else 24f
    val padBottom = if (compact) 18f else 22f
    val titleGap = if (compact) 8f else 10f
    val bodyGap = if (compact) 6f else 8f
    val actionsGap = if (compact) 14f else 18f
    val cardH = padTop + iconD + titleGap + titleL.height + bodyGap + bodyL.height + actionsGap + btnH + padBottom

    val cx = viewW / 2f
    val cy = viewH / 2f
    val sc = keyframe(e, float8(0f, 0.62f, 1f), float8(0.86f, 1.03f, 1f))
    val dy = (1f - e) * 14f
    canvas.save()
    canvas.translate(cx, cy + dy)
    canvas.scale(sc, sc)
    canvas.translate(-cx, -cy)

    val l = cx - cardW / 2f
    val top = cy - cardH / 2f
    val right = cx + cardW / 2f
    val bottom = cy + cardH / 2f
    softShadowRR(canvas, l, top, right, bottom, 30f, 0xFF2A121C.toInt(), 0.55f, 34f, 0f, 22f)
    val cp = Paint(Paint.ANTI_ALIAS_FLAG)
    cp.shader = cssGradient(l, top, right, bottom, 160f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF4F5.toInt(), 0xFFFDE7ED.toInt()), floatArrayOf(0f, 0.56f, 1f))
    canvas.drawRoundRect(l, top, right, bottom, 30f, 30f, cp)
    canvas.clipRR(l, top, right, bottom, 30f) {
        val hi = Paint(Paint.ANTI_ALIAS_FLAG)
        hi.shader = radialGradient(l + cardW * 0.24f, top, cardW * 0.8f, intArrayOf(withAlpha(Color.WHITE, 0.92f), withAlpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.62f))
        canvas.drawRect(l, top, right, bottom, hi)
    }
    canvas.drawRoundRect(l + 1.2f, top + 1.2f, right - 1.2f, bottom - 1.2f, 29f, 29f, strokePaint(withAlpha(Color.WHITE, 0.88f), 1.6f))

    // Heart icon badge.
    var y = top + padTop
    val icx = cx
    val icy = y + iconD / 2f
    softShadowCircle(canvas, icx, icy + 4f, iconD / 2f, 0xFFA54066.toInt(), 0.42f, 10f, 0f, 6f)
    val ip = Paint(Paint.ANTI_ALIAS_FLAG)
    ip.shader = cssGradient(icx - iconD / 2f, icy - iconD / 2f, icx + iconD / 2f, icy + iconD / 2f, 150f, intArrayOf(0xFFFFC8D8.toInt(), 0xFFF58FB2.toInt(), 0xFFE97DA3.toInt()), floatArrayOf(0f, 0.58f, 1f))
    canvas.drawCircle(icx, icy, iconD / 2f, ip)
    canvas.drawCircle(icx, icy, iconD / 2f - 1.2f, strokePaint(withAlpha(Color.WHITE, 0.66f), 1.3f))
    drawHeartIcon(canvas, icx, icy - 1f, iconD * 0.46f, 0xFFFFF8F5.toInt())
    y += iconD + titleGap

    drawParagraph(canvas, titleL, l + padH, y)
    y += titleL.height + bodyGap
    drawParagraph(canvas, bodyL, l + padH, y)
    y += bodyL.height + actionsGap

    // Buttons.
    val btnGap = 10f
    val btnW = (innerW - btnGap) / 2f
    val keepL = l + padH
    val keepR = keepL + btnW
    val clearL = keepR + btnGap
    val clearR = clearL + btnW
    val keepPressed = pressKey == "dialogKeep"
    val clearPressed = pressKey == "dialogClear"

    // Keep them (neutral clay).
    canvas.save()
    if (keepPressed) {
        canvas.translate(0f, 2f)
        canvas.scale(0.975f, 0.975f, cx, y + btnH / 2f)
    }
    softShadowRR(canvas, keepL, y, keepR, y + btnH, btnH / 2f, 0xFF9D526A.toInt(), 0.35f, 10f, 0f, 6f)
    val kp = Paint(Paint.ANTI_ALIAS_FLAG)
    kp.shader = cssGradient(keepL, y, keepL, y + btnH, 165f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF5F4.toInt(), 0xFFF8E3E9.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(keepL, y, keepR, y + btnH, btnH / 2f, btnH / 2f, kp)
    canvas.drawRoundRect(keepL + 1f, y + 1f, keepR - 1f, y + btnH - 1f, btnH / 2f, btnH / 2f, strokePaint(withAlpha(Color.WHITE, 0.85f), 1.3f))
    val keepP = textPaint(Fonts.nunito(800), if (compact) 14f else 15f, 0xFF7A5260.toInt())
    drawTextCentered(canvas, "Keep them", (keepL + keepR) / 2f, baselineForCenter(keepP, y + btnH / 2f), keepP)
    canvas.restore()

    // Clear wall (pink clay with lip).
    val cpressed = clearPressed
    val clTop = y + (if (cpressed) 3f else 0f)
    val lipB = y + btnH + (if (cpressed) 2f else 4f)
    softShadowRR(canvas, clearL, y + 4f, clearR, lipB + 2f, btnH / 2f, 0xFFCB5D83.toInt(), if (cpressed) 0.36f else 0.5f, 12f, 0f, 8f)
    canvas.drawRoundRect(clearL, y + (if (cpressed) 2f else 4f), clearR, lipB, btnH / 2f, btnH / 2f, fillPaint(0xFFD87497.toInt()))
    val clp = Paint(Paint.ANTI_ALIAS_FLAG)
    clp.shader = cssGradient(clearL, clTop, clearL, clTop + btnH, 180f, intArrayOf(0xFFFFD3E0.toInt(), 0xFFF9A9C4.toInt(), 0xFFEF8DB1.toInt()), floatArrayOf(0f, 0.48f, 1f))
    canvas.drawRoundRect(clearL, clTop, clearR, clTop + btnH, btnH / 2f, btnH / 2f, clp)
    canvas.clipRR(clearL, clTop, clearR, clTop + btnH, btnH / 2f) {
        val shine = Paint(Paint.ANTI_ALIAS_FLAG)
        shine.shader = cssGradient(0f, clTop, 0f, clTop + btnH * 0.55f, 180f, intArrayOf(withAlpha(Color.WHITE, if (cpressed) 0.26f else 0.55f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(clearL, clTop, clearR, clTop + btnH, shine)
    }
    canvas.drawRoundRect(clearL + 1f, clTop + 1f, clearR - 1f, clTop + btnH - 1f, btnH / 2f, btnH / 2f, strokePaint(withAlpha(Color.WHITE, if (cpressed) 0.3f else 0.5f), 1.2f))
    val clearP = textPaint(Fonts.nunito(900), if (compact) 13.2f else 14.5f, 0xFF4F2534.toInt(), 0.02f)
    val clLabelW = clearP.measureText("Clear wall")
    val clIconS = 14f
    val totalW = clIconS + 6f + clLabelW
    val clMid = clTop + btnH / 2f
    val clStart = (clearL + clearR) / 2f - totalW / 2f
    drawTrashIcon(canvas, clStart + clIconS / 2f, clMid, clIconS, 0xFF5B2A3B.toInt())
    canvas.drawText("Clear wall", clStart + clIconS + 6f, baselineForCenter(clearP, clMid), clearP)

    dialogCardHit = RectF(l, top, right, bottom)
    dialogKeepHit = RectF(keepL - 2f, y - 2f, keepR + 2f, y + btnH + 2f)
    dialogClearHit = RectF(clearL - 2f, y - 2f, clearR + 2f, y + btnH + 6f)
    canvas.restore()
    canvas.restore()
}

internal fun SnapView.drawWallApp(canvas: Canvas, now: Long) {
    clearHit = null
    saveHit = null
    dialogKeepHit = null
    dialogClearHit = null
    dialogCardHit = null

    drawTopBar(canvas, now)

    val sw = stageW
    val sh = stageH
    if (sw > 0f && sh > 0f) {
        softShadowRR(canvas, stageLeft, stageTop, stageLeft + sw, stageTop + sh, stageRadius, 0xFF9C4E69.toInt(), 0.3f, 22f, 0f, 12f)
        canvas.save()
        val clip = Path().apply {
            addRoundRect(RectF(stageLeft, stageTop, stageLeft + sw, stageTop + sh), stageRadius, stageRadius, Path.Direction.CW)
        }
        canvas.clipPath(clip)
        canvas.translate(stageLeft, stageTop)
        drawStageContent(canvas, now, false)
        canvas.restore()
        val d = density
        val rim = strokePaint(withAlpha(Color.WHITE, if (sw * d < 1600f) 0.42f else 0.62f), if (sw * d < 1600f) 1f else 1.4f)
        canvas.drawRoundRect(stageLeft + 0.5f, stageTop + 0.5f, stageLeft + sw - 0.5f, stageTop + sh - 0.5f, stageRadius, stageRadius, rim)
    }

    drawDock(canvas, now)
    drawToast(canvas, now)
    if (clearDialogOpen) drawConfirmDialog(canvas, now)
    if (shareOpen) drawSharePreview(canvas, now)
}

private fun float8(vararg values: Float): FloatArray = values
