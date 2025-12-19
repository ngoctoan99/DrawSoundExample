package com.example.exampledrawsound

import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.random.Random

enum class TemplateShape {
    CIRCLE,
    SQUARE,
    STAR,
    PINE_TREE,
    HEART,
    CRESCENT_MOON,
    ARROW
}

fun createTemplatePath(shape: TemplateShape, canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    return when (shape) {
        TemplateShape.CIRCLE -> createCircleTemplate(canvasWidth, canvasHeight)
        TemplateShape.SQUARE -> createSquareTemplate(canvasWidth, canvasHeight)
        TemplateShape.STAR -> createStarTemplate(canvasWidth, canvasHeight)
        TemplateShape.PINE_TREE -> createPineTreeTemplate(canvasWidth, canvasHeight)
        TemplateShape.HEART -> createHeartTemplate(canvasWidth, canvasHeight)
        TemplateShape.CRESCENT_MOON -> createCrescentMoonTemplate(canvasWidth, canvasHeight)
        TemplateShape.ARROW -> createArrowTemplate(canvasWidth, canvasHeight)
    }
}

fun createRandomTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // Lấy một hình dạng ngẫu nhiên từ tất cả các giá trị trong enum TemplateShape
    val randomShape = TemplateShape.entries.toTypedArray().random()

    // Gọi hàm createTemplatePath với hình dạng ngẫu nhiên đã chọn
    return createTemplatePath(randomShape, canvasWidth, canvasHeight)
}

fun createHeartTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định tâm của màn hình
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2

    // 2. Định nghĩa kích thước mong muốn của trái tim (ví dụ: 60% chiều rộng màn hình)
    val heartWidth = canvasWidth * 0.6f
    val heartHeight = heartWidth * 0.9f // Chiều cao tương ứng

    // 3. Tính toán các điểm vẽ tương đối với tâm (centerX, centerY)
    val path = android.graphics.Path()
    // Điểm bắt đầu (đỉnh trên của trái tim)
    path.moveTo(centerX, centerY - heartHeight / 2)
    // Vẽ nửa bên phải
    path.cubicTo(
        centerX + heartWidth * 0.7f, // control 1 x
        centerY - heartHeight,       // control 1 y
        centerX + heartWidth * 0.9f, // control 2 x
        centerY + heartHeight * 0.1f, // control 2 y
        centerX,                      // end x (điểm nhọn dưới)
        centerY + heartHeight / 2     // end y
    )
    // Vẽ nửa bên trái
    path.cubicTo(
        centerX - heartWidth * 0.9f, // control 1 x
        centerY + heartHeight * 0.1f, // control 2 y
        centerX - heartWidth * 0.7f, // control 1 y
        centerY - heartHeight,       // end x
        centerX,                      // end y (đỉnh trên)
        centerY - heartHeight / 2
    )

    // 4. Lấy các điểm từ path (phần này không đổi)
    val measure = android.graphics.PathMeasure(path, false)
    val points = mutableListOf<DrawPoint>()
    val step = 10f
    var distance = 0f
    while (distance < measure.length) {
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        points.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
        distance += step
    }
    return points
}
fun createCircleTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định tâm và bán kính
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2
    // Bán kính bằng 30% chiều rộng màn hình
    val radius = canvasWidth * 0.3f

    // 2. Tạo đường dẫn hình tròn
    val path = android.graphics.Path()
    path.addCircle(centerX, centerY, radius, android.graphics.Path.Direction.CW)

    // 3. Lấy mẫu các điểm từ đường dẫn (logic này giống hệt các hàm khác)
    val measure = android.graphics.PathMeasure(path, false)
    val points = mutableListOf<DrawPoint>()
    val step = 10f
    var distance = 0f
    while (distance < measure.length) {
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        points.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
        distance += step
    }
    return points
}
fun createSquareTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định tâm và kích thước
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2
    // Chiều dài cạnh là 60% chiều rộng màn hình
    val sideLength = canvasWidth * 0.6f
    val halfSide = sideLength / 2

    // 2. Tạo đường dẫn hình vuông
    val path = android.graphics.Path()
    // Bắt đầu từ góc trên bên trái
    path.moveTo(centerX - halfSide, centerY - halfSide)
    // Vẽ sang phải
    path.lineTo(centerX + halfSide, centerY - halfSide)
    // Vẽ xuống dưới
    path.lineTo(centerX + halfSide, centerY + halfSide)
    // Vẽ sang trái
    path.lineTo(centerX - halfSide, centerY + halfSide)
    // Nối về điểm bắt đầu
    path.close()

    // 3. Lấy mẫu các điểm từ đường dẫn
    val measure = android.graphics.PathMeasure(path, false)
    val points = mutableListOf<DrawPoint>()
    val step = 10f
    var distance = 0f
    while (distance < measure.length) {
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        points.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
        distance += step
    }
    return points
}

