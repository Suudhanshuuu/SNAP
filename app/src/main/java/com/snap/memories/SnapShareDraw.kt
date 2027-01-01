package com.snap.memories

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import kotlin.math.max
import kotlin.math.min

/** Arrow up out of a tray (share glyph). */
fun drawShareIcon(canvas: android.graphics.Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.scale(size / 24f, size / 24f)
    canvas.translate(-12f, -12f)
    val p = strokePaint(color, 2.2f)
    canvas.drawLine(12f, 14.6f, 12f, 3.6f, p)
    val a = android.graphics.Path().apply {
        moveTo(7.6f, 8.2f)
        lineTo(12f, 3.8f)
        lineTo(16.4f, 8.2f)
    }
    canvas.drawPath(a, p)
    val b = android.graphics.Path().apply {
        moveTo(4.6f, 13.4f)
        lineTo(4.6f, 18.1f)
        cubicTo(4.6f, 19.37f, 5.63f, 20.4f, 6.9f, 20.4f)
        lineTo(17.1f, 20.4f)
        cubicTo(18.37f, 20.4f, 19.4f, 19.37f, 19.4f, 18.1f)
        lineTo(19.4f, 13.4f)
    }
    canvas.drawPath(b, p)
    canvas.restore()
}

internal fun SnapView.drawSharePreview(canvas: android.graphics.Canvas, now: Long) {
    previewCardHit = null
    previewShareHit = null
    previewDoneHit = null
    previewTargetHits.clear()
    if (!shareOpen) return

    val elapsed = now - shareOpenStart
    val t = (elapsed / 340f).coerceIn(0f, 1f)
    val e = toastInterp.getInterpolation(t)
    val appear = (t / 0.45f).coerceIn(0f, 1f)

    val layer = canvas.saveLayerAlpha(0f, 0f, viewW, viewH, (appear * 255f).toInt())
    canvas.drawRect(0f, 0f, viewW, viewH, fillPaint(withAlpha(0xFF3B1D29.toInt(), 0.52f * appear)))

    val compact = viewH < 620f || viewW < 350f
    val cardW = min(viewW - 24f, 400f)
    val padH = if (compact) 16f else 20f
    val innerW = cardW - padH * 2f
    val padTop = if (compact) 16f else 20f
    val padBottom = if (compact) 14f else 18f

    val titleP = textPaint(Fonts.fraunces(600), if (compact) 22f else 25f, 0xFF4B2E37.toInt(), -0.014f)
    val titleL = paragraph("Saved!", titleP, innerW, if (compact) 26f else 30f, Layout.Alignment.ALIGN_CENTER)
    val subP = textPaint(Fonts.nunito(600), if (compact) 12.5f else 13.5f, 0xFF7B5661.toInt())
    val subText = if (shareTargets.isEmpty()) "Pick Share to send it to another app."
    else "Send it to your favourite app, or pick Share for more."
    val subL = paragraph(subText, subP, innerW, if (compact) 17f else 18.5f, Layout.Alignment.ALIGN_CENTER)

    // Preview frame geometry.
    val bmp = sharePreviewBitmap
    val framePad = 6f
    val previewMaxH = if (compact) viewH * 0.25f else viewH * 0.33f
    val previewMaxW = innerW * 0.74f
    var imgW = 0f
    var imgH = 0f
    if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
        val ar = bmp.width.toFloat() / bmp.height.toFloat()
        var w = previewMaxW - framePad * 2f
        var h = w / ar
        if (h > previewMaxH - framePad * 2f) {
            h = previewMaxH - framePad * 2f
            w = h * ar
        }
        imgW = w
        imgH = h
    }
    val frameW = imgW + framePad * 2f
    val frameH = imgH + framePad * 2f

    val showApps = shareTargets.isNotEmpty()
    val cellW = if (showApps) innerW / shareTargets.size else 0f
    val iconD = if (compact) 38f else 42f
    val appLabelH = 13f
    val appRowH = if (showApps) iconD + 6f + appLabelH else 0f

    val titleGap = 4f
    val subGap = if (compact) 10f else 14f
    val appsGap = if (compact) 10f else 14f
    val btnH = if (compact) 44f else 48f
    val doneH = if (compact) 34f else 38f
    val doneGap = if (compact) 8f else 10f

    val cardH = padTop + titleL.height + titleGap + subL.height + subGap + frameH +
        (if (showApps) appsGap + appRowH else 0f) + appsGap + btnH + doneGap + doneH + padBottom

    val cx = viewW / 2f
    val cy = viewH / 2f
    val sc = keyframe(e, floatArrayOf(0f, 0.62f, 1f), floatArrayOf(0.88f, 1.02f, 1f))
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

    // Title and subtitle.
    var y = top + padTop
    drawParagraph(canvas, titleL, l + padH, y)
    y += titleL.height + titleGap
    drawParagraph(canvas, subL, l + padH, y)
    y += subL.height + subGap

    // Saved picture preview, inside a little white paper frame.
    if (bmp != null && imgW > 0f && imgH > 0f) {
        canvas.save()
        canvas.rotate(-1.6f, cx, y + frameH / 2f)
        val fl = cx - frameW / 2f
        softShadowRR(canvas, fl, y, fl + frameW, y + frameH, 12f, 0xFF7C3D55.toInt(), 0.38f, 16f, 0f, 8f)
        val paper = Paint(Paint.ANTI_ALIAS_FLAG)
        paper.shader = cssGradient(fl, y, fl + frameW, y + frameH, 150f, intArrayOf(0xFFFFFEFC.toInt(), 0xFFFBF0EC.toInt()))
        canvas.drawRoundRect(fl, y, fl + frameW, y + frameH, 12f, 12f, paper)
        canvas.drawRoundRect(fl + 0.8f, y + 0.8f, fl + frameW - 0.8f, y + frameH - 0.8f, 11.4f, 11.4f, strokePaint(withAlpha(Color.WHITE, 0.9f), 1.2f))
        val dst = RectF(fl + framePad, y + framePad, fl + framePad + imgW, y + framePad + imgH)
        val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.clipRR(dst.left, dst.top, dst.right, dst.bottom, 8f) {
            if (!bmp.isRecycled) canvas.drawBitmap(bmp, null, dst, bp)
        }
        canvas.restore()
    }
    y += frameH

    // Direct app buttons (only apps installed on this phone).
    if (showApps) {
        y += appsGap
        val rowTop = y
        for (i in shareTargets.indices) {
            val target = shareTargets[i]
            val cellCx = l + padH + cellW * i + cellW / 2f
            val icy = rowTop + iconD / 2f
            val pressed = pressKey == "pvApp:${target.pkg}"
            val s = if (pressed) 0.92f else 1f
            canvas.save()
            if (pressed) {
                canvas.translate(cellCx, icy)
                canvas.scale(s, s)
                canvas.translate(-cellCx, -icy)
            }
            softShadowCircle(canvas, cellCx, icy + 3f, iconD / 2f, 0xFF8E3A59.toInt(), 0.32f, 8f, 0f, 5f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = cssGradient(
                cellCx - iconD / 2f, icy - iconD / 2f, cellCx + iconD / 2f, icy + iconD / 2f, 150f,
                intArrayOf(target.from, target.to),
            )
            canvas.drawRoundRect(cellCx - iconD / 2f, icy - iconD / 2f, cellCx + iconD / 2f, icy + iconD / 2f, iconD * 0.36f, iconD * 0.36f, p)
            canvas.drawRoundRect(cellCx - iconD / 2f + 1f, icy - iconD / 2f + 1f, cellCx + iconD / 2f - 1f, icy + iconD / 2f - 1f, iconD * 0.34f, iconD * 0.34f, strokePaint(withAlpha(Color.WHITE, 0.5f), 1f))
            val glyphP = textPaint(Fonts.nunito(900), if (target.glyph.length > 1) iconD * 0.36f else iconD * 0.46f, Color.WHITE)
            drawTextCentered(canvas, target.glyph, cellCx, baselineForCenter(glyphP, icy), glyphP)
            canvas.restore()
            val labelP = textPaint(Fonts.nunito(800), if (compact) 9.6f else 10.5f, 0xFF6F4452.toInt())
            drawTextCentered(canvas, target.label, cellCx, rowTop + iconD + 6f + appLabelH * 0.78f, labelP)
            previewTargetHits[target.pkg] = RectF(cellCx - cellW / 2f, rowTop - 4f, cellCx + cellW / 2f, rowTop + appRowH + 2f)
        }
        y += appRowH
    }

    // Share button (pink clay pill).
    y += appsGap
    val btnL = l + padH
    val btnR = btnL + innerW
    val sharePressed = pressKey == "pvShare"
    val btnTop = y + (if (sharePressed) 3f else 0f)
    val lip = y + btnH + (if (sharePressed) 2f else 4f)
    softShadowRR(canvas, btnL, y + 4f, btnR, lip + 2f, btnH / 2f, 0xFFCB5D83.toInt(), if (sharePressed) 0.36f else 0.5f, 12f, 0f, 8f)
    canvas.drawRoundRect(btnL, y + (if (sharePressed) 2f else 4f), btnR, lip, btnH / 2f, btnH / 2f, fillPaint(0xFFD87497.toInt()))
    val bp = Paint(Paint.ANTI_ALIAS_FLAG)
    bp.shader = cssGradient(btnL, btnTop, btnL, btnTop + btnH, 180f, intArrayOf(0xFFFFD3E0.toInt(), 0xFFF9A9C4.toInt(), 0xFFEF8DB1.toInt()), floatArrayOf(0f, 0.48f, 1f))
    canvas.drawRoundRect(btnL, btnTop, btnR, btnTop + btnH, btnH / 2f, btnH / 2f, bp)
    canvas.clipRR(btnL, btnTop, btnR, btnTop + btnH, btnH / 2f) {
        val shine = Paint(Paint.ANTI_ALIAS_FLAG)
        shine.shader = cssGradient(0f, btnTop, 0f, btnTop + btnH * 0.55f, 180f, intArrayOf(withAlpha(Color.WHITE, if (sharePressed) 0.26f else 0.55f), withAlpha(Color.WHITE, 0f)))
        canvas.drawRect(btnL, btnTop, btnR, btnTop + btnH, shine)
    }
    canvas.drawRoundRect(btnL + 1f, btnTop + 1f, btnR - 1f, btnTop + btnH - 1f, btnH / 2f, btnH / 2f, strokePaint(withAlpha(Color.WHITE, if (sharePressed) 0.3f else 0.5f), 1.2f))
    val shareLabel = "Share"
    val shareP = textPaint(Fonts.nunito(900), if (compact) 14f else 15.5f, 0xFF4F2534.toInt(), 0.07f)
    val shareIconS = if (compact) 17f else 19f
    val shareLabelW = shareP.measureText(shareLabel)
    val shareTotal = shareIconS + 7f + shareLabelW
    val midY = btnTop + btnH / 2f
    val shareStart = (btnL + btnR) / 2f - shareTotal / 2f
    drawShareIcon(canvas, shareStart + shareIconS / 2f, midY, shareIconS, 0xFF4F2534.toInt())
    canvas.drawText(shareLabel, shareStart + shareIconS + 7f, baselineForCenter(shareP, midY), shareP)
    previewShareHit = RectF(btnL - 2f, y - 2f, btnR + 2f, y + btnH + 8f)
    y += btnH + doneGap

    // Done button (neutral clay pill, narrower).
    val doneW = min(innerW * 0.62f, 200f)
    val doneL = cx - doneW / 2f
    val doneR = cx + doneW / 2f
    val donePressed = pressKey == "pvDone"
    canvas.save()
    if (donePressed) {
        canvas.translate(0f, 2f)
        canvas.scale(0.975f, 0.975f, cx, y + doneH / 2f)
    }
    softShadowRR(canvas, doneL, y, doneR, y + doneH, doneH / 2f, 0xFF9D526A.toInt(), 0.32f, 10f, 0f, 5f)
    val dp = Paint(Paint.ANTI_ALIAS_FLAG)
    dp.shader = cssGradient(doneL, y, doneL, y + doneH, 165f, intArrayOf(0xFFFFFDFB.toInt(), 0xFFFFF5F4.toInt(), 0xFFF8E3E9.toInt()), floatArrayOf(0f, 0.55f, 1f))
    canvas.drawRoundRect(doneL, y, doneR, y + doneH, doneH / 2f, doneH / 2f, dp)
    canvas.drawRoundRect(doneL + 1f, y + 1f, doneR - 1f, y + doneH - 1f, doneH / 2f, doneH / 2f, strokePaint(withAlpha(Color.WHITE, 0.85f), 1.3f))
    val doneP = textPaint(Fonts.nunito(800), if (compact) 13f else 14f, 0xFF7A5260.toInt())
    drawTextCentered(canvas, "Done", cx, baselineForCenter(doneP, y + doneH / 2f), doneP)
    canvas.restore()
    previewDoneHit = RectF(doneL - 2f, y - 2f, doneR + 2f, y + doneH + 4f)

    previewCardHit = RectF(l, top, right, bottom)
    canvas.restore()
    canvas.restore()
}
