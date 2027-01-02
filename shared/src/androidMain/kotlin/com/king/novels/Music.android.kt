package com.king.novels

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts

/**
 * 选本地音乐（可多选）。SAF 返回的 content:// 要顺手拿持久授权，
 * 不然下次开 App 库里的歌全是「打不开」。
 */
object AudioPicker {
    private var launcher: ActivityResultLauncher<Array<String>>? = null
    private var pending: ((List<Track>) -> Unit)? = null

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            val cb = pending
            pending = null
            if (uris == null || uris.isEmpty()) {
                cb?.invoke(emptyList()); return@registerForActivityResult
            }
            val cr = AndroidApp.context.contentResolver
            val out = ArrayList<Track>()
            uris.forEach { uri ->
                runCatching {
                    cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val t = readTrack(uri) ?: return@forEach
                out.add(t)
            }
            AppLog.i("music", "选歌 ${uris.size} 个，读出 ${out.size} 首")
            cb?.invoke(out)
        }
    }

    fun pick(cb: (List<Track>) -> Unit) {
        pending = cb
        val l = launcher
        if (l == null) cb(emptyList())
        else l.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream"))
    }

    /** 文件名、标题、艺人、时长、格式、大小、码率、采样率：能读到几个算几个 */
    private fun readTrack(uri: Uri): Track? {
        val cr = AndroidApp.context.contentResolver
        var name = uri.lastPathSegment.orEmpty()
        var size = 0L
        runCatching {
            cr.query(uri, null, null, null, null)?.use { c ->
                val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val s = c.getColumnIndex(OpenableColumns.SIZE)
                if (c.moveToFirst()) {
                    if (n >= 0) c.getString(n)?.let { name = it }
                    if (s >= 0) size = c.getLong(s)
                }
            }
        }
        val ext = audioExt(name).ifBlank { audioExt(uri.toString()) }
        var title = name.substringBeforeLast('.').ifBlank { "未命名" }
        var artist = ""
        var album = ""
        var dur = 0L
        var bitrate = 0
        var sampleRate = 0
        runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(AndroidApp.context, uri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { if (it.isNotBlank()) title = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { artist = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let { album = it }
            dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            bitrate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let { sampleRate = it }
            mmr.release()
        }
        return Track(
            uri = uri.toString(), title = title, artist = artist, album = album,
            durMs = dur, format = ext, size = size, bitrate = bitrate, sampleRate = sampleRate
        )
    }
}

/**
 * 本地音乐播放：一台 MediaPlayer 只装一首，切歌就重来。
 * 系统 MediaPlayer 认 MP3/M4A(AAC)/FLAC/WAV/OGG/OPUS/AMR/MIDI，
 * ape、wma 这类大多解不了 —— prepare 抛异常就返回 false，界面照实提示。
 */
actual object MusicEngine {
    private var mp: MediaPlayer? = null
    private var endCb: (() -> Unit)? = null
    private var curUri: String = ""

    actual fun pick(onDone: (List<Track>) -> Unit) = AudioPicker.pick(onDone)

    actual fun play(uri: String, onEnd: () -> Unit): Boolean {
        release()
        val ctx = AndroidApp.activity?.applicationContext ?: return false
        val p = MediaPlayer()
        return try {
            p.setDataSource(ctx, Uri.parse(uri))
            p.isLooping = false
            // 放完不在回调栈里直接换歌：先回主线程，再让上层去挑下一首
            p.setOnCompletionListener {
                val cb = endCb
                android.os.Handler(android.os.Looper.getMainLooper()).post { cb?.invoke() }
            }
            p.setOnErrorListener { _, what, extra ->
                AppLog.i("music", "播放出错 what=$what extra=$extra")
                true
            }
            p.prepare()
            p.start()
            mp = p
            curUri = uri
            endCb = onEnd
            AppLog.i("music", "开始播放 $uri 时长=${p.duration}ms")
            true
        } catch (t: Throwable) {
            AppLog.i("music", "解不了这个格式：${t.message}")
            runCatching { p.release() }
            false
        }
    }

    /** 只装载并定位到 startMs，不 start；冷启动恢复上次曲目后，用户点播放再续上位置 */
    actual fun prepare(uri: String, startMs: Long): Boolean {
        release()
        val ctx = AndroidApp.activity?.applicationContext ?: return false
        val p = MediaPlayer()
        return try {
            p.setDataSource(ctx, Uri.parse(uri))
            p.isLooping = false
            p.setOnCompletionListener {
                val cb = endCb
                android.os.Handler(android.os.Looper.getMainLooper()).post { cb?.invoke() }
            }
            p.setOnErrorListener { _, what, extra ->
                AppLog.i("music", "装载出错 what=$what extra=$extra")
                true
            }
            p.prepare()
            if (startMs > 0) p.seekTo(startMs.toInt())
            mp = p
            curUri = uri
            true
        } catch (t: Throwable) {
            AppLog.i("music", "装载不了这个格式：${t.message}")
            runCatching { p.release() }
            false
        }
    }

    actual fun resume(): Boolean {
        val p = mp ?: return false
        return runCatching {
            if (!p.isPlaying) p.start()
            true
        }.getOrDefault(false)
    }

    actual fun pause() {
        runCatching { if (mp?.isPlaying == true) mp?.pause() }
    }

    actual fun stop() {
        runCatching { mp?.stop() }
        release()
    }

    actual fun seek(ms: Long) {
        runCatching { mp?.seekTo(ms.toInt()) }
    }

    actual fun positionMs(): Long = runCatching { mp?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)

    actual fun durationMs(): Long = runCatching { mp?.duration?.toLong() ?: 0L }.getOrDefault(0L)

    private fun release() {
        endCb = null
        runCatching { mp?.release() }
        mp = null
        curUri = ""
    }
}
