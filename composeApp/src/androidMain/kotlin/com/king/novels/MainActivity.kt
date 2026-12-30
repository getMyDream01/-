package com.king.novels

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

object AndroidApp {
    lateinit var context: Context
    var activity: Activity? = null
}

/** 相册选图 → 复制到 filesDir/backgrounds/<kind>.jpg */
object ThemeImagePicker {
    private var launcher: androidx.activity.result.ActivityResultLauncher<String>? = null
    private var pending: ((String?) -> Unit)? = null
    private var pendingKind: String = "day"

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(null); return@registerForActivityResult }
            val path = runCatching {
                val dir = java.io.File(AndroidApp.context.filesDir, "backgrounds").apply { mkdirs() }
                // 文件名带时间戳：以前固定叫 day.jpg / night.jpg，给 A 主题换张图就把 B 主题那张
                // 同名的覆盖掉了 —— 看着像「背景图串到了别的主题 / 变成所有主题的公共背景」。
                // 每挑一次落一个新文件，各主题各存各的路径，互不影响。
                val f = java.io.File(dir, "${pendingKind}_${System.currentTimeMillis()}.jpg")
                AndroidApp.context.contentResolver.openInputStream(uri)!!.use { ins ->
                    f.outputStream().use { out -> ins.copyTo(out) }
                }
                f.absolutePath
            }.getOrNull()
            cb?.invoke(path)
        }
    }

    fun pick(kind: String, cb: (String?) -> Unit) {
        pendingKind = kind
        pending = cb
        val l = launcher
        if (l == null) cb(null) else l.launch("image/*")
    }
}

actual fun pickThemeImage(kind: String, onResult: (String?) -> Unit) = ThemeImagePicker.pick(kind, onResult)

/** 相册选图 → 直接读成字节（换书封用） */
object CoverImagePicker {
    private var launcher: androidx.activity.result.ActivityResultLauncher<String>? = null
    private var pending: ((ByteArray?) -> Unit)? = null

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(null); return@registerForActivityResult }
            val bytes = runCatching {
                AndroidApp.context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            }.getOrNull()
            cb?.invoke(bytes)
        }
    }

    fun pick(cb: (ByteArray?) -> Unit) {
        pending = cb
        val l = launcher
        if (l == null) cb(null) else l.launch("image/*")
    }
}

actual fun pickCoverImage(onResult: (ByteArray?) -> Unit) = CoverImagePicker.pick(onResult)

/** 选字体文件（ttf/otf）→ 存进应用目录，回绝对路径 */
object FontFilePicker {
    private var launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>? = null
    private var pending: ((String?) -> Unit)? = null

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
        ) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(null); return@registerForActivityResult }
            val bytes = runCatching {
                AndroidApp.context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) { cb?.invoke(null); return@registerForActivityResult }
            // 后缀认一下，好让系统按正确格式解析
            val name = runCatching { AndroidApp.context.contentResolver.getType(uri) }.getOrNull()
            val ext = when {
                name?.contains("otf") == true -> "otf"
                name?.contains("ttc") == true -> "ttc"
                else -> "ttf"
            }
            val rel = "fonts/custom.$ext"
            if (!fsWriteBytes(rel, bytes)) { cb?.invoke(null); return@registerForActivityResult }
            // 记下原文件名：界面上要显示「某某体.ttf」，不显示「导入的字体」
            val shown = runCatching {
                AndroidApp.context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                }
            }.getOrNull()
            Prefs.put("userFontName", shown.orEmpty())
            val abs = runCatching { bookFile(rel).absolutePath }.getOrNull()
            cb?.invoke(abs)
        }
    }

    fun pick(cb: (String?) -> Unit) {
        pending = cb
        val l = launcher
        if (l == null) cb(null) else l.launch(arrayOf("*/*"))
    }
}

actual fun pickFontFile(onResult: (String?) -> Unit) = FontFilePicker.pick(onResult)

actual fun loadFontFamily(path: String): androidx.compose.ui.text.font.FontFamily? = runCatching {
    // asset: 开头 = 打进包里的内置字体（assets/fonts/…），其余是用户自己导入的 ttf/otf
    if (path.startsWith("asset:")) {
        val name = path.removePrefix("asset:")
        val am = AndroidApp.context?.assets ?: return null
        androidx.compose.ui.text.font.FontFamily(
            androidx.compose.ui.text.font.Font(name, am)
        )
    } else {
        val f = java.io.File(path)
        if (!f.exists() || f.length() < 1024) return null
        androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(f))
    }
}.onFailure { AppLog.i("font", "字体加载失败 $path：${it.message}") }.getOrNull()

/** 选 txt/md → 按 UTF-8 / GB18030 解码读进内存 */
object BookTextPicker {
    private var launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>? = null
    private var pending: ((ImportedText?) -> Unit)? = null