fun createStarTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định tâm và bán kính
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2
    // Bán kính vòng tròn ngoài của ngôi sao
    val outerRadius = canvasWidth * 0.35f
    // Bán kính vòng tròn trong của ngôi sao
    val innerRadius = outerRadius / 2.5f

    // 2. Tạo đường dẫn ngôi sao
    val path = android.graphics.Path()
    val totalPoints = 10 // 5 đỉnh ngoài, 5 đỉnh trong
    var angle = -PI / 2 // Bắt đầu từ đỉnh trên cùng (hướng 12 giờ)

    for (i in 0 until totalPoints) {
        // Chuyển đổi giữa bán kính ngoài và trong
        val radius = if (i % 2 == 0) outerRadius else innerRadius

        val x = centerX + (radius * kotlin.math.cos(angle)).toFloat()
        val y = centerY + (radius * kotlin.math.sin(angle)).toFloat()

        if (i == 0) {
            path.moveTo(x, y)
        } else {
            path.lineTo(x, y)
        }
        angle += PI / 5
    }
    path.close()

    // 3. Lấy mẫu các điểm từ đường dẫn
    val measure = android.graphics.PathMeasure(path, false)
    val points = mutableListOf<DrawPoint>()
    val step = 10f
    var distance = 0f
    while (distance < measure.length) {
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        points.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
        distance += step
    }
    return points
}

fun createPineTreeTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định các thông số chính
    val centerX = canvasWidth / 2
    val totalHeight = canvasHeight * 0.8f // Chiều cao tổng thể của cây
    val trunkWidth = canvasWidth * 0.15f  // Chiều rộng thân cây
    val trunkHeight = totalHeight * 0.2f // Chiều cao thân cây

    val treeTopY = (canvasHeight - totalHeight) / 2 // Tọa độ Y của ngọn cây
    val foliageHeight = totalHeight - trunkHeight // Chiều cao của toàn bộ phần lá cây
    val foliageBottomY = treeTopY + foliageHeight // Tọa độ Y của đáy phần lá

    // Chiều rộng của các tầng lá
    val bottomFoliageWidth = canvasWidth * 0.7f
    val middleFoliageWidth = bottomFoliageWidth * 0.7f
    val topFoliageWidth = middleFoliageWidth * 0.7f

    // Tính toán các mốc tọa độ Y cho mỗi tầng lá
    val tier1Height = foliageHeight * 0.25f
    val tier2Height = foliageHeight * 0.35f
    // val tier3Height = foliageHeight * 0.40f // Tầng 3 chiếm phần còn lại

    val tier1BottomY = treeTopY + tier1Height
    val tier2BottomY = tier1BottomY + tier2Height
    val tier3BottomY = foliageBottomY // Cũng là foliageBottomY

    // 2. Tạo đường dẫn Path
    val path = android.graphics.Path()

    // --- Vẽ Tầng 1 (đỉnh) ---
    path.moveTo(centerX, treeTopY) // Đỉnh ngọn cây
    path.lineTo(centerX + topFoliageWidth / 2, tier1BottomY)
    path.lineTo(centerX - topFoliageWidth / 2, tier1BottomY)
    path.close() // Hoàn thành tam giác tầng 1

    // --- Vẽ Tầng 2 (giữa) ---
    val tier2TopY = treeTopY + tier1Height * 0.7f // Bắt đầu tầng 2 hơi chồng lên tầng 1
    path.moveTo(centerX, tier2TopY)
    path.lineTo(centerX + middleFoliageWidth / 2, tier2BottomY)
    path.lineTo(centerX - middleFoliageWidth / 2, tier2BottomY)
    path.close() // Hoàn thành tam giác tầng 2

    // --- Vẽ Tầng 3 (đáy) ---
    val tier3TopY = tier1BottomY + tier2Height * 0.7f // Bắt đầu tầng 3 hơi chồng lên tầng 2
    path.moveTo(centerX, tier3TopY)
    path.lineTo(centerX + bottomFoliageWidth / 2, tier3BottomY)
    path.lineTo(centerX - bottomFoliageWidth / 2, tier3BottomY)
    path.close() // Hoàn thành tam giác tầng 3

    // --- Vẽ thân cây (hình chữ nhật) ---
    val trunkTopY = foliageBottomY
    val trunkBottomY = trunkTopY + trunkHeight
    path.moveTo(centerX - trunkWidth / 2, trunkTopY)
    path.lineTo(centerX + trunkWidth / 2, trunkTopY)
    path.lineTo(centerX + trunkWidth / 2, trunkBottomY)
    path.lineTo(centerX - trunkWidth / 2, trunkBottomY)
    path.close() // Hoàn thành hình chữ nhật thân cây

    // 3. Lấy mẫu các điểm từ tất cả các phần của đường dẫn
    val points = mutableListOf<DrawPoint>()
    val measure = android.graphics.PathMeasure(path, false)
    val step = 10f // Khoảng cách giữa các điểm

    // Vòng lặp để duyệt qua tất cả các contour (mỗi hình đã close() là một contour)
    do {
        val length = measure.length
        if (length == 0f) continue
        var distance = 0f
        while (distance < length) {
            val coords = floatArrayOf(0f, 0f)
            measure.getPosTan(distance, coords, null)
            points.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
            distance += step
        }
    } while (measure.nextContour()) // Chuyển sang phần tiếp theo (tầng lá 2, 3, thân cây)

    return points
}

