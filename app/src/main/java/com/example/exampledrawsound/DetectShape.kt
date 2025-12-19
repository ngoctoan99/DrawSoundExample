package com.example.exampledrawsound


import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sqrt


enum class DetectedShape {
    TRIANGLE, SQUARE, CIRCLE, UNKNOWN
}


/**
 * Tính khoảng cách giữa hai điểm Offset.
 */
fun Offset.distanceTo(other: Offset): Float {
    return sqrt((this.x - other.x).pow(2) + (this.y - other.y).pow(2))
}

/**
 * Tính góc tạo bởi 3 điểm (góc tại p2). Kết quả trả về theo độ (0-180).
 */
private fun getAngle(p1: Offset, p2: Offset, p3: Offset): Double {
    val angle1 = atan2(p1.y - p2.y, p1.x - p2.x)
    val angle2 = atan2(p3.y - p2.y, p3.x - p2.x)
    var angle = Math.toDegrees((angle1 - angle2).toDouble())
    if (angle < 0) angle += 360.0
    if (angle > 180) angle = 360.0 - angle
    return angle
}

/**
 * Thuật toán Ramer-Douglas-Peucker để đơn giản hóa đường đi.
 */
private fun simplifyPath(points: List<Offset>, epsilon: Float): List<Offset> {
    if (points.size < 3) return points
    var dmax = 0f
    var index = 0
    val end = points.size - 1
    for (i in 1 until end) {
        val d = perpendicularDistance(points[i], points[0], points[end])
        if (d > dmax) {
            index = i
            dmax = d
        }
    }
    return if (dmax > epsilon) {
        val recResults1 = simplifyPath(points.subList(0, index + 1), epsilon)
        val recResults2 = simplifyPath(points.subList(index, points.size), epsilon)
        recResults1.subList(0, recResults1.size - 1) + recResults2
    } else {
        listOf(points[0], points[end])
    }
}

private fun perpendicularDistance(pt: Offset, lineStart: Offset, lineEnd: Offset): Float {
    val dx = lineEnd.x - lineStart.x
    val dy = lineEnd.y - lineStart.y
    val mag = sqrt(dx * dx + dy * dy)
    if (mag == 0f) return pt.distanceTo(lineStart)
    val u = ((pt.x - lineStart.x) * dx + (pt.y - lineStart.y) * dy) / (mag * mag)
    val closestPoint = when {
        u < 0 -> lineStart
        u > 1 -> lineEnd
        else -> Offset(lineStart.x + u * dx, lineStart.y + u * dy)
    }
    return pt.distanceTo(closestPoint)
}


/**
 * Hàm chính để nhận diện hình dạng từ một đường vẽ.
 */
fun detectShape(path: DrawPath): DetectedShape {
    val points = path.points.map { it.offset }
    if (points.size < 10) return DetectedShape.UNKNOWN

    // 1. Kiểm tra có phải hình khép kín
    val pathLength = (1 until points.size).sumOf { points[it - 1].distanceTo(points[it]).toDouble() }.toFloat()
    val closingDistance = points.first().distanceTo(points.last())
    if (closingDistance > pathLength / 4.0f) {
        return DetectedShape.UNKNOWN
    }

    // 2. Đơn giản hóa đường đi để tìm các đỉnh

    // Tạo hình chữ nhật bao quanh (bounding box) một cách chính xác
    val rect = Rect(
        left = points.minOf { it.x },
        top = points.minOf { it.y },
        right = points.maxOf { it.x },
        bottom = points.maxOf { it.y }
    )


    val epsilon = rect.maxDimension * 0.15f
    val vertices = simplifyPath(points, epsilon)

    // 3. Nhận dạng dựa trên số đỉnh
    when (vertices.size - 1) { // Trừ 1 vì điểm đầu và cuối có thể trùng nhau trong hình khép kín
        3 -> { // Hình tam giác
            return DetectedShape.TRIANGLE
        }
        4 -> { // Hình vuông/chữ nhật
            val angles = (0..3).map {
                getAngle(vertices[(it + 3) % 4], vertices[it], vertices[(it + 1) % 4])
            }
            // Kiểm tra các góc có gần 90 độ không
            if (angles.all { it in 70.0..110.0 }) {
                return DetectedShape.SQUARE
            }
        }
    }

    // 4. Kiểm tra hình tròn
    val centroid = Offset(points.map { it.x }.average().toFloat(), points.map { it.y }.average().toFloat())
    val avgRadius = points.map { it.distanceTo(centroid) }.average().toFloat()
    val stdDev = try {
        sqrt(points.map { (it.distanceTo(centroid) - avgRadius).pow(2) }.average().toFloat())
    } catch (e: Exception) {
        Log.d("Toannn error : ", e.message.toString())
        Float.MAX_VALUE
    }
    if (stdDev < avgRadius * 0.25f) {
        return DetectedShape.CIRCLE
    }

    return DetectedShape.UNKNOWN
}