    private var fileLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>? = null
    private var pendingFile: ((ImportedFile?) -> Unit)? = null

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
        ) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(null); return@registerForActivityResult }
            val res = runCatching {
                val name = queryName(uri) ?: "导入书籍.txt"
                val bytes = AndroidApp.context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                ImportedText(name, decodeText(bytes))
            }.getOrNull()
            cb?.invoke(res)
        }

        // 任意格式：原字节直接上传给电脑上的服务去解析
        fileLauncher = activity.registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
        ) { uri ->
            val cb = pendingFile
            pendingFile = null
            if (uri == null) { cb?.invoke(null); return@registerForActivityResult }
            val res = runCatching {
                val name = queryName(uri) ?: "导入书籍"
                val bytes = AndroidApp.context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                ImportedFile(name, bytes)
            }.getOrNull()
            cb?.invoke(res)
        }
    }

    private fun queryName(uri: android.net.Uri): String? = runCatching {
        AndroidApp.context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }
    }.getOrNull()

    private fun decodeText(bytes: ByteArray): String = decodeBookText(bytes)

    fun pick(cb: (ImportedText?) -> Unit) {
        pending = cb
        val l = launcher
        if (l == null) cb(null) else l.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
    }

    fun pickFile(cb: (ImportedFile?) -> Unit) {
        pendingFile = cb
        val l = fileLauncher
        if (l == null) cb(null) else l.launch(arrayOf("*/*"))
    }
}

actual fun pickBookFile(onResult: (ImportedFile?) -> Unit) = BookTextPicker.pickFile(onResult)

/** 授权文件夹：整目录（含子目录）把能读的书都读回来 */
object BookFolderPicker {
    private var launcher: androidx.activity.result.ActivityResultLauncher<android.net.Uri?>? = null
    private var pending: ((List<ImportedFile>) -> Unit)? = null

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
        ) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(emptyList()); return@registerForActivityResult }
            runCatching {
                AndroidApp.context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            // 记住这个目录，「刷新授权文件夹」下次不用再挑
            com.king.novels.Prefs.put("folderTree", uri.toString())
            val files = runCatching { walk(uri) }.getOrDefault(emptyList())
            cb?.invoke(files)
        }
    }

    /** 用上次授权过的目录直接重扫（不弹选择器）；授权没了就回空列表让上层提示重挑 */
    fun refresh(cb: (List<ImportedFile>) -> Unit) {
        val saved = com.king.novels.Prefs.get("folderTree", "")
        if (saved.isBlank()) { cb(emptyList()); return }
        val uri = runCatching { android.net.Uri.parse(saved) }.getOrNull()
        if (uri == null) { cb(emptyList()); return }
        val cr = AndroidApp.context.contentResolver
        val alive = cr.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        if (!alive) { cb(emptyList()); return }
        cb(runCatching { walk(uri) }.getOrDefault(emptyList()))
    }

    fun pick(cb: (List<ImportedFile>) -> Unit) {
        pending = cb
        val l = launcher
        if (l == null) cb(emptyList()) else l.launch(null)
    }

    private fun walk(tree: android.net.Uri): List<ImportedFile> {
        val out = ArrayList<ImportedFile>()
        val cr = AndroidApp.context.contentResolver
        var total = 0L
        val maxFiles = 200
        val maxOne = 60L * 1024 * 1024
        val maxAll = 200L * 1024 * 1024
        fun visit(docUri: android.net.Uri, depth: Int) {
            if (depth > 4 || out.size >= maxFiles || total >= maxAll) return
            val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                docUri, android.provider.DocumentsContract.getDocumentId(docUri)
            )
            val cursor = runCatching { cr.query(children, null, null, null, null) }.getOrNull() ?: return
            cursor.use { c ->
                while (c.moveToNext() && out.size < maxFiles && total < maxAll) {
                    val idIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_SIZE)
                    if (idIdx < 0 || nIdx < 0) continue
                    val id = c.getString(idIdx) ?: continue
                    val name = c.getString(nIdx) ?: continue
                    val mime = if (mIdx >= 0) c.getString(mIdx) else null
                    val child = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                        visit(child, depth + 1)
                    } else {
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext !in com.king.novels.BookParser.EXTS) continue
                        // 备份包、日志、数据库这些不是书：光看扩展名会漏（备份文件可能是 .txt / .json），
                        // 名字里带这些字样的一律不算
                        val lower = name.lowercase()
                        if (lower.contains(".json") || lower.contains(".bak") || lower.contains(".db") ||
                            lower.contains("备份") || lower.contains("backup") ||
                            lower.startsWith("jindushijie-")
                        ) continue
                        val size = if (sIdx >= 0) c.getLong(sIdx) else -1L
                        if (size > maxOne) continue
                        val bytes = runCatching { cr.openInputStream(child)!!.use { it.readBytes() } }.getOrNull()
                        if (bytes != null && bytes.isNotEmpty() && bytes.size <= maxOne) {
                            out.add(ImportedFile(name, bytes))
                            total += bytes.size.toLong()
                        }
                    }
                }
            }
        }
        val rootId = android.provider.DocumentsContract.getTreeDocumentId(tree)
        visit(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, rootId), 0)
        return out
    }
}

actual fun pickBookFolder(onResult: (List<ImportedFile>) -> Unit) = BookFolderPicker.pick(onResult)

actual fun refreshBookFolder(onResult: (List<ImportedFile>) -> Unit) = BookFolderPicker.refresh(onResult)

/**
 * 扫描专用：只扫目录、只拿元信息，不读字节。
 * 选中哪本再 read() 去读，避免一进扫描页就把几十本书全塞进内存。
 */