fun createArrowTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định các thông số
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2
    val totalLength = canvasWidth * 0.7f
    val headWidth = totalLength * 0.4f
    val headLength = totalLength * 0.3f
    val shaftWidth = headWidth * 0.4f

    // 2. Tạo đường dẫn Path
    val path = android.graphics.Path()

    // Tọa độ các điểm chính của mũi tên (vẽ nằm ngang từ trái sang phải)
    val point1 = Offset(centerX + totalLength / 2, centerY) // Đầu nhọn
    val point2 = Offset(centerX + totalLength / 2 - headLength, centerY - headWidth / 2) // Góc trên của đầu mũi tên
    val point3 = Offset(point2.x, centerY - shaftWidth / 2) // Góc trên của thân
    val point4 = Offset(centerX - totalLength / 2, centerY - shaftWidth / 2) // Đuôi trên
    val point5 = Offset(point4.x, centerY + shaftWidth / 2) // Đuôi dưới
    val point6 = Offset(point3.x, centerY + shaftWidth / 2) // Góc dưới của thân
    val point7 = Offset(point2.x, centerY + headWidth / 2) // Góc dưới của đầu mũi tên

    // Vẽ bằng cách nối các điểm
    path.moveTo(point1.x, point1.y)
    path.lineTo(point2.x, point2.y)
    path.lineTo(point3.x, point3.y)
    path.lineTo(point4.x, point4.y)
    path.lineTo(point5.x, point5.y)
    path.lineTo(point6.x, point6.y)
    path.lineTo(point7.x, point7.y)
    path.close()

    // 3. Lấy mẫu các điểm từ đường dẫn
    val measure = android.graphics.PathMeasure(path, false)
    val drawPoints = mutableListOf<DrawPoint>()
    val step = 10f
    var distance = 0f
    while (distance < measure.length) {
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        drawPoints.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
        distance += step
    }
    return drawPoints
}

fun createCrescentMoonTemplate(canvasWidth: Float, canvasHeight: Float): List<DrawPoint> {
    // 1. Xác định thông số
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2
    val radius = canvasWidth * 0.3f
    val cutoutFactor = 0.6f // Tỷ lệ phần bị "cắn" mất của mặt trăng

    // Hình chữ nhật bao quanh vòng cung bên ngoài
    val outerRect = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
    // Hình chữ nhật bao quanh vòng cung bên trong (phần cắt)
    // Dịch tâm của nó sang phải một chút
    val innerRect = RectF(
        centerX - radius + (radius * (1 - cutoutFactor)),
        centerY - radius,
        centerX + radius + (radius * (1 - cutoutFactor)),
        centerY + radius
    )

    // 2. Tạo đường dẫn Path
    val path = android.graphics.Path()

    // Vẽ vòng cung bên ngoài (nửa bên trái của hình tròn)
    path.addArc(outerRect, 90f, 180f)

    // Vẽ vòng cung bên trong ngược chiều để "cắt" vào hình
    // Tham số cuối `true` để vẽ đường cong ngược chiều
    path.arcTo(innerRect, 270f, -180f)

    path.close()

    // 3. Lấy mẫu các điểm từ đường dẫn
    val measure = android.graphics.PathMeasure(path, false)
    val drawPoints = mutableListOf<DrawPoint>()
    val step = 10f
    var distance = 0f
    while (distance < measure.length) {
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        drawPoints.add(DrawPoint(Offset(coords[0], coords[1]), 1f))
        distance += step
    }
    return drawPoints
}




