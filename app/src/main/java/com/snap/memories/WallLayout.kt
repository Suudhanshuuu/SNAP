package com.snap.memories

import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

/** Camera body box is 308 x 272 design units, built at a 300 unit base width. */
const val CAMERA_ASPECT = 272f / 308f
const val DESIGN_CAMERA_WIDTH = 300f
const val PHOTO_ASPECT = 203f / 166f
/** Vertical position of the printer slit, as a fraction of the camera height. */
const val SLOT_Y_RATIO = 248f / 272f
/** Resting tilt of the camera, in degrees. */
const val CAMERA_TILT = -2.5f
const val PHOTO_GAP = 12f
val MAGNET_ORDER = listOf(Magnet.HEART, Magnet.FLOWER, Magnet.STAR, Magnet.ROUND)

data class WallLayout(
    val camW: Float,
    val camH: Float,
    val camScale: Float,
    val photoW: Float,
    val photoH: Float,
    val pad: Float,
    val compact: Boolean,
    val narrow: Boolean,
)

data class HalfExtents(val hw: Float, val hh: Float)

fun clampValue(value: Float, minV: Float, maxV: Float): Float {
    if (maxV < minV) return (minV + maxV) / 2f
    return max(minV, min(maxV, value))
}

fun computeLayout(stageW: Float, stageH: Float): WallLayout {
    if (stageW <= 0f || stageH <= 0f) {
        return WallLayout(0f, 0f, 1f, 0f, 0f, 12f, false, false)
    }
    val compact = stageH < 410f
    val narrow = stageW < 720f
    val camW: Float
    val photoW: Float
    if (compact) {
        camW = clampValue(min(stageW * 0.27f, stageH * 0.5f), 132f, 200f)
        photoW = clampValue(min(camW * 0.8f, stageH * 0.4f), 92f, 140f)
    } else if (narrow) {
        camW = clampValue(min(stageW * 0.62f, stageH * 0.46f), 198f, 242f)
        photoW = clampValue(min(stageW * 0.38f, 146f), 120f, 146f)
    } else {
        camW = clampValue(min(stageW * 0.33f, stageH * 0.54f), 252f, 366f)
        photoW = clampValue(min(stageW * 0.14f, 184f), 146f, 180f)
    }
    val camH = camW * CAMERA_ASPECT
    val photoH = photoW * PHOTO_ASPECT
    return WallLayout(
        camW = camW,
        camH = camH,
        camScale = camW / DESIGN_CAMERA_WIDTH,
        photoW = photoW,
        photoH = photoH,
        pad = if (narrow) 9f else 14f,
        compact = compact,
        narrow = narrow,
    )
}

fun rotatedHalfExtents(width: Float, height: Float, rotationDeg: Float): HalfExtents {
    val radians = Math.toRadians(rotationDeg.toDouble())
    val c = abs(cos(radians)).toFloat()
    val s = abs(sin(radians)).toFloat()
    return HalfExtents((width / 2f) * c + (height / 2f) * s, (width / 2f) * s + (height / 2f) * c)
}

fun clampCenter(
    cx: Float,
    cy: Float,
    width: Float,
    height: Float,
    rotationDeg: Float,
    stageW: Float,
    stageH: Float,
    pad: Float,
): PointF {
    val ext = rotatedHalfExtents(width, height, rotationDeg)
    val minX = ext.hw + pad
    val maxX = stageW - ext.hw - pad
    val minY = ext.hh + pad
    val maxY = stageH - ext.hh - pad
    val x = if (maxX < minX) stageW / 2f else clampValue(cx, minX, maxX)
    val y = if (maxY < minY) stageH / 2f else clampValue(cy, minY, maxY)
    return PointF(x, y)
}

fun initialCameraCenter(layout: WallLayout, stageW: Float, stageH: Float): PointF {
    val x = if (layout.compact) stageW * 0.3f else stageW * (if (layout.narrow) 0.5f else 0.36f)
    val desiredY = if (layout.compact) stageH * 0.42f else stageH * (if (layout.narrow) 0.4f else 0.475f)
    val maxCenterYForPrint = stageH - layout.pad - 10f - PHOTO_GAP - layout.photoH - layout.camH / 2f
    val minCenterY = layout.camH / 2f + layout.pad + 18f
    var y = desiredY
    if (y > maxCenterYForPrint) y = max(minCenterY, maxCenterYForPrint)
    return clampCenter(x, y, layout.camW, layout.camH, CAMERA_TILT, stageW, stageH, layout.pad + 6f)
}

