package com.king.novels

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 封面缓存：按书 id 存位图，外带一个从封面算出来的「书脊色」。
 * 用的是 Compose 的状态表，拉到封面后书脊、宫格、列表会自己重画。
 */
object Covers {
    val map: SnapshotStateMap<String, ImageBitmap> = mutableStateMapOf()
    val tint: SnapshotStateMap<String, Color> = mutableStateMapOf()
    private val busy = HashSet<String>()

    fun bitmap(id: String): ImageBitmap? = map[id]

    fun spineColor(id: String): Color? = tint[id]

    /** 「缓存清理」用：把解好的封面全放掉，回到书架再按需重新解码 */
    fun clearAll() {
        map.clear()
        tint.clear()
        busy.clear()
        AppLog.i("cache", "清空封面缓存")
    }

    /** 拉一次封面（同一本只拉一次，失败也记下来，别每帧重试） */
    suspend fun ensure(id: String) {
        if (map.containsKey(id) || !busy.add(id)) return
        // 每本书一张 512px 的缩略图落在 filesDir 里：冷启动第一帧就有封面，
        // 不再「每次进书架一本本重新解、闪一下才出图」
        val thumbRel = "coverthumbs/" + id.replace(':', '_').replace('/', '_') + ".png"
        try {
            val cached = withContext(Dispatchers.IO) {
                if (fsExists(thumbRel)) fsReadBytes(thumbRel) else null
            }
            if (cached != null) {
                val bmp = withContext(Dispatchers.Default) { decodeImageBytes(cached, 512) }
                if (bmp != null) {
                    map[id] = bmp
                    withContext(Dispatchers.Default) { averageColor(bmp) }?.let { tint[id] = it }
                    AppLog.i("cover", "封面读缓存 $id")
                    return
                }
            }
            val def = Library.defaultCover()
            if (Library.coverDefaultAll() && def.isNotBlank()) {
                // 全部用默认封面：不管书自己有没有封面，都解这一张
                val bytes = withContext(Dispatchers.IO) { fsReadBytes(def) } ?: return
                val bmp = withContext(Dispatchers.Default) { decodeImageBytes(bytes, maxSide = 1080) } ?: return
                map[id] = bmp
                val c = withContext(Dispatchers.Default) { averageColor(bmp) }
                if (c != null) tint[id] = c
                cacheThumb(bytes, thumbRel)
                return
            }
            val book = Library.book(id)
            val bytes = if (book != null && book.kind == "local") {
                val rel = book.cover
                if (rel.isBlank()) return
                withContext(Dispatchers.IO) { fsReadBytes(rel) }
            } else {
                val key = Library.serverName(id) ?: id.removePrefix("srv:")
                Api.cover(key)
            } ?: return
            val bmp = withContext(Dispatchers.Default) { decodeImageBytes(bytes, maxSide = 1080) } ?: return
            map[id] = bmp
            // 取平均色要整张像素图读一遍，这一步挪到 Default 线程——
            // 原来是跟解码一起在组合线程（主线程）上跑，首页一次进七八本就会顿
            val c = withContext(Dispatchers.Default) { averageColor(bmp) }
            if (c != null) tint[id] = c
            cacheThumb(bytes, thumbRel)
        } catch (e: Throwable) {
            AppLog.i("cover", "封面失败 $id ${e.message ?: e::class.simpleName}")
        } finally {
            busy.remove(id)
        }
    }

    /** 把原图再解一张 512px 的缩略图落盘，下次冷启动直接读它 */
    private suspend fun cacheThumb(bytes: ByteArray, rel: String) {
        withContext(Dispatchers.Default) {
            decodeImageBytes(bytes, 512)?.let { saveBitmapPng(it, rel) }
        }
    }

    /** 封面平均色，压一点饱和度当书脊底色用 */
    private fun averageColor(b: ImageBitmap): Color? = runCatching {
        val pm = b.toPixelMap()
        val sx = (pm.width / 14).coerceAtLeast(1)
        val sy = (pm.height / 18).coerceAtLeast(1)
        var r = 0.0; var g = 0.0; var b0 = 0.0; var n = 0
        var y = sy / 2
        while (y < pm.height) {
            var x = sx / 2
            while (x < pm.width) {
                val c = pm[x, y]
                if (c.alpha > 0.5f) {
                    r += c.red.toDouble(); g += c.green.toDouble(); b0 += c.blue.toDouble(); n++
                }
                x += sx
            }
            y += sy
        }
        if (n == 0) null else {
            var rr = (r / n).toFloat(); var gg = (g / n).toFloat(); var bb = (b0 / n).toFloat()
            // 往中间拉一档，太艳的颜色做书脊会跳
            val avg = (rr + gg + bb) / 3f
            rr = rr * 0.72f + avg * 0.28f
            gg = gg * 0.72f + avg * 0.28f
            bb = bb * 0.72f + avg * 0.28f
            val lum = rr * 0.30f + gg * 0.55f + bb * 0.15f
            if (lum < 0.42f) { rr += 0.10f; gg += 0.10f; bb += 0.10f }
            Color(rr.coerceIn(0f, 1f), gg.coerceIn(0f, 1f), bb.coerceIn(0f, 1f))
        }
    }.getOrNull()
}
