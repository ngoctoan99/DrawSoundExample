package com.example.exampledrawsound

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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


data class DrawPoint(val offset: Offset, val pressure: Float)


data class DrawPath(
    val points: List<DrawPoint>,
    val color: Color,
    val baseWidth: Float,
    val detectedShape: DetectedShape = DetectedShape.UNKNOWN,
    val soundResId: Int? = null,
)

enum class GameMode {
    FREE_DRAW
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
    var gameMode by remember { mutableStateOf(GameMode.FREE_DRAW) }
    val haptic = LocalHapticFeedback.current
    var isSequencerPlaying by remember { mutableStateOf(false) }
    val tempoBPM by remember { mutableIntStateOf(120) }
    val playHeadPositionX = remember { Animatable(0f) }
    val playingPaths = remember { mutableStateListOf<DrawPath>() }
    var canvasWidth by remember { mutableFloatStateOf(0f) }
    var canvasHeight by remember { mutableFloatStateOf(0f) }


    LaunchedEffect(Unit) {
        // 1. Preload âm thanh (chạy một lần)
        SoundFxController.preload(
            context, listOf(
                R.raw.select_item,
            )
        )

        // 2. Khởi chạy vòng lặp vô tận để cập nhật animation cho các hạt (particle)
        launch {
            while (true) {
                awaitFrame() // Chờ đến frame tiếp theo để cập nhật UI
                val iterator = particles.iterator()
                while (iterator.hasNext()) {
                    val particle = iterator.next()

                    // Cập nhật vòng đời
                    particle.life -= 0.016f // Giảm life theo thời gian (giả định 60fps)

                    // Nếu hạt đã hết vòng đời, xóa nó khỏi danh sách và tiếp tục
                    if (particle.life <= 0f) {
                        iterator.remove()
                        continue
                    }

                    // Cập nhật vị trí dựa trên vận tốc
                    particle.x += particle.vx
                    particle.y += particle.vy

                    // Thêm hiệu ứng trọng lực (tùy chọn)
                    particle.vy += 0.1f
                }
            }
        }
    }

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

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayerPool.release()
        }
    }


     fun handlePathClick(clickedPathIndex: Int) {
        val pathToPlay = paths[clickedPathIndex]
        pathToPlay.soundResId?.let { soundId ->
            mediaPlayerPool.playSound(soundId)
        }
        scope.launch {
            replayingPathIndex = clickedPathIndex
            shakeAmount.snapTo(10f)
            shakeAmount.animateTo(0f, animationSpec = tween(500))
            // Sau khi animation kết thúc, reset lại index
            if (replayingPathIndex == clickedPathIndex) {
                replayingPathIndex = null
            }
        }
    }

     fun handleDrawingEnd() {
        if (currentPoints.size <= 5) {
            return // Bỏ qua nếu nét vẽ quá ngắn
        }
        if (gameMode == GameMode.FREE_DRAW) {
            val primaryColor = listColorSelect[0]
            val secondaryColor = listColorSelect[1]

            val detectedShape = detectShape(
                DrawPath(currentPoints.toList(), primaryColor, baseStrokeWidth)
            )

            val centerX = currentPoints.map { it.offset.x }.average().toFloat()
            val centerY = currentPoints.map { it.offset.y }.average().toFloat()


            val soundIndex = ((centerY / canvasHeight) * soundResources1.size).toInt()
                .coerceIn(0, soundResources1.size - 1)
            val assignedSound = if (detectedShape in listOf(DetectedShape.CIRCLE, DetectedShape.SQUARE)) {
                soundResources2[soundIndex]
            } else {
                soundResources1[soundIndex]
            }

            // Tạo hạt hiệu ứng
            repeat(30) {
                val angle = Math.random() * 2 * Math.PI
                val speed = (Math.random() * 8 + 2).toFloat()
                particles.add(Particle(
                    x = centerX,
                    y = centerY,
                    vx = kotlin.math.cos(angle).toFloat() * speed,
                    vy = kotlin.math.sin(angle).toFloat() * speed,
                    color = listOf(primaryColor, secondaryColor, Color.Yellow).random(),
                    size = (Math.random() * 8 + 5).toFloat(),
                    life = 1f
                ))
            }

            val shapeColor = when (detectedShape) {
                DetectedShape.SQUARE, DetectedShape.CIRCLE -> secondaryColor
                else -> primaryColor
            }
            val newPath = DrawPath(
                currentPoints.toList(),
                shapeColor,
                baseStrokeWidth,
                detectedShape,
                soundResId = assignedSound
            )

            mediaPlayerPool.playSound(assignedSound)
            paths.add(newPath)

            // Kích hoạt hiệu ứng sau khi thêm path
            scope.launch {
                val newPathIndex = paths.lastIndex
                replayingPathIndex = newPathIndex
                shakeAmount.snapTo(10f)
                shakeAmount.animateTo(0f, animationSpec = tween(500))
                if (replayingPathIndex == newPathIndex) {
                    replayingPathIndex = null
                }
            }
        }
        // TODO: Xử lý các gameMode khác nếu có
    }


    Box{
        Box(modifier = Modifier.fillMaxSize()) {
            // UI CANVAS DRAW
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .clipToBounds()
                    .pointerInput(listColorSelect, gameMode) {
                        detectTapGestures(
                            onTap = { downPosition ->
                                // --- LOGIC 1: XỬ LÝ KHI NGƯỜI DÙNG TAP VÀO MỘT ĐƯỜNG CÓ SẴN ---
                                val clickedPathIndex = paths.indexOfLast { path ->
                                    path.points.any { point ->
                                        point.offset.distanceTo(downPosition) < pathClickTolerance
                                    }
                                }

                                if (clickedPathIndex != -1) {
                                    // Tách logic xử lý click ra một hàm riêng cho gọn
                                    handlePathClick(clickedPathIndex)
                                }
                            }
                        )
                    }
                    .pointerInput(listColorSelect, gameMode) { // Dùng một pointerInput khác cho việc kéo-thả
                        detectDragGestures(
                            onDragStart = { startPosition ->
                                // --- LOGIC 2: BẮT ĐẦU VẼ MỘT ĐƯỜNG MỚI ---
                                currentPoints.add(DrawPoint(startPosition, 1f))
                            },
                            onDrag = { change, _ ->
                                // Thêm điểm vào đường vẽ hiện tại
                                currentPoints.add(DrawPoint(change.position, 1f))
                                change.consume()
                            },
                            onDragEnd = {
                                // Xử lý khi kết thúc vẽ, tách ra hàm riêng
                                handleDrawingEnd()
                                currentPoints.clear() // Luôn dọn dẹp sau khi vẽ xong
                            }
                        )
                    }


            )
            {
                canvasWidth = size.width
                canvasHeight = size.height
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
                // vẽ nét vẽ đang trong quá trình vẽ
                currentDrawingPath?.let { drawingPath ->
                    drawPathOnCanvas(drawingPath)
                }
                // nét vẽ cuối cùng trong quá trình undo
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
                // các hạt hiệu ứng khi vẽ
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
//=========================== UI CONTROL =============================
            // UI BOTTOM ACTION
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

                }
            }
        }
        // UI TOP ACTION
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