object BookFolderScan {
    private var launcher: androidx.activity.result.ActivityResultLauncher<android.net.Uri?>? = null
    private var pending: ((List<ScanItem>, String) -> Unit)? = null

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
        ) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(emptyList(), ""); return@registerForActivityResult }
            runCatching {
                AndroidApp.context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            com.king.novels.Prefs.put("folderTree", uri.toString())
            val res = runCatching { walk(uri) }.getOrNull()
            AppLog.i("scan", "授权目录 ${res?.second ?: "?"} 扫到 ${res?.first?.size ?: 0} 本")
            cb?.invoke(res?.first ?: emptyList(), res?.second ?: "")
        }
    }

    /** pick=true 弹选择器重新授权；false 用上次那个目录直接重扫 */
    fun scan(pick: Boolean, cb: (List<ScanItem>, String) -> Unit) {
        if (pick) {
            pending = cb
            val l = launcher
            if (l == null) cb(emptyList(), "") else l.launch(null)
            return
        }
        val saved = com.king.novels.Prefs.get("folderTree", "")
        if (saved.isBlank()) { cb(emptyList(), ""); return }
        val uri = runCatching { android.net.Uri.parse(saved) }.getOrNull() ?: run { cb(emptyList(), ""); return }
        val cr = AndroidApp.context.contentResolver
        val alive = cr.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        if (!alive) { cb(emptyList(), ""); return }
        val res = runCatching { walk(uri) }.getOrNull()
        cb(res?.first ?: emptyList(), res?.second ?: "")
    }

    fun read(item: ScanItem): ByteArray? = runCatching {
        val uri = android.net.Uri.parse(item.uri)
        AndroidApp.context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
    }.getOrNull()

    private fun walk(tree: android.net.Uri): Pair<List<ScanItem>, String> {
        val out = ArrayList<ScanItem>()
        val cr = AndroidApp.context.contentResolver
        val maxFiles = 300
        fun visit(docUri: android.net.Uri, rel: String, depth: Int) {
            if (depth > 5 || out.size >= maxFiles) return
            val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                docUri, android.provider.DocumentsContract.getDocumentId(docUri)
            )
            val cursor = runCatching { cr.query(children, null, null, null, null) }.getOrNull() ?: return
            cursor.use { c ->
                while (c.moveToNext() && out.size < maxFiles) {
                    val idIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_SIZE)
                    if (idIdx < 0 || nIdx < 0) continue
                    val id = c.getString(idIdx) ?: continue
                    val name = c.getString(nIdx) ?: continue
                    val mime = if (mIdx >= 0) c.getString(mIdx) else null
                    val child = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                        visit(child, if (rel.isBlank()) name else "$rel/$name", depth + 1)
                    } else {
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext !in com.king.novels.BookParser.EXTS) continue
                        // 备份包、日志、数据库这些不是书：光看扩展名会漏（备份文件可能是 .txt / .json），
                        // 名字里带这些字样的一律不算
                        val lower = name.lowercase()
                        if (lower.contains(".json") || lower.contains(".bak") || lower.contains(".db") ||
                            lower.contains("备份") || lower.contains("backup") ||
                            lower.startsWith("jindushijie-")
                        ) continue
                        val size = if (sIdx >= 0) c.getLong(sIdx) else 0L
                        if (size > 80L * 1024 * 1024) continue
                        out.add(ScanItem(child.toString(), name, size, rel))
                    }
                }
            }
        }
        val rootId = android.provider.DocumentsContract.getTreeDocumentId(tree)
        visit(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, rootId), "", 0)
        // 目录名：把 "primary:Download/Books" 这种内部 id 收拾成人看的路径
        val folder = rootId.substringAfter(':', rootId).trim('/').ifBlank { rootId }
        return out to folder
    }
}

actual fun scanBookFolder(pick: Boolean, onResult: (List<ScanItem>, String) -> Unit) =
    BookFolderScan.scan(pick, onResult)

actual fun readScanItem(item: ScanItem): ByteArray? = BookFolderScan.read(item)

/** 别的应用「打开方式 → 烬读天下」递进来的文件，onCreate/onNewIntent 里存这儿 */
object IncomingOpen {
    var uri: String? = null

    /** 收到「打开方式」递来的 uri：既记下来，也把版本号 +1 让界面那边醒过来 */
    fun push(u: String?) {
        if (u.isNullOrBlank()) return
        uri = u
        IncomingQueue.version++
    }

    fun take(): ImportedFile? {
        val u = uri ?: return null
        uri = null
        val c = AndroidApp.context.contentResolver
        val parsed = runCatching { android.net.Uri.parse(u) }.getOrNull() ?: return null
        val name = runCatching {
            c.query(parsed, null, null, null, null)?.use { cur ->
                val i = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && cur.moveToFirst()) cur.getString(i) else null
            }
        }.getOrNull() ?: "导入书籍.txt"
        val bytes = runCatching { c.openInputStream(parsed)!!.use { it.readBytes() } }.getOrNull() ?: return null
        AppLog.i("open", "外部打开 $name ${bytes.size / 1024}KB")
        return ImportedFile(name, bytes)
    }
}

actual fun takeIncomingOpen(): ImportedFile? = IncomingOpen.take()

