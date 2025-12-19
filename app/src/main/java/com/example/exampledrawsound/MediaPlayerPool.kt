package com.example.exampledrawsound

import android.content.Context
import android.media.SoundPool
import android.media.AudioAttributes
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow



class MediaPlayerPool(
    private val context: Context,
    val soundResources: List<Int>,
    private val maxStreams: Int = 10
) {

    private val _isReady = MutableStateFlow(false)
    val isReady = _isReady.asStateFlow()

    private var loadedSounds = 0
    private val soundMap = mutableMapOf<Int, Int>()

    private val soundPool = SoundPool.Builder()
        .setMaxStreams(maxStreams)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    init {
        soundPool.setOnLoadCompleteListener { pool, sampleId, status ->
            if (status == 0) { // status 0 = thành công
                loadedSounds++
                Log.d("MediaPlayerPool", "Loaded sound $sampleId. Progress: $loadedSounds/${soundResources.size}")
                // Nếu đã tải xong tất cả, cập nhật trạng thái sẵn sàng
                if (loadedSounds == soundResources.size) {
                    _isReady.value = true
                    Log.d("MediaPlayerPool", "All sounds are loaded and ready!")
                }
            } else {
                Log.e("MediaPlayerPool", "Error loading sound $sampleId, status: $status")
            }
        }

        // BẮT ĐẦU tải tất cả âm thanh
        Log.d("MediaPlayerPool", "Start pre-loading ${soundResources.size} sounds...")
        soundResources.forEach { resId ->
            // Lưu soundId vào map để sử dụng sau này
            val soundId = soundPool.load(context, resId, 1)
            soundMap[resId] = soundId
        }
    }


    fun playSound(resId: Int, rate: Float = 1.0f, volume: Float = 1.0f) {
        val soundId = soundMap[resId]
        if (soundId != null) {
            soundPool.play(soundId, volume, volume, 1, 0, rate)
        } else {
            Log.w("MediaPlayerPool", "Attempted to play a sound that was not pre-loaded: $resId")
        }
    }

    fun release() {
        soundPool.release()
    }
}
