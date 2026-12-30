package com.king.novels

import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import java.util.prefs.Preferences

actual fun platformHttpEngine(): HttpClientEngine = CIO.create()

actual fun pickThemeImage(kind: String, onResult: (String?) -> Unit) { onResult(null) }

actual fun pickCoverImage(onResult: (ByteArray?) -> Unit) { onResult(null) }

actual fun pickFontFile(onResult: (String?) -> Unit) { onResult(null) }

actual fun loadFontFamily(path: String): androidx.compose.ui.text.font.FontFamily? = try {
    val f = java.io.File(path)
    if (!f.exists()) null
    else androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.platform.Font(f))
} catch (e: Throwable) { null }

actual fun loadImageAt(path: String): androidx.compose.ui.graphics.ImageBitmap? = try {
    org.jetbrains.skia.Image.makeFromEncoded(java.io.File(path).readBytes()).toComposeImageBitmap()
} catch (e: Throwable) { null }

actual fun decodeImageBytes(bytes: ByteArray, maxSide: Int): androidx.compose.ui.graphics.ImageBitmap? = try {
    if (bytes.isEmpty()) null
    else org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
} catch (e: Throwable) { null }

actual fun saveBitmapPng(bmp: androidx.compose.ui.graphics.ImageBitmap, rel: String): Boolean = false

actual val isDesktop: Boolean = true

/** 桌面端不接朗读：点了给提示，不悄悄吞掉 */
actual object Speech {
    actual fun available(): Boolean = false
    actual fun speak(text: String, onDone: () -> Unit) {}
    actual fun setRate(rate: Float) {}
    actual fun setPitch(pitch: Float) {}
    actual fun voices(): List<Pair<String, String>> = emptyList()
    actual fun setVoice(id: String) {}
    actual fun stop() {}
    actual fun speaking(): Boolean = false
}

/** 桌面端先不接本地音乐：选歌给空，播放直接失败，界面会照实说 */
actual object MusicEngine {
    actual fun pick(onDone: (List<Track>) -> Unit) { onDone(emptyList()) }
    actual fun play(uri: String, onEnd: () -> Unit): Boolean = false
    actual fun resume(): Boolean = false
    actual fun pause() {}
    actual fun stop() {}
    actual fun seek(ms: Long) {}
    actual fun positionMs(): Long = 0L
    actual fun durationMs(): Long = 0L
}

actual fun batteryPercent(): Int = -1

actual fun statusBarHeightPx(): Int = 0

actual fun navBarHeightPx(): Int = 0

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun localHour(): Int = runCatching {
    java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
}.getOrDefault(12)

actual fun localMinute(): Int = runCatching {
    java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)
}.getOrDefault(0)

actual fun decodeTextWith(bytes: ByteArray, charset: String): String? = runCatching {
    val cs = when (charset.uppercase()) {
        "UTF-8", "UTF8" -> Charsets.UTF_8
        "GBK" -> java.nio.charset.Charset.forName("GBK")
        "GB18030", "GB2312" -> java.nio.charset.Charset.forName("GB18030")
        "BIG5", "BIG-5" -> java.nio.charset.Charset.forName("Big5")
        "UTF-16", "UTF-16LE" -> Charsets.UTF_16LE
        "UTF-16BE" -> Charsets.UTF_16BE
        "ISO-8859-1", "LATIN1" -> Charsets.ISO_8859_1
        else -> java.nio.charset.Charset.forName(charset)
    }
    String(bytes, cs)
}.getOrNull()

actual fun setScreenOrientation(mode: String) {}
actual fun systemDark(): Boolean = false
actual fun systemAccentColor(): Int = 0
actual fun buzz(ms: Int) {}
actual fun setBrightness(pct: Int) {}

actual fun keepScreenOn(on: Boolean) {}
actual fun setSystemBars(hideStatus: Boolean, hideNav: Boolean) {}

actual fun setDisplayCompat(fill: Boolean, expand: Boolean, optOutEdgeToEdge: Boolean) {}

actual fun setEdgeToEdge(on: Boolean, lightIcons: Boolean, bgArgb: Int): Boolean = false

actual fun exitApp() { kotlin.system.exitProcess(0) }

actual fun shareText(text: String) { /* 桌面端没有系统分享，复制交给用户自己 */ }

actual fun openSearch(text: String) { /* 桌面端不跳浏览器 */ }

actual fun lookupWord(word: String) { /* 桌面端没有系统词典，查词只在手机上 */ }

actual fun savePublicText(name: String, text: String): Boolean = try {
    val dir = java.io.File(System.getProperty("user.home"), "NovelDesk")
    dir.mkdirs()
    java.io.File(dir, name).writeText(text)
    true
} catch (e: Throwable) { false }

