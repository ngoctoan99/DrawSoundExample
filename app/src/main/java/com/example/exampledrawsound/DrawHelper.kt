package com.example.exampledrawsound

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max
import kotlin.math.min

 fun midpoint(start: Offset, end: Offset): Offset {
    return Offset((start.x + end.x) / 2, (start.y + end.y) / 2)
}

 fun DrawScope.drawPathOnCanvas(path: DrawPath) {
    if (path.points.size < 2) return
    val points = path.points
    var p1 = points[0]
    var p2 = points[1]
    val firstStrokeWidth = (p1.pressure + p2.pressure) / 2f * path.baseWidth
    drawLine(
        color = path.color,
        start = p1.offset,
        end = midpoint(p1.offset, p2.offset),
        strokeWidth = max(firstStrokeWidth, 1f),
        cap = StrokeCap.Round
    )
    for (i in 1 until points.size - 1) {
        val mid1 = midpoint(p1.offset, p2.offset)
        p1 = points[i]
        p2 = points[i + 1]
        val mid2 = midpoint(p1.offset, p2.offset)
        val segmentPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(mid1.x, mid1.y)
            quadraticTo(p1.offset.x, p1.offset.y, mid2.x, mid2.y)
        }
        val strokeWidth = (p1.pressure + p2.pressure) / 2f * path.baseWidth
        drawPath(
            path = segmentPath,
            color = path.color,
            style = Stroke(
                width = max(strokeWidth, 1f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
    val lastMid = midpoint(p1.offset, p2.offset)
    val lastStrokeWidth = p2.pressure * path.baseWidth
    drawLine(
        color = path.color,
        start = lastMid,
        end = p2.offset,
        strokeWidth = max(lastStrokeWidth, 1f),
        cap = StrokeCap.Round
    )


    if (path.detectedShape == DetectedShape.SQUARE || path.detectedShape == DetectedShape.CIRCLE) {
        // 1. Tính toán khung chứa và tâm của hình dạng

        val bounds = androidx.compose.ui.geometry.Rect(
            left = path.points.minOf { it.offset.x },
            top = path.points.minOf { it.offset.y },
            right = path.points.maxOf { it.offset.x },
            bottom = path.points.maxOf { it.offset.y }
        )
        val center = bounds.center
        val size = min(bounds.width, bounds.height)

        // 2. Kích thước và vị trí của các bộ phận trên mặt cười

        val eyeRadius = size * 0.08f
        val eyeOffsetY = size * 0.15f
        val eyeOffsetX = size * 0.2f

        val leftEyeCenter = Offset(center.x - eyeOffsetX, center.y - eyeOffsetY)
        val rightEyeCenter = Offset(center.x + eyeOffsetX, center.y - eyeOffsetY)

        val mouthWidth = size * 0.5f
        val mouthHeight = size * 0.3f
        val mouthOffsetY = size * 0.15f

        val mouthRect = androidx.compose.ui.geometry.Rect(
            left = center.x - mouthWidth / 2,
            top = center.y + mouthOffsetY - mouthHeight / 2,
            right = center.x + mouthWidth / 2,
            bottom = center.y + mouthOffsetY + mouthHeight / 2
        )

        // Vẽ mắt
        drawCircle(
            color = Color.Black,
            radius = eyeRadius,
            center = leftEyeCenter
        )
        drawCircle(
            color = Color.Black,
            radius = eyeRadius,
            center = rightEyeCenter
        )

        // Vẽ miệng cười
        drawArc(
            color = Color.Black,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = mouthRect.topLeft,
            size = mouthRect.size,
            style = Stroke(width = max(path.baseWidth / 2, 4f), cap = StrokeCap.Round)
        )
    }
}