/** PDF：把文件落到缓存里开 PdfRenderer，按需渲染某一页 */
actual object PdfPainter {
    private var rel0 = ""
    private var pfd: android.os.ParcelFileDescriptor? = null
    private var renderer: android.graphics.pdf.PdfRenderer? = null
    private var count = 0

    private fun ensure(rel: String): Boolean {
        if (rel == rel0 && renderer != null) return true
        release()
        val bytes = runCatching { fsReadBytes(rel) }.getOrNull() ?: return false
        if (bytes.isEmpty()) return false
        val f = java.io.File(AndroidApp.context.cacheDir, "pdfview.bin")
        runCatching { f.writeBytes(bytes) }.getOrNull() ?: return false
        val p = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        val r = android.graphics.pdf.PdfRenderer(p)
        rel0 = rel; pfd = p; renderer = r; count = r.pageCount
        return true
    }

    actual fun pageCount(rel: String): Int =
        runCatching { if (ensure(rel)) count else 0 }.getOrDefault(0)

    actual fun renderPage(rel: String, index: Int, widthPx: Int): androidx.compose.ui.graphics.ImageBitmap? =
        runCatching {
            if (!ensure(rel)) return null
            val r = renderer ?: return null
            if (index < 0 || index >= r.pageCount) return null
            synchronized(r) {
                r.openPage(index).use { page ->
                    val w = widthPx.coerceIn(320, 2600)
                    val h = (w.toFloat() * page.height / page.width).toInt().coerceIn(1, 4000)
                    val bm = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                    bm.eraseColor(android.graphics.Color.WHITE)
                    page.render(bm, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bm.asImageBitmap()
                }
            }
        }.getOrNull()

    actual fun forget() {
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        renderer = null; pfd = null; rel0 = ""; count = 0
    }

    private fun release() = forget()
}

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
    val f = bookFile(rel)
    f.parentFile?.mkdirs()
    f.writeBytes(bytes)
    true
} catch (t: Throwable) { false }

actual fun fsReadBytes(rel: String): ByteArray? = try {
    val f = bookFile(rel)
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
    if (strict != null && textScore(strict) > 0.55) return strict.removePrefix("\uFEFF")
    var best = ""
    var bestScore = -1.0
    for (n in listOf("GB18030", "UTF-16LE", "UTF-16BE", "Big5", "windows-1252")) {
        val cs = runCatching { java.nio.charset.Charset.forName(n) }.getOrNull() ?: continue
        val t = runCatching { String(bytes, cs) }.getOrNull() ?: continue
        val sc = textScore(t)
        if (sc > bestScore) { bestScore = sc; best = t }
    }
    return best.removePrefix("\uFEFF")
}