@androidx.compose.runtime.Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // 桌面端没有系统返回手势，交给 Esc / 关闭按钮
}

actual object Prefs {
    private val node = Preferences.userRoot().node("noveldesk")
    actual fun get(key: String, def: String): String = node.get(key, def)
    actual fun put(key: String, value: String) { node.put(key, value) }
}

actual fun pickTextFile(onResult: (ImportedText?) -> Unit) {
    try {
        val ch = java.awt.FileDialog(null as java.awt.Frame?, "选择 txt 文件", java.awt.FileDialog.LOAD)
        ch.isVisible = true
        val name = ch.file ?: return onResult(null)
        val f = java.io.File(ch.directory, name)
        onResult(ImportedText(name, f.readText()))
    } catch (e: Throwable) { onResult(null) }
}

actual fun saveTextFile(suggestedName: String, text: String, onResult: (Boolean) -> Unit) {
    try {
        val ch = java.awt.FileDialog(null as java.awt.Frame?, "另存备份", java.awt.FileDialog.SAVE)
        ch.file = suggestedName
        ch.isVisible = true
        val name = ch.file ?: return onResult(false)
        java.io.File(ch.directory, name).writeText(text)
        onResult(true)
    } catch (e: Throwable) { onResult(false) }
}

actual fun pickBookFile(onResult: (ImportedFile?) -> Unit) {
    try {
        val ch = java.awt.FileDialog(null as java.awt.Frame?, "选择书籍文件", java.awt.FileDialog.LOAD)
        ch.isVisible = true
        val name = ch.file ?: return onResult(null)
        val f = java.io.File(ch.directory, name)
        onResult(ImportedFile(name, f.readBytes()))
    } catch (e: Throwable) { onResult(null) }
}

actual object PdfPainter {
    actual fun pageCount(rel: String): Int = 0
    actual fun renderPage(rel: String, index: Int, widthPx: Int): androidx.compose.ui.graphics.ImageBitmap? = null
    actual fun forget() {}
}

actual fun pickBookFolder(onResult: (List<ImportedFile>) -> Unit) {
    try {
        val ch = java.awt.FileDialog(null as java.awt.Frame?, "选择书籍文件夹", java.awt.FileDialog.LOAD)
        System.setProperty("apple.awt.fileDialogForDirectories", "true")
        ch.isVisible = true
        val dirName = ch.file ?: return onResult(emptyList())
        val dir = java.io.File(ch.directory, dirName)
        Prefs.put("folderTree", dir.absolutePath)
        val out = ArrayList<ImportedFile>()
        dir.walkTopDown().take(400).forEach { f ->
            if (f.isFile && f.length() in 1..(60L * 1024 * 1024) &&
                f.extension.lowercase() in BookParser.EXTS && out.size < 200
            ) out.add(ImportedFile(f.name, f.readBytes()))
        }
        onResult(out)
    } catch (e: Throwable) { onResult(emptyList()) }
}
actual fun refreshBookFolder(onResult: (List<ImportedFile>) -> Unit) {
    // 桌面端没有「持久授权目录」，记上次挑过的路径，有就重扫一遍
    try {
        val last = Prefs.get("folderTree", "")
        if (last.isBlank()) return onResult(emptyList())
        val dir = java.io.File(last)
        if (!dir.isDirectory) return onResult(emptyList())
        val out = ArrayList<ImportedFile>()
        dir.walkTopDown().take(400).forEach { f ->
            if (f.isFile && f.length() in 1..(60L * 1024 * 1024) &&
                f.extension.lowercase() in BookParser.EXTS && out.size < 200
            ) out.add(ImportedFile(f.name, f.readBytes()))
        }
        onResult(out)
    } catch (e: Throwable) { onResult(emptyList()) }
}

/** 桌面端：扫描用绝对路径当 uri，读的时候直接按路径读 */
actual fun scanBookFolder(pick: Boolean, onResult: (List<ScanItem>, String) -> Unit) {
    try {
        if (pick) {
            val ch = java.awt.FileDialog(null as java.awt.Frame?, "选择书籍文件夹", java.awt.FileDialog.LOAD)
            System.setProperty("apple.awt.fileDialogForDirectories", "true")
            ch.isVisible = true
            val dirName = ch.file ?: return onResult(emptyList(), "")
            val dir = java.io.File(ch.directory, dirName)
            Prefs.put("folderTree", dir.absolutePath)
        }
        val last = Prefs.get("folderTree", "")
        if (last.isBlank()) return onResult(emptyList(), "")
        val dir = java.io.File(last)
        if (!dir.isDirectory) return onResult(emptyList(), "")
        val out = ArrayList<ScanItem>()
        dir.walkTopDown().take(500).forEach { f ->
            if (f.isFile && f.length() in 1..(80L * 1024 * 1024) &&
                f.extension.lowercase() in BookParser.EXTS && out.size < 300
            ) {
                val rel = f.parentFile?.relativeTo(dir)?.path?.replace('\\', '/')?.takeIf { it != "." } ?: ""
                out.add(ScanItem(f.absolutePath, f.name, f.length(), rel))
            }
        }
        onResult(out, dir.name)
    } catch (e: Throwable) { onResult(emptyList(), "") }
}

