package com.example.gamemultiplayerdemo.helper

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.SparseIntArray
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Controller phát hiệu ứng âm thanh độ trễ thấp cho game.
 * - Tối ưu cho <= 5 hiệu ứng (maxStreams = 5)
 * - Preload nhanh, play tức thì
 * - Có clearCache/unload để tránh OutOfMemory
 */
object SoundFxController {

    // Tối đa phát đồng thời 5 stream
    private const val MAX_STREAMS = 5

    private var soundPool: SoundPool? = null
    private var appScope: CoroutineScope? = null

    // Map resId -> soundId trong SoundPool
    private val soundIdMap = SparseIntArray() // thread-safe enough trên main usage
    // Đánh dấu resId đã load xong (để play ngay lập tức)
    private val loaded = ConcurrentHashMap<Int, Boolean>()
    // Track các stream đang phát để có thể stopAll() khi cần
    private val activeStreams = ConcurrentHashMap.newKeySet<Int>()

    // Hạn mức cache (vì bạn nói tối đa 5 âm), có thể đổi
    private var cacheLimit = MAX_STREAMS

    private var isMuted = false

    @Synchronized
    fun init(context: Context, cacheLimit: Int = MAX_STREAMS) {
        if (soundPool != null) return
        this.cacheLimit = cacheLimit.coerceAtLeast(1)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(MAX_STREAMS)
            .setAudioAttributes(attrs)
            .build().apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        // Mark loaded
                        // sampleId -> resId không có sẵn, nên loaded sẽ được set khi load()
                        // Ở đây không làm gì, vì ta set loaded trong load() sau khi add.
                    }
                }
            }

        appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    /**
     * Preload nhanh một danh sách hiệu ứng từ res/raw.
     * Gọi lúc splash/khởi tạo scene để sẵn sàng play lập tức.
     */
    fun preload(context: Context, resIds: List<Int>) {
        ensureInit(context)
        val pool = soundPool ?: return
        trimCacheIfNeeded(resIds.size)

        for (resId in resIds) {
            if (soundIdMap.get(resId) != 0 && loaded[resId] == true) continue
            val sid = pool.load(context, resId, 1)
            soundIdMap.put(resId, sid)
            loaded[resId] = true // SoundPool load rất nhanh cho file nhỏ; đánh dấu ready để play ngay
        }
    }

    /**
     * Play ngay lập tức. Nếu chưa có trong cache, sẽ tự load rồi phát (có thể trễ 1 nhịp).
     * @param vol 0f..1f
     * @param rate 0.5..2.0 (tăng/giảm tốc độ)
     */
    fun play(context: Context, resId: Int, vol: Float = 1f, rate: Float = 1f, loop: Int = 0) {
        ensureInit(context)
        val pool = soundPool ?: return
        if (isMuted) return

        var sid = soundIdMap.get(resId)
        if (sid == 0 || loaded[resId] != true) {
            // Chưa có → load nhanh và phát sau
            trimCacheIfNeeded(1)
            sid = pool.load(context, resId, 1)
            soundIdMap.put(resId, sid)
            loaded[resId] = true
            // Phát sau một khung (delay rất nhỏ) để đảm bảo sample đã sẵn sàng trong đa số trường hợp
            appScope?.launch {
                delay(16) // ~1 frame
                val streamId = pool.play(sid, vol, vol, 1, loop, rate.coerceIn(0.5f, 2f))
                if (streamId != 0) activeStreams += streamId
            }
        } else {
            val streamId = pool.play(sid, vol, vol, 1, loop, rate.coerceIn(0.5f, 2f))
            if (streamId != 0) activeStreams += streamId
        }
    }

    fun stopAll() {
        soundPool?.let { sp ->
            activeStreams.forEach { sid -> sp.stop(sid) }
            activeStreams.clear()
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) stopAll()
    }

    /**
     * Gỡ bớt sample khỏi SoundPool để giảm memory (native).
     * - Nếu bạn truyền keepResIds: giữ lại những id này, còn lại unload.
     * - Nếu không truyền: clear toàn bộ cache (nhưng vẫn giữ SoundPool sống).
     */
    fun clearCache(keepResIds: Set<Int>? = null) {
        val pool = soundPool ?: return
        val toRemove = mutableListOf<Int>()

        // Duyệt map và unload những resId không nằm trong keepResIds
        for (i in 0 until soundIdMap.size()) {
            val resId = soundIdMap.keyAt(i)
            if (keepResIds == null || !keepResIds.contains(resId)) {
                val sid = soundIdMap.valueAt(i)
                pool.unload(sid)
                toRemove += resId
            }
        }

        // Xóa khỏi map & loaded
        toRemove.forEach { resId ->
            soundIdMap.delete(resId)
            loaded.remove(resId)
        }
    }

    /**
     * Giải phóng toàn bộ (gọi khi thoát game hoặc không cần dùng nữa).
     */
    @Synchronized
    fun release() {
        stopAll()
        soundPool?.release()
        soundPool = null

        soundIdMap.clear()
        loaded.clear()
        activeStreams.clear()

        appScope?.cancel()
        appScope = null
    }

    // ========== Helpers ==========

    private fun ensureInit(context: Context) {
        if (soundPool == null) init(context.applicationContext)
    }

    /**
     * Giữ cache không vượt quá cacheLimit:
     * Nếu sắp thêm quá limit, sẽ unload bớt những sample cũ (FIFO đơn giản).
     * Vì bạn chỉ dùng tối đa 5 âm, logic này sẽ rất nhẹ.
     */
    private fun trimCacheIfNeeded(incoming: Int) {
        val pool = soundPool ?: return
        val overshoot = (soundIdMap.size() + incoming) - cacheLimit
        if (overshoot <= 0) return

        // Unload sớm những entry đầu
        val toRemove = overshoot.coerceAtMost(soundIdMap.size())
        val victims = mutableListOf<Int>()
        for (i in 0 until toRemove) {
            val resId = soundIdMap.keyAt(i)
            val sid = soundIdMap.valueAt(i)
            pool.unload(sid)
            victims += resId
        }
        victims.forEach {
            soundIdMap.delete(it)
            loaded.remove(it)
        }
    }
}