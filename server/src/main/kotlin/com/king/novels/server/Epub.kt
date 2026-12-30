package com.king.novels.server

import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element

class EpubChapter(val no: Int, val entry: String, val title: String, val body: String) {
    val chars: Int get() = body.count { !it.isWhitespace() }
}

class EpubDoc(val title: String, val chapters: List<EpubChapter>, val cover: ByteArray?, val coverType: String)

/** 只读 EPUB 解析：目录、正文章节、封面。解析结果按文件时间戳缓存。 */
object Epub {

    private data class Cached(val stamp: Long, val size: Long, val doc: EpubDoc)
    private val cache = HashMap<String, Cached>()

    fun load(f: File): EpubDoc? {
        val key = f.absolutePath
        val c = cache[key]
        if (c != null && c.stamp == f.lastModified() && c.size == f.length()) return c.doc
        val doc = runCatching { parse(f) }.onFailure { println("epub 解析失败 ${f.name}: ${it.message}") }.getOrNull()
        if (doc != null) cache[key] = Cached(f.lastModified(), f.length(), doc)
        return doc
    }

    private fun xml(bytes: ByteArray): Document? = runCatching {
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = false
        f.isExpandEntityReferences = false
        runCatching { f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        runCatching { f.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        f.newDocumentBuilder().parse(bytes.inputStream())
    }.getOrNull()

    private fun decode(bytes: ByteArray): String {
        val head = String(bytes, 0, minOf(bytes.size, 260), Charsets.ISO_8859_1)
        val m = Regex("""encoding=["']([A-Za-z0-9\-_]+)["']""").find(head)
        val cs = runCatching { m?.let { java.nio.charset.Charset.forName(it.groupValues[1]) } }.getOrNull()
        if (cs != null) return String(bytes, cs)
        return Book.decodeText(bytes)
    }

    private fun attrs(e: Element, name: String): String = e.getAttribute(name).orEmpty()

    private fun elements(d: Document, tag: String): List<Element> {
        val nodes = d.getElementsByTagName(tag)
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
    }

    private fun entryBytes(zip: ZipFile, path: String): ByteArray? =
        runCatching { zip.getEntry(path)?.let { zip.getInputStream(it).readBytes() } }.getOrNull()

    private fun parse(f: File): EpubDoc {
        ZipFile(f).use { zip ->
            val container = entryBytes(zip, "META-INF/container.xml") ?: throw IllegalStateException("no container")
            val cdoc = xml(container) ?: throw IllegalStateException("bad container")
            val rootPath = elements(cdoc, "rootfile").firstOrNull()?.let { attrs(it, "full-path") }
                ?: throw IllegalStateException("no rootfile")
            val base = if (rootPath.contains('/')) rootPath.substringBeforeLast('/') + "/" else ""
            val opfBytes = entryBytes(zip, rootPath) ?: throw IllegalStateException("no opf")
            val opf = xml(opfBytes) ?: throw IllegalStateException("bad opf")

            // manifest：id -> (href, type, properties)
            val items = HashMap<String, Triple<String, String, String>>()
            for (it in elements(opf, "item")) {
                items[attrs(it, "id")] = Triple(attrs(it, "href"), attrs(it, "media-type"), attrs(it, "properties"))
            }

            // 书名
            val title = elements(opf, "title").firstOrNull()?.textContent?.trim()
                ?.ifBlank { null } ?: f.nameWithoutExtension

            // 封面：cover-image 属性 -> meta name=cover -> id/href 里带 cover 的图
            var cover: ByteArray? = null
            var coverType = "image/jpeg"
            val coverByProp = items.entries.firstOrNull { it.value.third.contains("cover-image") }
            val coverByMeta = elements(opf, "meta").firstOrNull { attrs(it, "name").equals("cover", true) }
                ?.let { m -> items[attrs(m, "content")] }
            val coverItem = coverByProp?.value
                ?: coverByMeta
                ?: items.entries.firstOrNull {
                    it.value.second.startsWith("image/") &&
                        (it.key.contains("cover", true) || it.value.first.contains("cover", true))
                }?.value
            if (coverItem != null) {
                val bytes = entryBytes(zip, base + coverItem.first)
                if (bytes != null) { cover = bytes; coverType = coverItem.second }
            }
            if (cover == null) {
                // 有的书封面放在一个 xhtml 页里，页面里 <img src=...>
                items.entries.firstOrNull {
                    it.value.first.contains("cover", true) && it.value.second.contains("html", true)
                }?.let { (_, v) ->
                    val html = entryBytes(zip, base + v.first)?.let { decode(it) }.orEmpty()
                    val src = Regex("""<img[^>]+src=["']([^"']+)["']""").find(html)?.groupValues?.get(1)
                    if (src != null) entryBytes(zip, base + src)?.let {
                        cover = it
                        coverType = if (src.lowercase().endsWith(".png")) "image/png" else "image/jpeg"
                    }
                }
            }

            // 目录标题：优先 NCX
            val ncxPath = items.values.firstOrNull { it.second == "application/x-dtbncx+xml" }?.first
                ?: items.values.firstOrNull { it.first.endsWith(".ncx", true) }?.first
            val ncxTitles = HashMap<String, String>()
            if (ncxPath != null) {
                val ncxBytes = entryBytes(zip, base + ncxPath)
                val ncx = ncxBytes?.let { xml(it) }
                if (ncx != null) {
                    for (np in elements(ncx, "navPoint")) {
                        val text = np.getElementsByTagName("text").item(0)?.textContent?.trim().orEmpty()
                        val src = (np.getElementsByTagName("content").item(0) as? Element)
                            ?.let { attrs(it, "src") }.orEmpty()
                        if (text.isNotBlank() && src.isNotBlank()) ncxTitles[src.substringBefore('#')] = text
                    }
                }
            }

            // spine 顺序
            val spine = elements(opf, "itemref").mapNotNull { ref ->
                items[attrs(ref, "idref")]?.first
            }.filter { it.isNotBlank() }

            val chapters = ArrayList<EpubChapter>()
            var no = 0
            for (href in spine) {
                val path = base + href
                val bytes = entryBytes(zip, path) ?: continue
                val html = decode(bytes)
                val body = htmlToText(html)
                if (body.isBlank()) continue
                no += 1
                val heading = Regex("""(?is)<h[1-3][^>]*>([\s\S]{1,80}?)</h[1-3]>""")
                    .find(html)?.groupValues?.get(1)?.let { htmlToText(it).replace("\n", "").trim() }.orEmpty()
                val docTitle = Regex("""(?is)<title[^>]*>([\s\S]{1,80}?)</title>""")
                    .find(html)?.groupValues?.get(1)?.let { htmlToText(it).replace("\n", "").trim() }.orEmpty()
                val t = ncxTitles[href.substringBefore('#')].orEmpty()
                    .ifBlank { heading }
                    .ifBlank { docTitle }
                    .ifBlank { "第${no}节" }
                chapters.add(EpubChapter(no, href, t, body))
            }
            return EpubDoc(title, chapters, cover, coverType)
        }
    }

    private fun entities(s0: String): String {
        var s = s0
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        s = s.replace("&quot;", "\"").replace("&apos;", "'").replace("&mdash;", "—").replace("&hellip;", "…")
        s = Regex("""&#x([0-9a-fA-F]+);""").replace(s) { m ->
            val cp = m.groupValues[1].toIntOrNull(16) ?: return@replace m.value
            runCatching { String(Character.toChars(cp)) }.getOrDefault(m.value)
        }
        s = Regex("""&#([0-9]+);""").replace(s) { m ->
            val cp = m.groupValues[1].toIntOrNull() ?: return@replace m.value
            runCatching { String(Character.toChars(cp)) }.getOrDefault(m.value)
        }
        return s
    }

    fun htmlToText(html: String): String {
        var s = html
        s = s.replace(Regex("""(?is)<head[\s\S]*?</head>"""), "")
        s = s.replace(Regex("""(?is)<style[\s\S]*?</style>"""), "")
        s = s.replace(Regex("""(?is)<script[\s\S]*?</script>"""), "")
        s = s.replace(Regex("""(?i)<br\s*/?>"""), "\n")
        s = s.replace(Regex("""(?i)</(p|div|h1|h2|h3|h4|h5|h6|li|tr|section|article|blockquote)>"""), "\n")
        s = s.replace(Regex("""(?s)<[^>]+>"""), "")
        s = entities(s)
        s = s.replace("\r\n", "\n").replace('\u00A0', ' ')
        s = s.lines().joinToString("\n") { it.trim() }
        s = Regex("""\n{3,}""").replace(s, "\n\n")
        return s.trim()
    }
}
