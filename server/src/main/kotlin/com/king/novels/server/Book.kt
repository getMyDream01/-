package com.king.novels.server

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.zip.Inflater
import java.util.zip.ZipFile

class BookChapter(val no: Int, val title: String, val entry: String, val body: String) {
    val chars: Int get() = body.count { !it.isWhitespace() }
}

class BookDoc(
    val title: String,
    val kind: String,
    val chapters: List<BookChapter>,
    val cover: ByteArray? = null,
    val coverType: String = "image/jpeg"
)

/**
 * 统一的书本读取：txt/md/epub/mobi/azw3/fb2/html/docx/rtf/pdf 都先变成「章节 + 纯文本」，
 * 客户端只认这一套，不必管原文件是什么格式。
 */
object Book {

    val EXTS = setOf(
        "txt", "text", "md", "markdown", "epub",
        "mobi", "azw", "azw3", "prc", "pdb",
        "fb2", "html", "htm", "xhtml",
        "docx", "rtf", "pdf"
    )

    fun isBook(f: File): Boolean = f.isFile && f.extension.lowercase() in EXTS

    fun kindOf(f: File): String = f.extension.lowercase()

    private data class Cached(val stamp: Long, val size: Long, val doc: BookDoc)
    private val cache = HashMap<String, Cached>()

    fun load(f: File): BookDoc? {
        val key = f.absolutePath
        val c = cache[key]
        if (c != null && c.stamp == f.lastModified() && c.size == f.length()) return c.doc
        val doc = runCatching { parse(f) }
            .onFailure { println("book 解析失败 ${f.name}: ${it.message}") }
            .getOrNull()
        if (doc != null) cache[key] = Cached(f.lastModified(), f.length(), doc)
        return doc
    }

    /** 和书同名的图片，或同目录的 封面.jpg / cover.png */
    fun imageNear(f: File): File? {
        val exts = listOf("jpg", "jpeg", "png", "webp")
        for (e in exts) {
            val a = File(f.parentFile, "${f.nameWithoutExtension}.$e")
            if (a.isFile && a.length() > 0) return a
        }
        for (n in listOf("封面", "cover", "folder")) for (e in exts) {
            val a = File(f.parentFile, "$n.$e")
            if (a.isFile && a.length() > 0) return a
        }
        return null
    }

    private fun parse(f: File): BookDoc? {
        val ext = f.extension.lowercase()
        val doc = when (ext) {
            "epub" -> {
                val d = Epub.load(f) ?: return null
                BookDoc(
                    d.title.ifBlank { f.nameWithoutExtension },
                    "epub",
                    d.chapters.mapIndexed { i, c -> BookChapter(i, c.title, c.entry, c.body) },
                    d.cover, d.coverType
                )
            }
            "mobi", "azw", "azw3", "prc", "pdb" -> loadMobi(f)
            "docx" -> loadDocx(f)
            "pdf" -> loadPdf(f)
            "rtf" -> loadRtf(f)
            "html", "htm", "xhtml" -> loadMarkup(f)
            "fb2" -> loadFb2(f)
            else -> loadPlain(f)
        } ?: return null
        if (doc.chapters.isEmpty()) return null
        return doc
    }

    // ---------- 纯文本 / markdown ----------

    private fun loadPlain(f: File): BookDoc? {
        val text = decodeText(f.readBytes())
        if (text.isBlank()) return null
        val img = imageNear(f)
        return BookDoc(
            title = pickTitle(text, f.nameWithoutExtension),
            kind = f.extension.lowercase(),
            chapters = splitChapters(text),
            cover = img?.let { runCatching { it.readBytes() }.getOrNull() },
            coverType = img?.let { typeOf(it) } ?: "image/jpeg"
        )
    }

    private fun pickTitle(text: String, fallback: String): String {
        val first = text.split('\n').map { it.trim() }.firstOrNull { it.isNotEmpty() }
        return if (first != null && first.length in 2..30 && titleRe.find(first) == null) first else fallback
    }

    // ---------- HTML / FB2 ----------

    private fun loadMarkup(f: File): BookDoc? {
        val text = Epub.htmlToText(decodeText(f.readBytes()))
        if (text.isBlank()) return null
        val img = imageNear(f)
        return BookDoc(
            f.nameWithoutExtension, f.extension.lowercase(), splitChapters(text),
            img?.let { runCatching { it.readBytes() }.getOrNull() },
            img?.let { typeOf(it) } ?: "image/jpeg"
        )
    }