/** 一段文本"像不像正常中文"：常用汉字、ASCII、全角标点加分，控制符、生僻区、替换符扣分 */
private fun textScore(t: String): Double {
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

actual fun pickTextFile(onResult: (ImportedText?) -> Unit) = BookTextPicker.pick(onResult)

/** 另存为：备份导出走系统「新建文档」，用户可以自己挑存到哪 */
object TextWriter {
    private var launcher: androidx.activity.result.ActivityResultLauncher<String>? = null
    private var pending: ((Boolean) -> Unit)? = null
    private var body = ""

    fun register(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
        ) { uri ->
            val cb = pending
            pending = null
            if (uri == null) { cb?.invoke(false); return@registerForActivityResult }
            val ok = runCatching {
                AndroidApp.context.contentResolver.openOutputStream(uri)!!.use {
                    it.write(body.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            if (ok) AppLog.i("backup", "备份已写入选中的文件")
            cb?.invoke(ok)
        }
    }

    fun save(name: String, text: String, cb: (Boolean) -> Unit) {
        body = text
        pending = cb
        launcher?.launch(name) ?: cb(false)
    }
}

actual fun saveTextFile(suggestedName: String, text: String, onResult: (Boolean) -> Unit) =
    TextWriter.save(suggestedName, text, onResult)

private fun bookFile(rel: String): java.io.File = java.io.File(AndroidApp.context.filesDir, rel)

actual fun fsWrite(rel: String, text: String): Boolean = try {
    val f = bookFile(rel)
    f.parentFile?.mkdirs()
    f.writeText(text)
    true
} catch (e: Throwable) { false }

actual fun fsRead(rel: String): String? = try {
    val f = bookFile(rel)
    if (f.exists()) f.readText() else null
} catch (e: Throwable) { null }

actual fun fsDelete(rel: String) { runCatching { bookFile(rel).delete() } }

actual fun fsExists(rel: String): Boolean = runCatching { bookFile(rel).exists() }.getOrDefault(false)

/** 目录递归累加（文件也算）：储存管理页要的是「这一块到底占了多少」 */
actual fun fsSizeOf(rel: String): Long = runCatching {
    val f = if (rel.isBlank()) AndroidApp.context.filesDir else bookFile(rel)
    if (!f.exists()) 0L
    else if (f.isFile) f.length()
    else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}.getOrDefault(0L)

actual fun fsLastModified(rel: String): Long = runCatching {
    val f = if (rel.isBlank()) AndroidApp.context.filesDir else bookFile(rel)
    if (f.exists()) f.lastModified() else 0L
}.getOrDefault(0L)

actual fun loadImageAt(path: String): androidx.compose.ui.graphics.ImageBitmap? = try {
    // 内置主题的纸图打包在 assets 里，路径写成 asset:themes/xxx.jpg；
    // 第一次用时解到 cache，之后直接读文件
    val f = if (path.startsWith("asset:")) {
        val name = path.removePrefix("asset:")
        val out = java.io.File(AndroidApp.context.cacheDir, "bt_" + name.replace('/', '_'))
        if (!out.exists() || out.length() == 0L) {
            AndroidApp.context.assets.open(name).use { ins ->
                out.outputStream().use { o -> ins.copyTo(o) }
            }
        }
        out
    } else java.io.File(path)
    android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
} catch (e: Throwable) { null }

actual fun decodeImageBytes(bytes: ByteArray, maxSide: Int): androidx.compose.ui.graphics.ImageBitmap? = try {
    if (bytes.isEmpty()) null
    else if (maxSide <= 0) android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    else {
        // 先只读尺寸，算一个 2 的幂采样率，再按采样率真解——书架封面不用原图那么大
        val head = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, head)
        var sample = 1
        val longSide = kotlin.math.max(head.outWidth, head.outHeight)
        while (longSide / (sample * 2) >= maxSide) sample *= 2
        val opt = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opt)?.asImageBitmap()
    }
} catch (e: Throwable) { null }

actual fun saveBitmapPng(bmp: androidx.compose.ui.graphics.ImageBitmap, rel: String): Boolean = try {
    val f = bookFile(rel)
    f.parentFile?.mkdirs()
    val bm = bmp.asAndroidBitmap()
    f.outputStream().use { out ->
        bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    }
    true
} catch (e: Throwable) { false }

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

/**
 * 听书用的系统朗读。安卓 TextToSpeech 初始化是异步的：第一下点「听书」可能引擎还没就绪，
 * 所以 speak 里等 400ms 再来一次，不把这次点击吞掉。
 */
actual object Speech {
    private var tts: android.speech.tts.TextToSpeech? = null
    private var ready = false
    private var onDoneCb: (() -> Unit)? = null
    // 每次开口都给一个编号，只认自己这一段的 onDone：中途手动翻页被 QUEUE_FLUSH 掐掉的
    // 旧段不能再回调，否则会多翻一页
    private var curId: String = ""
    private var seq: Long = 0
    private var pitch: Float = 1.0f
    private var voiceId: String = ""

    private fun ensure() {
        if (tts != null) return
        val ctx = AndroidApp.activity?.applicationContext ?: return
        val eng = android.speech.tts.TextToSpeech(ctx) { status ->
            ready = status == android.speech.tts.TextToSpeech.SUCCESS
            if (ready) {
                tts?.language = java.util.Locale.SIMPLIFIED_CHINESE
                AppLog.i("tts", "引擎就绪")
            } else {
                AppLog.i("tts", "引擎初始化失败 status=$status")
            }
        }
        eng.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                AppLog.i("tts", "念完一段 $utteranceId")
                if (utteranceId != curId) return
                val cb = onDoneCb
                onDoneCb = null
                cb?.invoke()
            }
            override fun onError(utteranceId: String?) {
                AppLog.i("tts", "朗读出错 $utteranceId")
            }
        })
        tts = eng
    }

    private fun speakNow(text: String) {
        val t = tts ?: return
        if (!ready) return
        runCatching {
            t.setSpeechRate(Prefs.get("ttsRate", "1.0").toFloatOrNull()?.coerceIn(0.5f, 2.5f) ?: 1.0f)
            t.setPitch(pitch)
        }
        seq += 1
        curId = "read-$seq"
        val mode = android.speech.tts.TextToSpeech.QUEUE_FLUSH
        // 系统 TTS 单次最多四千来字，超了就截断，别整段报错
        t.speak(text.take(3500), mode, null, curId)
    }

    actual fun available(): Boolean = AndroidApp.activity != null

    actual fun speak(text: String, onDone: () -> Unit) {
        ensure()
        onDoneCb = onDone
        if (tts == null) return
        if (ready) speakNow(text) else android.os.Handler(android.os.Looper.getMainLooper())
            .postDelayed({ if (onDoneCb != null) speakNow(text) }, 400)
    }

    actual fun setRate(rate: Float) {
        runCatching { tts?.setSpeechRate(rate.coerceIn(0.5f, 2.5f)) }
    }

    actual fun setPitch(pitch: Float) {
        this.pitch = pitch.coerceIn(0.5f, 2.0f)
        runCatching { tts?.setPitch(pitch) }
    }

    /** 系统里的中文音色：名字和给人看的标签。引擎没就绪时先返回空，界面给「引擎默认」 */
    actual fun voices(): List<Pair<String, String>> {
        ensure()
        val eng = tts ?: return emptyList()
        return runCatching {
            (eng.voices ?: emptySet())
                .filter { it.locale?.language?.startsWith("zh") == true }
                .sortedBy { it.name }
                .map { v ->
                    val label = (v.locale?.displayName ?: "中文") + " · " +
                        (if (v.isNetworkConnectionRequired) "在线" else "本地")
                    v.name to label
                }
                .distinctBy { it.second }
        }.getOrDefault(emptyList())
    }

    actual fun setVoice(id: String) {
        voiceId = id
        ensure()
        val eng = tts ?: return
        runCatching {
            if (id.isBlank()) eng.language = java.util.Locale.SIMPLIFIED_CHINESE
            else eng.voice = eng.voices?.firstOrNull { it.name == id } ?: eng.voice
        }
    }

    actual fun stop() {
        onDoneCb = null
        curId = ""
        runCatching { tts?.stop() }
    }

    actual fun speaking(): Boolean = runCatching { tts?.isSpeaking == true }.getOrDefault(false)
}


