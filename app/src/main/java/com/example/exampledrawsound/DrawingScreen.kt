package com.example.exampledrawsound

import android.app.Activity
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.gamemultiplayerdemo.helper.SoundFxController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max
import kotlin.math.min


data class DrawPoint(val offset: Offset, val pressure: Float)


data class DrawPath(
    val points: List<DrawPoint>,
    val color: Color,
    val baseWidth: Float,
    val detectedShape: DetectedShape = DetectedShape.UNKNOWN,
    val soundResId: Int? = null,
)

enum class GameMode {
    FREE_DRAW,
    TEMPLATE_DRAWING
}

data class Particle(
    val id: String = UUID.randomUUID().toString(),
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var color: Color,
    var size: Float,
    var life: Float
)

@Composable
fun DrawingScreen() {
    val particles = remember { mutableStateListOf<Particle>() }

    LaunchedEffect(Unit) {
        while (true) {
            awaitFrame()
            // Dùng iterator để có thể xóa phần tử một cách an toàn trong khi lặp
            val iterator = particles.iterator()
            while (iterator.hasNext()) {
                val particle = iterator.next()

                // Cập nhật vòng đời
                particle.life -= 0.016f // Giảm life theo thời gian

                // Nếu hạt đã hết vòng đời, xóa nó khỏi danh sách và tiếp tục
                if (particle.life <= 0f) {
                    iterator.remove()
                    continue // Bỏ qua việc cập nhật vị trí cho hạt này
                }

                // Cập nhật vị trí dựa trên vận tốc
                particle.x += particle.vx
                particle.y += particle.vy

                // Thêm hiệu ứng trọng lực (tùy chọn)
                particle.vy += 0.1f
            }
        }
    }

    var hideViewConfig by remember { mutableStateOf(false) }
    val listColor = remember {
        listOf(
            listOf(Color.Yellow, Color.Red),
            listOf(Color.Blue, Color.Magenta),
            listOf(Color.Green, Color.Cyan)
        )
    }
    var indexColorSelect by remember { mutableIntStateOf(0) }
    val listColorSelect by remember(indexColorSelect) { mutableStateOf(listColor[indexColorSelect]) }

    val paths = remember { mutableStateListOf<DrawPath>() }
    val currentPoints = remember { mutableStateListOf<DrawPoint>() }

    val baseStrokeWidth by remember { mutableFloatStateOf(30.dp.value) }

    val currentDrawingPath by remember(currentPoints.size, listColorSelect) {
        derivedStateOf {
            if (currentPoints.isNotEmpty()) {
                DrawPath(currentPoints.toList(), listColorSelect[0], baseStrokeWidth)
            } else {
                null
            }
        }
    }

    val shakeAmount = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var replayingPathIndex by remember { mutableStateOf<Int?>(null) }
    var undoingPath by remember { mutableStateOf<DrawPath?>(null) }
    val undoProgress = remember { Animatable(0f) }

    val pathClickTolerance = 40f

    val context = LocalContext.current
    val soundResources1 = remember {

        listOf(
            R.raw.si,
            R.raw.la,
            R.raw.sol,
            R.raw.fa,
            R.raw.mi,
            R.raw.re,
            R.raw.sound_do,
        )
    }

    val soundResources2 = remember {
                listOf(
            R.raw.do_c,
            R.raw.re_c,
            R.raw.mi_c,
            R.raw.pha_c,
            R.raw.sol_c,
            R.raw.la_c,
            R.raw.si_c
        )
    }

    val mediaPlayerPool = remember { MediaPlayerPool(context , soundResources = soundResources1 + soundResources2) }
    var templatePath by remember { mutableStateOf<List<DrawPoint>?>(null) }
    var hasWon by remember { mutableStateOf(false) }
    var gameMode by remember { mutableStateOf(GameMode.FREE_DRAW) }
    val timeGame = 60
    var timeLeft by remember { mutableIntStateOf(timeGame) }
    var score by remember { mutableIntStateOf(0) }
    var isGameActive by remember { mutableStateOf(false) }
    var isGameOver by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(isGameActive, gameMode) {
        if (isGameActive && gameMode == GameMode.TEMPLATE_DRAWING) {
            // Reset lại trạng thái khi game bắt đầu
            timeLeft = timeGame
            score = 0
            isGameOver = false
            paths.clear()
            currentPoints.clear()
            hasWon = false
            templatePath = createRandomTemplate(500f, 500f)
            // Bắt đầu đếm ngược
            scope.launch {
                // Thêm điều kiện kiểm tra gameMode trong vòng lặp
                while (timeLeft > 0 && isGameActive && gameMode == GameMode.TEMPLATE_DRAWING) {
                    delay(1000)
                    timeLeft--
                }

                // Hết giờ hoặc chuyển mode
                if (isGameActive && gameMode == GameMode.TEMPLATE_DRAWING) {
                    isGameActive = false
                    isGameOver = true
                }
            }
        } else {
            isGameActive = false
        }
    }


    DisposableEffect(Unit) {
        onDispose {
            mediaPlayerPool.release()
        }
    }
    // hide navigation & screen orientation landscape
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(Unit) {
            val activity = view.context as Activity
            val window = activity.window
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            onDispose {

            }
        }
    }

    LaunchedEffect(Unit) {
        SoundFxController.preload(
            context, listOf(
                R.raw.select_item,
            )
        )
    }

    var isSequencerPlaying by remember { mutableStateOf(false) }
    val tempoBPM by remember { mutableIntStateOf(120) }

    val playHeadPositionX = remember { Animatable(0f) }

    val playingPaths = remember { mutableStateListOf<DrawPath>() }

    var canvasWidth by remember { mutableFloatStateOf(0f) }


    LaunchedEffect(isSequencerPlaying, tempoBPM, canvasWidth, paths.size) {
        if (isSequencerPlaying && canvasWidth > 0f) {
            val totalDuration = 4000L

            // Vòng lặp chính điều khiển playhead và animation
            while (isSequencerPlaying) {
                // 1. CHUẨN BỊ CHO VÒNG LẶP MỚI
                playingPaths.clear()
                playHeadPositionX.snapTo(0f)

                // 2. KHỞI CHẠY ANIMATION PLAYHEAD
                // Sử dụng một coroutine riêng để chạy animation di chuyển của playhead
                val animationJob = launch {
                    playHeadPositionX.animateTo(
                        targetValue = canvasWidth,
                        animationSpec = tween(
                            durationMillis = totalDuration.toInt(),
                            easing = LinearEasing
                        )
                    )
                }


                val checkCollisionJob = launch {
                    while (animationJob.isActive) {
                        val currentX = playHeadPositionX.value
                        val frameWidth = 15f // Độ rộng của "vùng quét" của playhead, có thể điều chỉnh

                        // KIỂM TRA ĐỂ KÍCH HOẠT NÉT VẼ MỚI
                        paths.forEach { path ->
                            val startX = path.points.firstOrNull()?.offset?.x
                            // Điều kiện: playhead vừa lướt qua điểm bắt đầu VÀ nét vẽ chưa được kích hoạt
                            if (startX != null && startX >= currentX && startX < currentX + frameWidth && !playingPaths.contains(path)) {
                                // Thêm vào danh sách để chạy animation
                                playingPaths.add(path)

                                // Phát âm thanh
                                path.soundResId?.let { soundId ->
                                    mediaPlayerPool.playSound(soundId)
                                }

                                // Kích hoạt các hiệu ứng khác (rung, toast, v.v.)
                                val pathIndex = paths.indexOf(path)
                                replayingPathIndex = pathIndex // Biến này cần được khai báo ở scope ngoài
                                // Chạy animation rung trên Main thread
                                launch(Dispatchers.Main) {
                                    shakeAmount.snapTo(10f)
                                    shakeAmount.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(durationMillis = 500)
                                    )
                                }
                            }
                        }

                        playingPaths.removeAll { path ->
                            val endX = path.points.maxOfOrNull { it.offset.x } ?: 0f
                            endX < currentX
                        }

                        delay(16) // Chờ đến frame tiếp theo (khoảng 60fps)
                    }
                }

                // Chờ cả animation và vòng lặp kiểm tra hoàn tất trước khi bắt đầu vòng mới
                joinAll(animationJob, checkCollisionJob)
            }
        } else {
            playHeadPositionX.stop()
            playHeadPositionX.snapTo(0f)
            playingPaths.clear()
        }
    }

    Box{

        Box(modifier = Modifier.fillMaxSize()) {

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .clipToBounds()
                    .pointerInput(listColorSelect) {
                        awaitPointerEventScope {
                            while (true) {
                                // 1. Chờ sự kiện nhấn xuống (press)
                                val down = awaitPointerEvent()
                                val downPosition = down.changes.first().position

                                var pathClicked =
                                    false // Biến cờ để kiểm tra có nhấn trúng nét vẽ
                                var clickedPathIndex = -1

                                // --- LOGIC MỚI: KIỂM TRA NHẤN TRÚNG NÉT VẼ CÓ SẴN ---
                                // Lặp ngược để ưu tiên nét vẽ ở trên cùng
                                for (i in paths.indices.reversed()) {
                                    val path = paths[i]
                                    // Kiểm tra xem có điểm nào trên nét vẽ đủ gần vị trí nhấn
                                    val isCloseEnough = path.points.any { point ->
                                        point.offset.distanceTo(downPosition) < pathClickTolerance
                                    }

                                    if (isCloseEnough) {
                                        pathClicked = true
                                        clickedPathIndex = i
                                        // Hủy các sự kiện con trỏ
                                        down.changes.forEach { it.consume() }
                                        break
                                    }
                                }

                                if (pathClicked) {
                                    // 1. Lấy ra nét vẽ đã được nhấn
                                    val pathToPlay = paths[clickedPathIndex]

                                    // 2. Kiểm tra xem nó có âm thanh được gán không
                                    pathToPlay.soundResId?.let { soundId ->
                                        mediaPlayerPool.playSound(soundId)
                                    }
                                    scope.launch {
                                        replayingPathIndex = clickedPathIndex
                                        shakeAmount.snapTo(10f)
                                        shakeAmount.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = 500)
                                        )
                                        // Xóa trạng thái hiệu ứng
                                        if (replayingPathIndex == clickedPathIndex) {
                                            replayingPathIndex = null
                                        }
                                    }
                                    var up =
                                        awaitPointerEvent(PointerEventPass.Main)
                                    while (up.changes.any { it.pressed }) {
                                        up =
                                            awaitPointerEvent(PointerEventPass.Main)
                                    }
                                } else {
                                    // Khởi tạo đường vẽ mới
                                    down.changes.forEach { change ->
                                        val point = DrawPoint(change.position, change.pressure)
                                        currentPoints.add(point)
                                        change.consume()
                                    }

                                    // 2. Sự kiện di chuyển
                                    var isDrawing = true
                                    while (isDrawing) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.all { !it.pressed }) {
                                            isDrawing = false
                                        } else {
                                            event.changes.forEach { change ->
                                                val point =
                                                    DrawPoint(change.position, change.pressure)
                                                currentPoints.add(point)
                                                change.consume()
                                            }
                                        }
                                    }

                                    // 3. onDragEnd
                                    if (currentPoints.size > 5) {
                                        when (gameMode) {
                                            GameMode.TEMPLATE_DRAWING -> {
                                                val primaryColor = listColorSelect[0]
                                                val assignedSound = soundResources1.random()
                                                val newPath = DrawPath(
                                                    points = currentPoints.toList(),
                                                    color = primaryColor, // Luôn dùng màu chính
                                                    baseWidth = baseStrokeWidth,
                                                    soundResId = assignedSound
                                                )

                                                mediaPlayerPool.playSound(assignedSound)

                                                scope.launch {
                                                    paths.add(newPath)
                                                    val newPathIndex = paths.size - 1
                                                    replayingPathIndex = newPathIndex
                                                    shakeAmount.snapTo(10f)
                                                    shakeAmount.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = tween(durationMillis = 500)
                                                    )
                                                    templatePath?.let { templatePoints ->
                                                        val similarity = calculateSimilarity(
                                                            newPath.points,
                                                            templatePoints
                                                        )
                                                        if (similarity > 0.95f) {
                                                            score++
                                                            hasWon = true
                                                            Toast.makeText(
                                                                context,
                                                                "Correct! Similarity: ${
                                                                    "%.1f".format(similarity * 100)
                                                                }%",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                            scope.launch {
                                                                delay(500) // Đợi một chút
                                                                // Tạo hình mẫu mới và reset
                                                                templatePath =
                                                                    createRandomTemplate(500f, 500f)
                                                                paths.clear()
                                                                hasWon = false
                                                            }
                                                        } else {
                                                            Toast.makeText(
                                                                context,
                                                                "Similarity: ${
                                                                    "%.1f".format(similarity * 100)
                                                                }%",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                            scope.launch {
                                                                delay(500)
                                                                paths.clear()
                                                                hasWon = false
                                                            }
                                                        }
                                                    }
                                                    if (replayingPathIndex == newPathIndex) {
                                                        replayingPathIndex = null
                                                    }
                                                }
                                            }

                                            GameMode.FREE_DRAW -> {
                                                val primaryColor = listColorSelect[0]
                                                val secondaryColor = listColorSelect[1]

                                                val detectedShape = detectShape(
                                                    DrawPath(
                                                        currentPoints.toList(),
                                                        primaryColor,
                                                        baseStrokeWidth
                                                    )
                                                )

                                                val centerX =
                                                    currentPoints.map { it.offset.x }.average()
                                                        .toFloat()
                                                val centerY =
                                                    currentPoints.map { it.offset.y }.average()
                                                        .toFloat()
                                                val canvasHeight = size.height

                                                val soundIndex =
                                                    ((centerY / canvasHeight) * soundResources1.size).toInt()
                                                        .coerceIn(0, soundResources1.size - 1)

                                                val assignedSound =
                                                    if (detectedShape == DetectedShape.CIRCLE || detectedShape == DetectedShape.SQUARE) soundResources2[soundIndex] else soundResources1[soundIndex]

                                                // Tạo ra 30 hạt
                                                (0..30).forEach { i ->
                                                    val angle = Math.random() * 2 * Math.PI
                                                    val speed =
                                                        (Math.random() * 8 + 2).toFloat()
                                                    val particle = Particle(
                                                        x = centerX,
                                                        y = centerY,
                                                        vx = kotlin.math.cos(angle)
                                                            .toFloat() * speed,
                                                        vy = kotlin.math.sin(angle)
                                                            .toFloat() * speed,
                                                        color = listOf(
                                                            primaryColor,
                                                            secondaryColor,
                                                            Color.Yellow
                                                        ).random(),
                                                        size = (Math.random() * 8 + 5).toFloat(),
                                                        life = 1f // Vòng đời ban đầu
                                                    )
                                                    particles.add(particle)
                                                }

                                                val shapeColor = when (detectedShape) {
                                                    DetectedShape.SQUARE, DetectedShape.CIRCLE -> secondaryColor
                                                    else -> primaryColor
                                                }
                                                val newPath =
                                                    DrawPath(
                                                        currentPoints.toList(),
                                                        shapeColor,
                                                        baseStrokeWidth,
                                                        detectedShape,
                                                        soundResId = assignedSound
                                                    )

                                                mediaPlayerPool.playSound(assignedSound)

                                                scope.launch {
                                                    paths.add(newPath)
                                                    val newPathIndex = paths.size - 1
                                                    replayingPathIndex = newPathIndex
                                                    shakeAmount.snapTo(10f)
                                                    shakeAmount.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = tween(durationMillis = 500)
                                                    )
                                                    if (replayingPathIndex == newPathIndex) {
                                                        replayingPathIndex = null
                                                    }
                                                }
                                            }
                                        }
                                        currentPoints.clear()

                                    } else {
                                        currentPoints.clear()
                                    }
                                }
                            }
                        }
                    }

            )
            {
                canvasWidth = size.width
                if (gameMode == GameMode.TEMPLATE_DRAWING && !hasWon) {
                    templatePath?.let { points ->
                        if (points.size >= 2) {
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(points.first().offset.x, points.first().offset.y)
                                for (i in 1 until points.size) {
                                    lineTo(points[i].offset.x, points[i].offset.y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = listColorSelect[0],
                                style = Stroke(width = baseStrokeWidth * 0.8f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Vẽ các đường đã lưu
                paths.forEachIndexed { index, path ->
                    if (index == replayingPathIndex) {
                        // Nếu đúng, vẽ với hiệu ứng rung
                        val shakeValue = shakeAmount.value
                        val shakenPath = path.copy(
                            points = path.points.map { point ->
                                point.copy(
                                    offset = Offset(
                                        x = point.offset.x + ((-1..1).random() * shakeValue),
                                        y = point.offset.y + ((-1..1).random() * shakeValue)
                                    )
                                )
                            }
                        )
                        drawPathOnCanvas(shakenPath)
                    } else {
                        drawPathOnCanvas(path)
                    }
                }

                currentDrawingPath?.let { drawingPath ->
                    drawPathOnCanvas(drawingPath)
                }

                undoingPath?.let { path ->
                    val progress = undoProgress.value

                    val pointsToShowCount = (path.points.size * (1f - progress)).toInt()

                    if (pointsToShowCount >= 2) {
                        val partialPath = path.copy(
                            points = path.points.subList(0, pointsToShowCount)
                        )
                        drawPathOnCanvas(partialPath)
                    }
                }
                particles.forEach { particle ->
                    // Vẽ hạt với độ trong suốt giảm dần theo vòng đời
                    drawCircle(
                        color = particle.color,
                        radius = particle.size * particle.life,
                        center = Offset(particle.x, particle.y),
                        alpha = particle.life.coerceIn(0f, 1f)
                    )
                }

            }

            // UI Bottom Action
            if(!hideViewConfig){
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                )
                {

                    if(gameMode == GameMode.FREE_DRAW){
                        Row(modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                SoundFxController.play(context, R.raw.select_item)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val nextIndex = if (indexColorSelect < listColor.size - 1) {
                                    indexColorSelect + 1
                                } else {
                                    0
                                }
                                indexColorSelect = nextIndex

                                // 2. Lấy bộ màu mới
                                val newColorList = listColor[nextIndex]
                                val newPrimaryColor = newColorList[0]
                                val newSecondaryColor = newColorList[1]

                                // 3. Cập nhật lại màu cho TẤT CẢ các nét vẽ đã có
                                val updatedPaths = paths.map { existingPath ->
                                    val newPathColor = when (existingPath.detectedShape) {
                                        // Nếu là hình đặc biệt, dùng màu phụ
                                        DetectedShape.SQUARE, DetectedShape.TRIANGLE, DetectedShape.CIRCLE -> newSecondaryColor
                                        // Nếu là nét vẽ thường, dùng màu chính
                                        else -> newPrimaryColor
                                    }
                                    existingPath.copy(color = newPathColor)
                                }

                                // 4. Xóa các đường cũ và thêm lại các đường đã cập nhật
                                paths.clear()
                                paths.addAll(updatedPaths)
                            }

                        )
                        {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(color = listColorSelect[0])
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(color = listColorSelect[1])
                            )
                        }
                        Spacer(modifier = Modifier.width(20.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (paths.isNotEmpty() && undoingPath == null) Color.Blue else Color(
                                        0xFF9CA5D3
                                    )
                                )
                                .padding(vertical = 10.dp, horizontal = 20.dp)
                                .clickable(enabled = paths.isNotEmpty() && undoingPath == null) {
                                    SoundFxController.play(context, R.raw.select_item)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isSequencerPlaying = !isSequencerPlaying
                                }
                            ,
                            contentAlignment = Alignment.Center
                        ){
                            Text(text = if (isSequencerPlaying) "pause" else "play", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        }
                    }

                    Spacer(modifier = Modifier.width(20.dp))
                    Box(
                        modifier = Modifier
                            .clickable(enabled = paths.isNotEmpty() && undoingPath == null) {
                                SoundFxController.play(context, R.raw.select_item)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (paths.isNotEmpty() && undoingPath == null) {
                                    scope.launch {
                                        // 1. Lấy nét vẽ cuối và xóa nó khỏi danh sách
                                        val pathToUndo = paths.removeAt(paths.size - 1)
                                        undoingPath = pathToUndo

                                        // 2. Chạy animation
                                        undoProgress.snapTo(0f)
                                        undoProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(durationMillis = 400)
                                        )

                                        // 3. Xóa trạng thái sau khi animation kết thúc
                                        undoingPath = null
                                    }
                                }
                            }
                            .clip(CircleShape)
                            .background(
                                if (paths.isNotEmpty() && undoingPath == null) Color.Blue else Color(
                                    0xFF9CA5D3
                                )
                            )
                            .padding(8.dp)
                    ){
                        Icon(Icons.Default.Refresh, contentDescription = "Undo" , tint = Color.White)
                    }


                    Spacer(modifier = Modifier.width(20.dp))
                    Box(
                        modifier = Modifier
                            .clickable(enabled = paths.isNotEmpty() && undoingPath == null) {
                                SoundFxController.play(context, R.raw.select_item)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                paths.clear()
                                currentPoints.clear()
                            }
                            .clip(CircleShape)
                            .background(
                                if (paths.isNotEmpty() && undoingPath == null) Color.Blue else Color(
                                    0xFF9CA5D3
                                )
                            )
                            .padding(8.dp)
                    ){
                        Icon(Icons.Filled.CleaningServices, contentDescription = "Clear" , tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    IconToggleButton(
                        checked = gameMode == GameMode.TEMPLATE_DRAWING,
                        onCheckedChange = { isChecked ->
                            SoundFxController.play(context, R.raw.select_item)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            gameMode = if (isChecked) GameMode.TEMPLATE_DRAWING else GameMode.FREE_DRAW
                            paths.clear()
                            hasWon = false
                            isGameActive = false
                            isGameOver = false
                            templatePath = if (gameMode == GameMode.TEMPLATE_DRAWING) {
                                createRandomTemplate(500f, 500f)
                            } else {
                                null
                            }
                        },
                        modifier = Modifier
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = if (gameMode == GameMode.TEMPLATE_DRAWING) {
                                Icons.Default.BorderColor
                            } else {
                                Icons.Default.Brush
                            },
                            contentDescription = "Switch Game Mode"
                        )
                    }
                }
            }
            if(gameMode == GameMode.TEMPLATE_DRAWING){
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, start = 80.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                )
                {
                    Text(
                        text = "Time: $timeLeft",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.width(32.dp))
                    Text(
                        text = "Score: $score",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }

                if (!isGameActive)
                {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f))
                            .clickable(enabled = false, onClick = {}),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(300.dp, 150.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .clickable {
                                    SoundFxController.play(context, R.raw.select_item)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isGameActive = true
                                }
                            ,
                            contentAlignment = Alignment.Center
                        ) {
                            if (isGameOver) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ){
                                    Text(
                                        text = "Hết giờ!",
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        modifier = Modifier
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Điểm của bạn: $score",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        modifier = Modifier
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Bấm để chơi lại",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray,
                                        modifier = Modifier
                                    )
                                }

                            } else {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ){
                                    Text(
                                        text = "Bấm để bắt đầu!",
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        modifier = Modifier
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Text(
                                        text = "Vẽ theo mẫu để ghi điểm!",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray,
                                        modifier = Modifier
                                    )
                                }

                            }
                        }
                    }
                }
            }
        }

        // UI Top Action
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Transparent)
                .align(Alignment.TopCenter),
        )
        {
            if(!hideViewConfig){
                IconButton(
                    onClick = {
                        SoundFxController.play(context, R.raw.select_item)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.CenterStart)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }

            IconButton(
                onClick = {
                    SoundFxController.play(context, R.raw.select_item)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    hideViewConfig = !hideViewConfig
                },
                modifier = Modifier
                    .padding(10.dp)
                    .align(Alignment.CenterEnd)
            ) {
                Icon(if(hideViewConfig)Icons.Filled.VisibilityOff else Icons.Default.Visibility, contentDescription = "Eyes")
            }
        }
    }

}


private fun midpoint(start: Offset, end: Offset): Offset {
    return Offset((start.x + end.x) / 2, (start.y + end.y) / 2)
}

private fun DrawScope.drawPathOnCanvas(path: DrawPath) {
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