    private fun loadFb2(f: File): BookDoc? {
        val raw = decodeText(f.readBytes())
        val title = Regex("""<book-title>([^<]+)</book-title>""").find(raw)?.groupValues?.get(1)?.trim()
        var t = raw
            .replace(Regex("""<(\w+:)?section[^>]*>"""), "\n")
            .replace(Regex("""</(\w+:)?p[^>]*>"""), "\n")
            .replace(Regex("""</(\w+:)?subtitle[^>]*>"""), "\n")
        t = stripTags(t)
        t = unescape(t)
        t = collapseBlank(t)
        if (t.isBlank()) return null
        return BookDoc(title ?: f.nameWithoutExtension, "fb2", splitChapters(t))
    }

    // ---------- DOCX ----------

    private fun loadDocx(f: File): BookDoc? {
        ZipFile(f).use { zip ->
            val body = readEntry(zip, "word/document.xml") ?: return null
            var t = decodeText(body)
            t = t.replace("<w:p/>", "\n")
                .replace(Regex("""</w:p>"""), "\n\n")
                .replace(Regex("""<w:br[^>]*/>"""), "\n")
                .replace(Regex("""<w:tab[^>]*/>"""), "\t")
            t = stripTags(t)
            t = unescape(t)
            t = collapseBlank(t)
            if (t.isBlank()) return null
            val title = readEntry(zip, "docProps/core.xml")?.let {
                Regex("""<dc:title>([^<]*)</dc:title>""").find(decodeText(it))?.groupValues?.get(1)?.trim()
            }?.takeIf { it.isNotBlank() }
            // docx 里的图片先不管，同名图片兜底
            val img = imageNear(f)
            return BookDoc(title ?: f.nameWithoutExtension, "docx", splitChapters(t),
                img?.let { runCatching { it.readBytes() }.getOrNull() },
                img?.let { typeOf(it) } ?: "image/jpeg")
        }
    }

    private fun readEntry(zip: ZipFile, path: String): ByteArray? =
        runCatching { zip.getEntry(path)?.let { zip.getInputStream(it).readBytes() } }.getOrNull()

    // ---------- RTF ----------

    private fun loadRtf(f: File): BookDoc? {
        var t = String(f.readBytes(), Charsets.ISO_8859_1)
        t = t.replace(Regex("\\\\'[0-9a-fA-F]{2}"), "?")
            .replace(Regex("\\\\par\\b"), "\n")
            .replace(Regex("\\\\line\\b"), "\n")
            .replace(Regex("\\\\tab\\b"), "\t")
            .replace(Regex("\\\\u-?[0-9]{1,6} ?"), " ")
            .replace(Regex("\\\\[a-zA-Z]+-?[0-9]* ?"), "")
            .replace(Regex("[{}]"), "")
        if (t.isBlank()) return null
        return BookDoc(f.nameWithoutExtension, "rtf", splitChapters(collapseBlank(t)))
    }

    // ---------- MOBI / AZW ----------