actual fun setScreenOrientation(mode: String) {
    AndroidApp.activity?.requestedOrientation = when (mode) {
        "竖屏" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        "横屏" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}

actual fun systemDark(): Boolean {
    val act = AndroidApp.activity ?: return false
    val m = act.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
    return m == android.content.res.Configuration.UI_MODE_NIGHT_YES
}

actual fun systemAccentColor(): Int {
    val act = AndroidApp.activity ?: return 0
    if (android.os.Build.VERSION.SDK_INT < 31) return 0
    return try {
        act.getColor(android.R.color.system_accent1_500)
    } catch (_: Throwable) {
        0
    }
}

actual fun buzz(ms: Int) {
    val act = AndroidApp.activity ?: return
    try {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val vm = act.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE)
                as? android.os.VibratorManager
            vm?.defaultVibrator?.vibrate(
                android.os.VibrationEffect.createOneShot(ms.toLong(), 60)
            )
        } else {
            @Suppress("DEPRECATION")
            val v = act.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            @Suppress("DEPRECATION")
            v?.vibrate(ms.toLong())
        }
    } catch (_: Throwable) {
    }
}

actual fun shareText(text: String) {
    val ctx = AndroidApp.context
    val i = android.content.Intent(android.content.Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_TEXT, text)
    val act = AndroidApp.activity
    val chooser = android.content.Intent.createChooser(i, "分享")
    if (act != null) act.startActivity(chooser)
    else chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK).let { ctx.startActivity(it) }
}

actual fun openSearch(text: String) {
    val q = text.trim().take(64)
    if (q.isEmpty()) return
    runCatching {
        val i = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("https://www.baidu.com/s?wd=" + android.net.Uri.encode(q))
        )
        val act = AndroidApp.activity
        if (act != null) act.startActivity(i)
        else i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK).let { AndroidApp.context.startActivity(it) }
    }
}

actual fun lookupWord(word: String) {
    val q = word.trim().take(24)
    if (q.isEmpty()) return
    val ctx = AndroidApp.context
    // 先问系统有没有能处理「选中文字」的词典/翻译——就是长按菜单里那套 ACTION_PROCESS_TEXT，
    // 装了词典 App 就由它在弹层里给出释义；没有处理方就退到网页词典
    val hasProc = runCatching {
        val probe = android.content.Intent(android.content.Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT, q)
            .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        ctx.packageManager.queryIntentActivities(probe, 0).isNotEmpty()
    }.getOrDefault(false)
    if (hasProc) {
        runCatching {
            val i = android.content.Intent(android.content.Intent.ACTION_PROCESS_TEXT)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT, q)
                .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            val act = AndroidApp.activity
            if (act != null) act.startActivity(android.content.Intent.createChooser(i, "查词"))
            else ctx.startActivity(
                android.content.Intent.createChooser(i, "查词")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            AppLog.i("word", "查词→系统处理程序：$q")
            return
        }
    }
    runCatching {
        val url = "https://www.baidu.com/s?wd=" + android.net.Uri.encode("$q 词语解释")
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        val act = AndroidApp.activity
        if (act != null) act.startActivity(i)
        else i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK).let { ctx.startActivity(it) }
        AppLog.i("word", "查词→网页词典：$q")
    }
}

actual fun setBrightness(pct: Int) {
    val act = AndroidApp.activity ?: return
    try {
        val lp = act.window.attributes
        lp.screenBrightness = if (pct < 0) android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            else (pct.coerceIn(1, 100) / 100f)
        act.window.attributes = lp
    } catch (_: Throwable) {
    }
}