fun cameraTopForPrint(layout: WallLayout, stageH: Float, currentTop: Float): Float? {
    val minTop = layout.pad + 16f
    val maxTop = stageH - layout.pad - 8f - PHOTO_GAP - layout.photoH - layout.camH
    if (currentTop <= maxTop) return null
    val nextTop = max(minTop, maxTop)
    return if (abs(nextTop - currentTop) < 1f) null else nextTop
}

fun overlapArea(a: Box, b: Box, gap: Float = 0f): Float {
    val overlapX = min(a.cx + a.hw, b.cx + b.hw + gap) - max(a.cx - a.hw, b.cx - b.hw - gap)
    val overlapY = min(a.cy + a.hh, b.cy + b.hh + gap) - max(a.cy - a.hh, b.cy - b.hh - gap)
    return if (overlapX > 0f && overlapY > 0f) overlapX * overlapY else 0f
}

fun findPhotoSpot(
    anchorX: Float,
    desiredCy: Float,
    photoW: Float,
    photoH: Float,
    rotation: Float,
    stageW: Float,
    stageH: Float,
    pad: Float,
    occupied: List<Box>,
    cameraBox: Box,
): PointF {
    val extents = rotatedHalfExtents(photoW, photoH, rotation)
    val gap = max(6f, photoW * 0.045f)
    val rowStep = photoH + gap
    val offsets = ArrayList<Float>(57)
    offsets.add(0f)
    for (step in 1..28) {
        offsets.add(step * 0.125f)
        offsets.add(-step * 0.125f)
    }
    var best = PointF(anchorX, desiredCy)
    var bestScore = Float.POSITIVE_INFINITY
    for (row in intArrayOf(0, 1, -1, 2, -2)) {
        for (offset in offsets) {
            val point = clampCenter(
                anchorX + offset * photoW,
                desiredCy + row * rowStep,
                photoW,
                photoH,
                rotation,
                stageW,
                stageH,
                pad,
            )
            val box = Box(point.x, point.y, extents.hw, extents.hh)
            var score = abs(offset) * 1.5f + abs(row) * 18f
            for (other in occupied) score += overlapArea(box, other, gap)
            score += overlapArea(box, cameraBox, 2f) * 500f
            if (score < bestScore) {
                bestScore = score
                best = point
            }
        }
    }
    return best
}

fun relocatePhoto(
    desiredX: Float,
    desiredY: Float,
    photoW: Float,
    photoH: Float,
    rotation: Float,
    stageW: Float,
    stageH: Float,
    pad: Float,
    cameraBox: Box,
    others: List<Box>,
): PointF {
    val extents = rotatedHalfExtents(photoW, photoH, rotation)
    val desiredPoint = clampCenter(desiredX, desiredY, photoW, photoH, rotation, stageW, stageH, pad)
    val desiredBox = Box(desiredPoint.x, desiredPoint.y, extents.hw, extents.hh)
    if (overlapArea(desiredBox, cameraBox, 5f) == 0f) return desiredPoint

    val minX = extents.hw + pad
    val maxX = stageW - extents.hw - pad
    val minY = extents.hh + pad
    val maxY = stageH - extents.hh - pad
    var best = desiredPoint
    var bestScore = Float.POSITIVE_INFINITY
    val cols = 9
    val rows = 6
    for (i in 0..cols) {
        for (j in 0..rows) {
            val x = if (maxX >= minX) minX + ((maxX - minX) * i) / cols else stageW / 2f
            val y = if (maxY >= minY) minY + ((maxY - minY) * j) / rows else stageH / 2f
            val box = Box(x, y, extents.hw, extents.hh)
            var score = hypot(x - desiredPoint.x, y - desiredPoint.y) * 0.4f
            score += overlapArea(box, cameraBox, 8f) * 500f
            for (other in others) score += overlapArea(box, other, 4f)
            if (score < bestScore) {
                bestScore = score
                best = PointF(x, y)
            }
        }
    }
    return best
}

fun niceRotation(random: Random = Random.Default): Float = round((random.nextFloat() * 10f - 5f) * 10f) / 10f

fun nextRotated(rotation: Float): Float {
    val next = rotation + 7f
    return if (next > 30f) -26f else round(next * 10f) / 10f
}