    private fun loadMobi(f: File): BookDoc? {
        val bytes = f.readBytes()
        if (bytes.size < 128) return null
        val numRecords = be16(bytes, 76)
        if (numRecords <= 2 || numRecords > 200000) return null
        if (78 + numRecords * 8 > bytes.size) return null
        val off = IntArray(numRecords + 1)
        for (i in 0 until numRecords) off[i] = be32(bytes, 78 + i * 8)
        off[numRecords] = bytes.size
        for (i in 0 until numRecords) if (off[i] <= 0 || off[i] > bytes.size) return null
        if (off[0] >= off[1]) return null
        val r0 = bytes.copyOfRange(off[0], off[1])
        if (r0.size < 16) return null
        val compression = be16(r0, 0)
        val textLen = be32(r0, 4)
        var recCount = be16(r0, 8)
        if (recCount <= 0 || recCount >= numRecords) recCount = numRecords - 1
        var codePage = 1252
        var titleFromExth: String? = null
        var coverOffset = -1
        var firstImage = -1
        if (r0.size >= 132 && String(r0, 16, 4, Charsets.US_ASCII) == "MOBI") {
            codePage = be32(r0, 28)
            // EXTH 里的书名（type 99）
            val exthOff = be32(r0, 16 + 96).let { if (it in 1 until r0.size) it else -1 }
            firstImage = be32(r0, 16 + 0x6C).let { if (it in 1 until numRecords) it else -1 }
            if (exthOff > 0 && exthOff + 12 < r0.size && String(r0, exthOff, 4, Charsets.US_ASCII) == "EXTH") {
                val count = be32(r0, exthOff + 8)
                var p = exthOff + 12
                var k = 0
                while (k < count && p + 8 <= r0.size) {
                    val type = be32(r0, p)
                    val len = be32(r0, p + 4)
                    if (len < 8 || p + len > r0.size) break
                    if (type == 99) titleFromExth = decode(String(r0, p + 8, len - 8, Charsets.UTF_8))
                    if (type == 201) coverOffset = be32(r0, p + 8)
                    p += len
                    k++
                }
            }
        }
        val cs = charsetFor(codePage)
        val sb = StringBuilder()
        for (i in 1..recCount) {
            if (off[i] >= off[i + 1]) continue
            val slice = bytes.copyOfRange(off[i], off[i + 1])
            when (compression) {
                1 -> sb.append(String(slice, cs))
                2 -> sb.append(String(palmDoc(slice), cs))
                else -> return null   // HUFF/CDIC 暂不支持
            }
            if (textLen > 0 && sb.length > textLen) break
        }
        var html = sb.toString()
        if (textLen > 0 && html.length > textLen) html = html.substring(0, textLen)
        val text = collapseBlank(Epub.htmlToText(html))
        if (text.isBlank()) return null
        var coverBytes: ByteArray? = null
        var coverKind = "image/jpeg"
        if (coverOffset >= 0 && firstImage > 0) {
            val rec = firstImage + coverOffset
            if (rec in 1 until numRecords && off[rec] < off[rec + 1]) {
                val img = bytes.copyOfRange(off[rec], off[rec + 1])
                val kind = imageType(img)
                if (kind != null) { coverBytes = img; coverKind = kind }
            }
        }
        val near = imageNear(f)
        if (coverBytes == null && near != null) {
            coverBytes = runCatching { near.readBytes() }.getOrNull()
            coverKind = typeOf(near)
        }
        return BookDoc(
            titleFromExth?.trim()?.takeIf { it.isNotBlank() } ?: f.nameWithoutExtension,
            f.extension.lowercase(),
            splitChapters(text),
            coverBytes, coverKind
        )
    }

    private fun charsetFor(codePage: Int): Charset = when (codePage) {
        65001 -> Charsets.UTF_8
        1252, 0 -> Charset.forName("windows-1252")
        936 -> Charset.forName("GBK")
        65000 -> Charsets.UTF_16BE
        1200 -> Charsets.UTF_16LE
        else -> runCatching { Charset.forName("windows-$codePage") }.getOrDefault(Charsets.UTF_8)
    }

    private fun palmDoc(src: ByteArray): ByteArray {
        var buf = ByteArray((src.size * 3).coerceAtLeast(4096))
        var size = 0
        fun ensure(n: Int) {
            if (size + n > buf.size) {
                val nb = ByteArray(maxOf(buf.size * 2, size + n))
                System.arraycopy(buf, 0, nb, 0, size)
                buf = nb
            }
        }
        fun put(b: Int) { ensure(1); buf[size++] = b.toByte() }
        var i = 0
        while (i < src.size) {
            val c = src[i].toInt() and 0xFF
            when {
                c == 0 -> { put(0); i++ }
                c <= 8 -> {
                    i++
                    for (k in 0 until c) { if (i < src.size) { put(src[i].toInt()); i++ } }
                }
                c <= 0x7F -> { put(c); i++ }
                c <= 0xBF -> {
                    if (i + 1 >= src.size) break
                    val v = (c shl 8) or (src[i + 1].toInt() and 0xFF)
                    val dist = (v shr 3) and 0x7FF
                    val len = (v and 0x07) + 3
                    if (dist <= 0 || dist > size) { i += 2; continue }
                    ensure(len)
                    for (k in 0 until len) {
                        val pos = size - dist
                        if (pos < 0) break
                        buf[size] = buf[pos]
                        size++
                    }
                    i += 2
                }
                else -> { put(' '.code); put(c xor 0x80); i++ }
            }
        }
        return buf.copyOfRange(0, size)
    }

    // ---------- PDF（只做能抓到文字层的） ----------