fun calculateSimilarity(userPoints: List<DrawPoint>, templatePoints: List<DrawPoint>): Float {
    val numPoints = 72 // Số điểm lấy mẫu phải nhất quán

    // Bước 1: Chuẩn hóa cả hai hình thành đám mây điểm có cùng kích thước và vị trí
    val normalizedUserPath = normalizePath(userPoints, numPoints)
    val normalizedTemplatePath = normalizePath(templatePoints, numPoints)

    if (normalizedUserPath.size < numPoints || normalizedTemplatePath.size < numPoints) {
        return 0f
    }

    // Bước 2: Tìm khoảng cách khớp nhất (Path Distance) giữa hai đám mây điểm
    // Đây là phiên bản đơn giản của thuật toán $1 Recognizer
    val distance = cloudDistance(normalizedUserPath, normalizedTemplatePath, numPoints)

    // Bước 3: Chuyển đổi khoảng cách thành điểm tương đồng
    // Công thức: 1 - (distance / max_possible_distance)
    // `targetSize` là 100f. Nửa đường chéo của box 100x100 là 0.5 * sqrt(100^2 + 100^2) ≈ 70.7
    // Đây là một giá trị tham chiếu tốt cho khoảng cách tối đa.
    val maxReferenceDistance = 70.7f
    val similarity = 1f - (distance / maxReferenceDistance)

    return similarity.coerceIn(0f, 1f)
}

/**
 * Tính toán khoảng cách trung bình "khớp nhất" giữa hai đám mây điểm.
 * Thuật toán này sẽ thử bắt đầu so sánh từ mỗi điểm trong `points1` để tìm ra
 * cách ghép cặp nào cho ra tổng khoảng cách nhỏ nhất.
 */
private fun cloudDistance(points1: List<Offset>, points2: List<Offset>, n: Int): Float {
    // Chuyển `points1` thành một mảng có thể truy cập lặp lại (để xoay vòng)
    val unistroke = points1.toMutableList()
    var minDistance = Float.MAX_VALUE

    // Thử bắt đầu so sánh từ mỗi điểm `i` của `points1`
    for (i in 0 until n) {
        // Tính khoảng cách từng cặp điểm (d1) và khoảng cách ngược lại (d2)
        val d1 = pathDistance(unistroke, points2, n)
        val d2 = pathDistance(points2, unistroke, n)
        // Lấy khoảng cách nhỏ nhất trong 2 chiều
        minDistance = kotlin.math.min(minDistance, kotlin.math.min(d1, d2))
        // "Xoay" unistroke: chuyển điểm đầu tiên xuống cuối danh sách
        unistroke.add(unistroke.removeAt(0))
    }
    return minDistance
}

/**
 * Tính tổng khoảng cách từ mỗi điểm trong `points1` đến điểm gần nhất của nó trong `points2`.
 */
private fun pathDistance(points1: List<Offset>, points2: List<Offset>, n: Int): Float {
    var distance = 0f
    for (i in 0 until n) {
        var minPointDistance = Float.MAX_VALUE
        for (j in 0 until n) {
            val d = (points1[i] - points2[j]).getDistance()
            minPointDistance = kotlin.math.min(minPointDistance, d)
        }
        distance += minPointDistance
    }
    return distance / n // Trả về khoảng cách trung bình
}



// Hàm chuẩn hóa một nét vẽ thành một số điểm cố định
fun normalizePath(points: List<DrawPoint>, numPoints: Int = 64, targetSize: Float = 100f): List<Offset> {
    if (points.size < 2) return emptyList()

    // 1. Lấy tổng chiều dài của path
    val path = android.graphics.Path().apply {
        moveTo(points.first().offset.x, points.first().offset.y)
        for (i in 1 until points.size) {
            lineTo(points[i].offset.x, points[i].offset.y)
        }
    }
    val measure = android.graphics.PathMeasure(path, false)
    val length = measure.length

    if (length == 0f) return emptyList()

    // 2. Lấy ra `numPoints` điểm cách đều nhau trên path
    val resampledPoints = List(numPoints) { i ->
        val distance = length * i / (numPoints - 1)
        val coords = floatArrayOf(0f, 0f)
        measure.getPosTan(distance, coords, null)
        Offset(coords[0], coords[1])
    }

    // 3. Tìm bounding box và tâm từ các điểm đã được lấy mẫu lại
    val minX = resampledPoints.minOf { it.x }
    val maxX = resampledPoints.maxOf { it.x }
    val minY = resampledPoints.minOf { it.y }
    val maxY = resampledPoints.maxOf { it.y }

    val width = maxX - minX
    val height = maxY - minY
    val centerX = minX + width / 2
    val centerY = minY + height / 2

    // 4. Tìm tỷ lệ co giãn
    val scale = if (maxOf(width, height) > 0) targetSize / maxOf(width, height) else 1f

    // 5. Chuẩn hóa từng điểm
    return resampledPoints.map { point ->
        val translatedX = point.x - centerX
        val translatedY = point.y - centerY
        Offset(translatedX * scale, translatedY * scale)
    }
}









