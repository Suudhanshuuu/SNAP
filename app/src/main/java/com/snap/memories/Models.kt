package com.snap.memories

import android.graphics.Bitmap

enum class CameraStatus { IDLE, REQUESTING, LIVE, DENIED, NOT_FOUND, BUSY, ERROR, ENDED }

enum class Magnet { HEART, FLOWER, STAR, ROUND }

class PhotoItem(
    val id: String,
    val bitmap: Bitmap,
    var cx: Float,
    var cy: Float,
    var rotation: Float,
    var z: Int,
    val magnet: Magnet,
    var settleStart: Long = 0L,
)

class PrintJob(
    val id: String,
    val bitmap: Bitmap,
    var slotX: Float,
    var slotY: Float,
    var targetCx: Float,
    var targetCy: Float,
    val rotation: Float,
    val magnet: Magnet,
    val z: Int,
    var startTime: Long = 0L,
)

data class Box(val cx: Float, val cy: Float, val hw: Float, val hh: Float)

data class ReservedBox(val id: String, var cx: Float, var cy: Float, val hw: Float, val hh: Float)