    private fun loadPdf(f: File): BookDoc? {
        val raw = f.readBytes()
        val sb = StringBuilder()
        var i = 0
        val streamTag = "stream".toByteArray()
        val endTag = "endstream".toByteArray()
        while (true) {
            val s = indexOf(raw, streamTag, i)
            if (s < 0) break
            var ds = s + 6
            if (ds < raw.size && raw[ds] == 13.toByte()) ds++
            if (ds < raw.size && raw[ds] == 10.toByte()) ds++
            val e = indexOf(raw, endTag, ds)
            if (e < 0) break
            var end = e
            while (end > ds && (raw[end - 1] == 10.toByte() || raw[end - 1] == 13.toByte())) end--
            val chunk = raw.copyOfRange(ds, end)
            val body = runCatching { inflate(chunk) }.getOrNull() ?: chunk
            val t = pdfStrings(body)
            if (t.isNotEmpty()) sb.append(t).append('\n')
            i = e + endTag.size
        }
        val text = collapseBlank(Epub.htmlToText(sb.toString()))
        if (text.length < 200) return null   // 扫件/图片版 PDF 抓不到字，就当没有
        return BookDoc(f.nameWithoutExtension, "pdf", splitChapters(text))
    }

    private fun inflate(data: ByteArray): ByteArray {
        val inf = Inflater()
        inf.setInput(data)
        val out = ByteArrayOutputStream(data.size * 4 + 64)
        val buf = ByteArray(8192)
        while (!inf.finished()) {
            val n = try { inf.inflate(buf) } catch (e: Throwable) { break }
            if (n == 0) {
                if (inf.needsInput() || inf.needsDictionary()) break
            } else out.write(buf, 0, n)
        }
        inf.end()
        if (out.size() == 0) throw IllegalStateException("empty")
        return out.toByteArray()
    }