actual fun keepScreenOn(on: Boolean) {
    AndroidApp.activity?.window?.let { w ->
        if (on) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

actual fun setSystemBars(hideStatus: Boolean, hideNav: Boolean) {
    val act = AndroidApp.activity ?: return
    val decor = act.window.decorView
    var flags = android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    if (hideStatus) {
        flags = flags or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    if (hideNav) {
        flags = flags or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    decor.systemUiVisibility = flags
}

actual fun setDisplayCompat(fill: Boolean, expand: Boolean, optOutEdgeToEdge: Boolean) {
    val act = AndroidApp.activity ?: return
    if (android.os.Build.VERSION.SDK_INT >= 28) {
        act.window.attributes.layoutInDisplayCutoutMode = when {
            expand -> android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fill -> android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            else -> android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        }
    }
    if (android.os.Build.VERSION.SDK_INT >= 35) {
        try {
            val m = android.view.Window::class.java
                .getMethod("setDecorFitsSystemWindows", Boolean::class.javaPrimitiveType)
            m.invoke(act.window, !optOutEdgeToEdge)
        } catch (_: Throwable) {
        }
    }
}

actual fun setEdgeToEdge(on: Boolean, lightIcons: Boolean, bgArgb: Int): Boolean {
    val act = AndroidApp.activity as? ComponentActivity ?: return false
    val w = act.window
    // 窗口底色先无条件换成当前纸色：哪怕系统栏那一条没被内容盖住，露出来的也是同一张纸
    if (on && bgArgb != 0) {
        try {
            w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bgArgb))
        } catch (_: Throwable) {
        }
    }
    return try {
        if (on) {
            val clear = android.graphics.Color.TRANSPARENT
            val style = if (lightIcons) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
            act.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            // 再直调一次，别让别的 code path 把 decorFits 设回去
            if (android.os.Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false)
            w.statusBarColor = clear
            w.navigationBarColor = clear
            AppLog.i("edge", "on bg=${Integer.toHexString(bgArgb)}")
        } else {
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, true)
        }
        true
    } catch (t: Throwable) {
        // 兜底：铺不满也要同色，别让状态栏是一条异色带
        try {
            if (on && bgArgb != 0) w.statusBarColor = bgArgb
        } catch (_: Throwable) {
        }
        AppLog.i("edge", "失败 ${t.message}")
        false
    }
}

actual fun exitApp() {
    AndroidApp.activity?.finish()
}

/** 一次进程只落一份启动痕迹：来回进书架/阅读/切页都会重跑 LaunchedEffect，不能每次都新写一个文件 */
private var bootOkDumped = false

private fun publicBase(): android.net.Uri = if (android.os.Build.VERSION.SDK_INT >= 29)
    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
else android.provider.MediaStore.Files.getContentUri("external")

/**
 * 把「下载/NovelDesk」里同前缀的旧文件全删掉。
 * 关键：MediaStore 撞名不会覆盖，而是自动改名成 jindushijie-boot-ok(12).txt，
 * 所以只按全名相等去删永远删不掉，越写越多。这里一律按前缀匹。
 */
private fun purgePublic(cr: android.content.ContentResolver, base: android.net.Uri, prefix: String) {
    runCatching {
        val proj = arrayOf(
            android.provider.MediaStore.MediaColumns._ID,
            android.provider.MediaStore.MediaColumns.DISPLAY_NAME
        )
        // 不加目录过滤：没有读存储权限时 query 只会返回本 App 自己写进去的行，
        // 这样不管旧文件落在 Download/NovelDesk 还是 Documents 里，都能按前缀清干净。
        val ids = ArrayList<Long>()
        cr.query(base, proj, null, null, null)?.use { c ->
            val idIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns._ID)
            val nIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
            if (idIdx >= 0 && nIdx >= 0) {
                while (c.moveToNext()) {
                    val n = c.getString(nIdx) ?: continue
                    if (n.startsWith(prefix)) ids.add(c.getLong(idIdx))
                }
            }
        }
        for (id in ids) {
            runCatching {
                cr.delete(android.content.ContentUris.withAppendedId(base, id), null, null)
            }
        }
    }
}

private fun displayNameOf(cr: android.content.ContentResolver, uri: android.net.Uri): String? =
    runCatching {
        cr.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

/** 落到「下载/NovelDesk」：不用 App 也能用文件管理器读到。同前缀旧文件先全删，全局只留最新一份 */
actual fun savePublicText(name: String, text: String): Boolean = runCatching {
    val cr = AndroidApp.context.contentResolver
    val base = publicBase()
    val prefix = name.substringBeforeLast('.')
    val isBoot = prefix.endsWith("boot-ok")
    if (isBoot && bootOkDumped) return@runCatching true   // 这一次启动已经写过了，别再新建
    purgePublic(cr, base, prefix)
    val cv = android.content.ContentValues().apply {
        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Download/NovelDesk")
        }
    }
    var uri = cr.insert(base, cv) ?: return@runCatching false
    var got = displayNameOf(cr, uri)
    if (got != null && got != name) {
        // 还被撞名成 xxx(1).txt：先改名回固定名，改不动就删掉重插一次
        val ren = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
        }
        runCatching { cr.update(uri, ren, null, null) }
        got = displayNameOf(cr, uri)
        if (got != null && got != name) {
            runCatching { cr.delete(uri, null, null) }
            cr.insert(base, cv)?.let { uri = it }
        }
    }
    cr.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    if (isBoot) bootOkDumped = true
    true
}.getOrDefault(false)

/**
 * 闪退看不见 logcat，就把栈落盘（Log.kt 里的 Crash）连同启动痕迹、运行时日志一起存下来，
 * 下次启动会先挂在「上次没启动成功」页面上，原因直接摆在眼前。
 */
private fun installCrashCatcher() {
    val prev = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { t, e ->
        val where = "thread=${t.name} sdk=${android.os.Build.VERSION.SDK_INT}"
        Crash.write(e, where)
        // 再往「下载/NovelDesk」里丢一份：App 起不来也能用文件管理器直接读到原因
        saveCrashPublic(where, e, Boot.text())
        prev?.uncaughtException(t, e)
    }
}

/** 崩溃记录写进公共「下载」目录（API 29+ 免权限），好让用户绕开 App 直接看 */
private fun saveCrashPublic(where: String, e: Throwable, bootTrace: String) {
    runCatching {
        val stamp = java.text.SimpleDateFormat("MMdd-HHmmss", java.util.Locale.US)
            .format(java.util.Date())
        val body = buildString {
            append("时间 ").append(stamp).append(' ').append(where).append("\n\n")
            append("── 崩溃栈 ──\n")
            append(e.stackTraceToString().take(8000))
            var c = e.cause
            var d = 0
            while (c != null && d < 3) { append("\ncause: ").append(c.stackTraceToString().take(2500)); c = c.cause; d++ }
            append("\n\n── 启动痕迹 ──\n").append(bootTrace.take(2000))
            append("\n\n── 运行时日志 ──\n").append(AppLog.dump().take(4000))
        }
        val name = "jindushijie-crash-$stamp.txt"
        val base = publicBase()
        // 崩溃记录同样只留最新一份，否则反复闪退又攒一堆 (N) 文件
        purgePublic(AndroidApp.context.contentResolver, base, "jindushijie-crash")
        val cv = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Download/NovelDesk")
            }
        }
        val cr = AndroidApp.context.contentResolver
        val uri = cr.insert(base, cv) ?: return@runCatching
        cr.openOutputStream(uri)?.use { out ->
            out.write(body.toByteArray(Charsets.UTF_8))
        }
    }
}