actual fun readScanItem(item: ScanItem): ByteArray? =
    try { java.io.File(item.uri).readBytes() } catch (e: Throwable) { null }

actual fun takeIncomingOpen(): ImportedFile? = null

actual fun unzipBytes(bytes: ByteArray): Map<String, ByteArray>? = try {
    val out = HashMap<String, ByteArray>()
    java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { z ->
        var e = z.nextEntry
        while (e != null) {
            if (!e.isDirectory && out.size < 4000) out[e.name] = z.readBytes()
            e = z.nextEntry
        }
    }
    if (out.isEmpty()) null else out
} catch (t: Throwable) { null }

actual fun fsWriteBytes(rel: String, bytes: ByteArray): Boolean = try {
    val f = java.io.File(localRoot(), rel)
    f.parentFile?.mkdirs()
    f.writeBytes(bytes)
    true
} catch (t: Throwable) { false }

actual fun fsReadBytes(rel: String): ByteArray? = try {
    val f = java.io.File(localRoot(), rel)
    if (f.exists()) f.readBytes() else null
} catch (t: Throwable) { null }

actual fun decodeBookText(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    val strict = runCatching {
        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()
    if (strict != null && deskTextScore(strict) > 0.55) return strict.removePrefix("\uFEFF")
    var best = ""
    var bestScore = -1.0
    for (n in listOf("GB18030", "UTF-16LE", "UTF-16BE", "Big5", "windows-1252")) {
        val cs = runCatching { java.nio.charset.Charset.forName(n) }.getOrNull() ?: continue
        val t = runCatching { String(bytes, cs) }.getOrNull() ?: continue
        val sc = deskTextScore(t)
        if (sc > bestScore) { bestScore = sc; best = t }
    }
    return best.removePrefix("\uFEFF")
}

private fun deskTextScore(t: String): Double {
    if (t.isEmpty()) return 0.0
    var good = 0; var bad = 0
    val n = minOf(t.length, 40000)
    for (i in 0 until n) {
        val code = t[i].code
        when {
            code == 0xFFFD -> bad += 3
            code < 0x20 && t[i] != '\n' && t[i] != '\r' && t[i] != '\t' -> bad += 2
            code in 0x4E00..0x9FFF -> good += 2
            code in 0x3000..0x303F -> good += 1
            code in 0x20..0x7E -> good += 1
            code in 0xFF00..0xFFEF -> good += 1
            code in 0x3400..0x4DBF -> bad += 1
            code in 0xE000..0xF8FF -> bad += 1
            code in 0xF900..0xFAFF -> bad += 1
            else -> 0
        }
    }
    return good.toDouble() / (good + bad + 1).toDouble()
}

private fun localRoot(): java.io.File = java.io.File(System.getProperty("user.home"), ".noveldesk").apply { mkdirs() }

actual fun fsWrite(rel: String, text: String): Boolean = try {
    val f = java.io.File(localRoot(), rel)
    f.parentFile?.mkdirs()
    f.writeText(text)
    true
} catch (e: Throwable) { false }

actual fun fsRead(rel: String): String? = try {
    val f = java.io.File(localRoot(), rel)
    if (f.exists()) f.readText() else null
} catch (e: Throwable) { null }

actual fun fsDelete(rel: String) {
    runCatching { java.io.File(localRoot(), rel).delete() }
}

actual fun fsExists(rel: String): Boolean = runCatching { java.io.File(localRoot(), rel).exists() }.getOrDefault(false)

actual fun fsSizeOf(rel: String): Long = runCatching {
    val f = java.io.File(localRoot(), rel)
    if (!f.exists()) 0L else if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}.getOrDefault(0L)

actual fun fsLastModified(rel: String): Long = runCatching {
    val f = java.io.File(localRoot(), rel)
    if (f.exists()) f.lastModified() else 0L
}.getOrDefault(0L)

fun main() = application {
    val state = rememberWindowState(size = DpSize(1280.dp, 840.dp))
    Window(onCloseRequest = ::exitApplication, title = "烬读天下", state = state) {
        AppRoot()
    }
}