    /** PDF 内容流里把 (..) 与 [..]TJ 的字符串抠出来 */
    private fun pdfStrings(data: ByteArray): String {
        val s = String(data, Charsets.ISO_8859_1)
        if (s.indexOf("BT") < 0 || (s.indexOf("Tj") < 0 && s.indexOf("TJ") < 0)) return ""
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '(') {
                i++
                var depth = 1
                while (i < s.length && depth > 0) {
                    val c = s[i]
                    if (c == '\\') {
                        i++
                        if (i >= s.length) break
                        when (val n = s[i]) {
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b', 'f' -> {}
                            '(', ')', '\\' -> sb.append(n)
                            else -> if (n in '0'..'7') {
                                var v = 0
                                var k = 0
                                while (k < 3 && i < s.length && s[i] in '0'..'7') {
                                    v = v * 8 + (s[i] - '0'); i++; k++
                                }
                                sb.append(v.toChar())
                                continue
                            }
                        }
                        i++
                        continue
                    }
                    if (c == '(') depth++
                    if (c == ')') { depth--; if (depth == 0) { i++; break } }
                    sb.append(c)
                    i++
                }
                sb.append(' ')
                continue
            }
            if (ch == 'T' && i + 1 < s.length && (s[i + 1] == 'd' || s[i + 1] == 'D' || s[i + 1] == '*')) sb.append('\n')
            if (ch == 'E' && i + 1 < s.length && s[i + 1] == 'T') sb.append('\n')
            i++
        }
        return sb.toString()
    }

    // ---------- 分章 ----------

    private val titleRe = Regex(
        "^[ \\t\\u3000]*((第[0-9一二三四五六七八九十百千零两〇]+[章节回卷篇集][^\\n]{0,40})" +
            "|((序章|楔子|引子|前言|后记|尾声|终章|番外)[^\\n]{0,30}))",
        RegexOption.MULTILINE
    )

    fun splitChapters(text0: String, chunk: Int = 3400): List<BookChapter> {
        val text = text0.replace("\r\n", "\n").replace('\r', '\n').trim()
        val marks = titleRe.findAll(text).toList()
        val out = ArrayList<BookChapter>()
        if (marks.size >= 3) {
            val head = text.substring(0, marks.first().range.first).trim()
            if (head.length > 60) out.add(BookChapter(0, "前言", "前言", head))
            marks.forEachIndexed { i, m ->
                val start = m.range.first
                val end = if (i + 1 < marks.size) marks[i + 1].range.first else text.length
                val body = text.substring(start, end).trim()
                if (body.isEmpty()) return@forEachIndexed
                out.add(BookChapter(out.size, m.value.trim().replace("\n", " "), "第${out.size + 1}节", body))
            }
        } else {
            var i = 0
            var n = 0
            while (i < text.length) {
                var end = (i + chunk).coerceAtMost(text.length)
                if (end < text.length) {
                    val nl = text.lastIndexOf('\n', end)
                    if (nl > i + chunk / 3) end = nl
                }
                val body = text.substring(i, end).trim()
                if (body.isNotEmpty()) out.add(BookChapter(n, "第${n + 1}节", "第${n + 1}节", body))
                n++
                i = maxOf(end, i + 1)
            }
        }
        return out
    }

    // ---------- 小工具 ----------

    fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        // 声明里的编码
        val head = String(bytes, 0, minOf(bytes.size, 200), Charsets.ISO_8859_1)
        val decl = Regex("""(?:encoding|charset)\s*=\s*["']?([A-Za-z0-9_\-]+)""").find(head)
        if (decl != null) {
            val cs = runCatching { Charset.forName(decl.groupValues[1]) }.getOrNull()
            if (cs != null) return String(bytes, cs)
        }
        // UTF-8 能读通就直接用
        val ok = runCatching {
            Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        }.getOrNull()
        if (ok != null && scoreText(ok) > 0.55) return ok
        // 不然在几种中文编码里挑读起来最正常的那个
        var best = ""
        var bestScore = -1.0
        for (name in listOf("GB18030", "UTF-16LE", "UTF-16BE", "Big5", "windows-1252")) {
            val cs = runCatching { Charset.forName(name) }.getOrNull() ?: continue
            val t = runCatching { String(bytes, cs) }.getOrNull() ?: continue
            val sc = scoreText(t)
            if (sc > bestScore) { bestScore = sc; best = t }
        }
        return best
    }

    /** 一段文本像不像正常中文：常用汉字/ASCII/全角标点加分，控制符、生僻区、替换符扣分 */
    fun scoreText(t: String): Double {
        if (t.isEmpty()) return 0.0
        var good = 0
        var bad = 0
        val n = minOf(t.length, 40000)
        for (i in 0 until n) {
            val c = t[i]
            val code = c.code
            when {
                code == 0xFFFD -> bad += 3
                code < 0x20 && c != '\n' && c != '\r' && c != '\t' -> bad += 2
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

    private fun imageType(b: ByteArray): String? {
        if (b.size < 12) return null
        if (b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()) return "image/jpeg"
        if (b[0] == 0x89.toByte() && b[1] == 0x50.toByte() && b[2] == 0x4E.toByte()) return "image/png"
        if (b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte()) return "image/gif"
        val head = String(b, 0, minOf(b.size, 16), Charsets.ISO_8859_1)
        if (head.startsWith("RIFF") && head.contains("WEBP")) return "image/webp"
        return null
    }

    private fun typeOf(f: File): String = when (f.extension.lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    private fun stripTags(s: String): String = s
        .replace(Regex("<[^>]*>"), "")
        .replace("<", "")
        .replace(">", "")

    private fun unescape(s: String): String {
        var t = s
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
        t = Regex("""&#x([0-9a-fA-F]{1,6});""").replace(t) { m ->
            val v = m.groupValues[1].toIntOrNull(16) ?: 32
            runCatching { String(Character.toChars(v)) }.getOrDefault(" ")
        }
        t = Regex("""&#([0-9]{1,7});""").replace(t) { m ->
            val v = m.groupValues[1].toIntOrNull() ?: 32
            runCatching { String(Character.toChars(v)) }.getOrDefault(" ")
        }
        return t
    }

    private fun decode(s: String): String = s

    private fun collapseBlank(s: String): String = s
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(Regex("""[ \t\u00A0]+\n"""), "\n")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()

    private fun be16(b: ByteArray, p: Int): Int {
        if (p + 1 >= b.size) return 0
        return ((b[p].toInt() and 0xFF) shl 8) or (b[p + 1].toInt() and 0xFF)
    }

    private fun be32(b: ByteArray, p: Int): Int {
        if (p + 3 >= b.size) return 0
        return ((b[p].toInt() and 0xFF) shl 24) or ((b[p + 1].toInt() and 0xFF) shl 16) or
            ((b[p + 2].toInt() and 0xFF) shl 8) or (b[p + 3].toInt() and 0xFF)
    }

    private fun indexOf(hay: ByteArray, needle: ByteArray, from: Int): Int {
        if (needle.isEmpty()) return -1
        var i = from.coerceAtLeast(0)
        val last = hay.size - needle.size
        while (i <= last) {
            var k = 0
            while (k < needle.size && hay[i + k] == needle[k]) k++
            if (k == needle.size) return i
            i++
        }
        return -1
    }
}