@androidx.compose.runtime.Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
}

actual fun platformHttpEngine(): HttpClientEngine = OkHttp.create()

actual val isDesktop: Boolean = false

actual fun batteryPercent(): Int {
    return try {
        val ctx = AndroidApp.context
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    } catch (e: Exception) { -1 }
}

actual fun statusBarHeightPx(): Int = systemDimen("status_bar_height", 24)

actual fun navBarHeightPx(): Int = systemDimen("navigation_bar_height", 48)

/** 系统资源里的 native 尺寸；取不到按 dp 兜底换算成 px */
private fun systemDimen(name: String, fallbackDp: Int): Int {
    return try {
        val ctx = AndroidApp.context
        val id = ctx.resources.getIdentifier(name, "dimen", "android")
        if (id > 0) ctx.resources.getDimensionPixelSize(id)
        else (fallbackDp * ctx.resources.displayMetrics.density).toInt()
    } catch (e: Exception) {
        fallbackDp * 3
    }
}

actual object Prefs {
    private fun sp(): android.content.SharedPreferences =
        AndroidApp.context.getSharedPreferences("noveldesk", Context.MODE_PRIVATE)

    actual fun get(key: String, def: String): String = sp().getString(key, def) ?: def
    actual fun put(key: String, value: String) { sp().edit().putString(key, value).apply() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidApp.context = applicationContext
        AndroidApp.activity = this
        Boot.begin("onCreate")
        installCrashCatcher()
        // 「打开方式 → 烬读天下」送进来的文件，先记下来，Compose 那边起来再取
        runCatching {
            if (intent?.action == android.content.Intent.ACTION_VIEW) {
                IncomingOpen.push(intent.data?.toString())
                AppLog.i("open", "onCreate 外部打开 ${intent.data}")
            }
        }
        ThemeImagePicker.register(this)
        BookTextPicker.register(this)
        BookFolderPicker.register(this)
        CoverImagePicker.register(this)
        FontFilePicker.register(this)
        TextWriter.register(this)
        BookFolderScan.register(this)
        AudioPicker.register(this)
        // 全局铺满：窗口不替系统栏留位，标题栏/状态栏区域直接由页面自己画
        try {
            val clear = android.graphics.Color.TRANSPARENT
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(clear, clear),
                navigationBarStyle = SystemBarStyle.auto(clear, clear)
            )
            AppLog.i("edge", "onCreate enableEdgeToEdge ok")
        } catch (t: Throwable) {
            AppLog.i("edge", "onCreate 失败 ${t.message}")
        }
        setContent { CrashAware { AppRoot() } }
        // 启动时按上次地址自动连一次
        val saved = Prefs.get("serverUrl", Api.baseUrl)
        Api.baseUrl = saved
        // 「更多」里那组屏幕设置在启动时生效
        setScreenOrientation(Prefs.get("screenOrientation", "跟随系统"))
        keepScreenOn(Prefs.get("screenTimeout", "true").toBoolean())
        setSystemBars(
            Prefs.get("hideStatusBar", "false").toBoolean(),
            Prefs.get("hideNavBar", "false").toBoolean()
        )
        setDisplayCompat(
            Prefs.get("fillCutout", "false").toBoolean(),
            Prefs.get("expandCutout", "false").toBoolean(),
            Prefs.get("optOutEdge", "false").toBoolean()
        )
        // 关于页要显示真实版本号：装一次写一次，别在 UI 里写死
        val verName = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        }.getOrDefault("")
        Prefs.put("appVersion", verName)
        AppLog.i(
            "app",
            "启动 $verName sdk=${android.os.Build.VERSION.SDK_INT} " +
                "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} 服务=$saved"
        )
    }

    // App 已经开着的时候又从这个应用点「打开方式」：直接记下新 uri
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        runCatching {
            if (intent.action == android.content.Intent.ACTION_VIEW) {
                IncomingOpen.push(intent.data?.toString())
                AppLog.i("open", "onNewIntent 外部打开 ${intent.data}")
            }
        }
    }

    // 音量键翻页：只有阅读页注册了回调、并且「音量键翻页」开着的时候才吃掉按键，
    // 别的地方音量键照旧调音量
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        val h = HardKeys.onTurn
        if (h != null && !HardKeys.letSystemHandle && Prefs.get("volumeTurn", "true").toBoolean()) {
            when (keyCode) {
                android.view.KeyEvent.KEYCODE_VOLUME_UP -> {
                    AppLog.i("key", "音量上 → 上一页"); h(-1); return true
                }
                android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    AppLog.i("key", "音量下 → 下一页"); h(1); return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}


