package com.king.novels

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import com.king.novels.mobi.MobiExtract

@Serializable
data class StoredChapter(val title: String, val body: String, val isVolume: Boolean = false)

/** 带字符偏移的切章结果：start/len 基于归一化后纯文本，读取时按同一规则归一化后 substring 截取 */
data class StoredChapOff(val title: String, val start: Int, val len: Int, val isVolume: Boolean = false)

@Serializable
data class ChapterMeta(
    val title: String,
    val start: Int = 0,
    val len: Int = 0,
    val chars: Int = 0,
    /** epub/mobi 章定位：留盘原文件里的相对路径（可带 #锚点）；txt 留空走字节偏移 */
    val href: String = "",
    /** 该条目是一卷（卷标题），而非普通章 */
    val isVolume: Boolean = false,
    /** 目录层级，从 1 起；1 为顶级章/卷，2+ 为更深嵌套。0 为旧缓存兜底 */
    val level: Int = 0
)

@Serializable
data class StoredBook(
    val id: String,
    val title: String,
    val chapters: List<StoredChapter>,
    val importedAt: Long = 0L
)

@Serializable
data class LibBook(
    val id: String,
    val title: String,
    val kind: String,          // server | local
    val serverId: String = "",
    val chapterCount: Int = 0,
    val updatedAt: Long = 0L,
    val cover: String = "",    // 本地封面文件相对路径
    val hasCover: Boolean = false,
    val author: String = "",   // 作者（可手改）
    val group: String = "",    // 所属分组 id，空 = 没分组
    val src: String = "",      // 导入时的原始文件名，扫描页比对「已导入」用
    /** 懒加载留盘原文件相对路径（epub/mobi）；空 = 旧 body.txt 落盘格式 */
    val srcRel: String = ""
)

/** 书架里的文件夹（分组） */
@Serializable
data class LibGroup(
    val id: String,
    val name: String,
    val createdAt: Long = 0L,
    /** 位置：local=仅书架分类；rel:reading=授权目录·阅读相关；rel:download=授权目录·书籍下载 */
    val location: String = "local",
    /** 映射到授权目录下的分组文件夹 SAF uri（轻量映射：只建目录保存链接，不删不改不搬文件）；空=未映射 */
    val dirUri: String = ""
)

@Serializable
data class ReadProgress(
    val bookId: String,
    val chapter: Int = 0,
    val page: Int = 0,
    val pageCount: Int = 1,
    val percent: Float = 0f,
    val updatedAt: Long = 0L,
    val title: String = ""
)

private val libJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

private fun keyOf(id: String): String =
    id.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").take(48)

/** 本地书库：书目录、章节缓存、阅读进度（并同步到电脑） */
object Library {
    private const val INDEX_KEY = "libraryIndex"

    fun books(): List<LibBook> {
        val raw = Prefs.get(INDEX_KEY, "")
        if (raw.isBlank()) return emptyList()
        return runCatching { libJson.decodeFromString<List<LibBook>>(raw) }.getOrDefault(emptyList())
    }

    fun saveBooks(list: List<LibBook>) {
        Prefs.put(INDEX_KEY, libJson.encodeToString(list))
    }

    // ── 书架排布：排序、置顶、隐藏（移出书架但不删） ──────────────────────
    private fun idSet(key: String): Set<String> =
        Prefs.get(key, "").split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()

    fun shelfSort(): String = Prefs.get("shelfSort", "recent")

    /** 书架筛选：all / doing / unread / read */
    fun shelfFilter(): String = Prefs.get("shelfFilter", "all")
    fun setShelfFilter(v: String) = Prefs.put("shelfFilter", v)

    fun setShelfSort(v: String) = Prefs.put("shelfSort", v)

    fun pinnedIds(): Set<String> = idSet("shelfPin")

    fun isPinned(id: String): Boolean = id in pinnedIds()

    /** 置顶/取消置顶，返回置顶后的状态 */
    fun togglePin(id: String): Boolean {
        val s = pinnedIds().toMutableSet()
        val on = if (id in s) {
            s -= id; false
        } else {
            s += id; true
        }
        Prefs.put("shelfPin", s.joinToString(","))
        return on
    }

    fun hiddenIds(): Set<String> = idSet("shelfHidden")

    fun isHidden(id: String): Boolean = id in hiddenIds()

    fun setHidden(id: String, v: Boolean) {
        val s = hiddenIds().toMutableSet()
        if (v) s += id else s -= id
        Prefs.put("shelfHidden", s.joinToString(","))
    }

    fun hiddenBooks(): List<LibBook> {
        val h = hiddenIds()
        return books().filter { it.id in h }
    }

    fun asNovels(): List<NovelInfo> {
        val hidden = hiddenIds()
        val pin = pinnedIds()
        val list = books().filter { it.id !in hidden }.filter { b ->
            // 书架筛选：全部 / 在读 / 未读 / 已读完（Preference 里存着，改完重算书架）
            when (shelfFilter()) {
                "read" -> progress(b.id)?.let { it.percent >= 99.5f } == true
                "unread" -> progress(b.id) == null
                "doing" -> progress(b.id)?.let { it.percent in 0.5f..99.49f } == true
                else -> true
            }
        }
        val sorted = when (shelfSort()) {
            "title", "titlePinyin" -> list.sortedWith(Comparator { a, b ->
                val c = localizedCompare(a.title.trim(), b.title.trim())
                if (c != 0) c else a.id.compareTo(b.id)
            })
            "authorPinyin" -> list.sortedWith(Comparator { a, b ->
                val c = localizedCompare(a.author.trim(), b.author.trim())
                if (c != 0) c else a.id.compareTo(b.id)
            })
            // 自定义：沿用编辑态拖拽保存的书架顺序（列表当前顺序即存储序）
            "custom" -> list
            "added" -> list
            else -> list.sortedByDescending { progress(it.id)?.updatedAt ?: 0L }   // 最近读过的最前
        }
        val head = sorted.filter { it.id in pin }
        val rest = sorted.filter { it.id !in pin }
        return (head + rest).map {
            val local = it.kind != "server"
            NovelInfo(
                it.id, it.title, it.chapterCount,
                if (local) "local" else it.serverId,
                if (local) it.cover.isNotBlank() else it.hasCover,
                if (local) "local" else it.serverId
            )
        }
    }

    fun book(id: String): LibBook? = books().firstOrNull { it.id == id }

    fun serverName(id: String): String? = book(id)?.let { if (it.kind == "server") it.serverId else null }

    /** 是否连电脑上的书库（默认不连，只有用户自己打开才同步授权目录里的东西） */
    fun syncEnabled(): Boolean = Prefs.get("syncServer", "0") == "1"
    fun setSyncEnabled(v: Boolean) = Prefs.put("syncServer", if (v) "1" else "0")

    /** 从服务端刷新书目；本地导入的书保留。失败时返回 false，界面继续用缓存。 */
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        if (!syncEnabled()) {
            // 没开同步：只留手机里自己导入的书，不碰电脑目录
            val local = books().filter { it.kind != "server" }
            if (books().size != local.size) saveBooks(local)
            return@withContext false
        }
        val remote = runCatching { Api.novels() }.getOrNull() ?: return@withContext false
        val local = books().filter { it.kind != "server" }
        val server = remote.map {
            LibBook("srv:${it.id}", cleanTitle(it.title), "server", it.id, it.chapterCount, nowMillis(),
                "", it.hasCover)
        }
        saveBooks(server + local)
        true
    }

    // ── 章节 ──

    fun chapters(id: String): List<ChapterInfo> {
        val b = book(id) ?: return emptyList()
        if (b.kind == "local") {
            val idx = localIndex(id) ?: return legacyChapters(id)
            return idx.mapIndexed { i, c ->
                ChapterInfo(i, i + 1, BookParser.repairStored(c.title), "local", c.chars, "书库", "", isVolume = c.isVolume, level = c.level)
            }
        }
        if (b.kind == "pdf" || b.kind == "img") {
            val idx = localIndex(id) ?: return emptyList()
            return idx.mapIndexed { i, c ->
                ChapterInfo(i, i + 1, c.title, "local", 0, "页", "")
            }
        }
        val cached = fsRead("cache/${keyOf(id)}/index.json")
        if (!cached.isNullOrBlank()) {
            runCatching { libJson.decodeFromString<List<ChapterInfo>>(cached) }.getOrNull()?.let { return it }
        }
        return emptyList()
    }

    suspend fun fetchChapters(id: String): List<ChapterInfo> = withContext(Dispatchers.IO) {
        val b = book(id) ?: return@withContext emptyList()
        if (b.kind == "local") return@withContext chapters(id)
        val list = runCatching { Api.chapters(b.serverId) }.getOrNull() ?: return@withContext chapters(id)
        fsWrite("cache/${keyOf(id)}/index.json", libJson.encodeToString(list))
        val books = books().map { if (it.id == id) it.copy(chapterCount = list.size) else it }
        saveBooks(books)
        list
    }

    suspend fun chapter(id: String, index: Int): RChap? = withContext(Dispatchers.IO) {
        val ck = "$id#$index"
        chapCache[ck]?.let { return@withContext it }
        val b = book(id) ?: return@withContext null
        if (b.kind == "local") {
            // 懒加载书：原文件留盘，按目录 href 按需从 epub 取一章
            if (b.srcRel.isNotBlank()) {
                val idx = localIndex(id) ?: return@withContext null
                val m = idx.getOrNull(index) ?: return@withContext null
                // 指纹维度磁盘元数据缓存：进程重启/切书回来免重复解析 HTML→段模型；原文件被替换后指纹自动失效
                val fp = resolveBookFingerprint(fsAbsolutePath(b.srcRel) ?: "")
                if (fp.reliable) {
                    cacheReadMeta("epub_chapter_v#$index", fp)?.let { payload ->
                        runCatching { libJson.decodeFromString<RChap>(payload) }.getOrNull()?.let {
                            chapCache[ck] = it
                            return@withContext it
                        }
                    }
                }
                if (m.href == COVER_CHAPTER_MARK) {
                    val r = RChap(index, BookParser.repairStored(m.title), COVER_CHAPTER_MARK)
                    chapCache[ck] = r
                    return@withContext r
                }
                var rich = ChapterRich()
                var paras: List<RichPara> = emptyList()
                val body = when {
                    m.href.startsWith("idx:") -> {
                        val out = mobiOut(id, b.srcRel) ?: return@withContext null
                        val srcIdx = m.href.removePrefix("idx:").toIntOrNull() ?: index
                        val html = out.cleanedHtml(srcIdx)
                        paras = runCatching { parseEpubParas(html, "") }.getOrDefault(emptyList())
                        val imgN = paras.count { it is RichPara.ImagePara }
                        val rels = paras.filterIsInstance<RichPara.ImagePara>().joinToString { it.image.rel }
                        val linkRuns = paras.filterIsInstance<RichPara.TextPara>()
                            .flatMap { p -> p.runs.filter { it.link != null }.map { it.link!! } }
                        AppLog.i("chapter", "mobi ch=$index「${m.title}」 html=${html.length} head=${html.take(120)} paras=${paras.size} img=$imgN rels=[$rels] links=[${linkRuns.joinToString()}]")
                        BookParser.plainText(html)
                    }
                    m.href == "txt:off" -> {
                        val text = plainTextBook(id, b.srcRel) ?: return@withContext null
                        val s = m.start.coerceIn(0, text.length)
                        val e = (m.start + m.len).coerceIn(s, text.length)
                        text.substring(s, e)
                    }
                    m.href.startsWith("txt:") -> {
                        val list = textParsedBook(id, b.src, b.srcRel) ?: return@withContext null
                        val srcIdx = m.href.removePrefix("txt:").toIntOrNull() ?: index
                        list.getOrNull(srcIdx)?.body ?: ""
                    }
                    else -> {
                        val zip = epubZip(id, b.srcRel) ?: return@withContext null
                        rich = BookParser.epubChapterRich(zip, m.href)
                        paras = BookParser.epubChapterParas(zip, m.href)
                        BookParser.epubChapterText(zip, m.href)
                    }
                }
                val r = RChap(index, BookParser.repairStored(m.title), BookParser.repairStored(body), isVolume = m.isVolume, rich = rich, paras = paras)
                chapCache[ck] = r
                if (fp.reliable) {
                    runCatching { cacheWriteMeta("epub_chapter_v#$index", fp, libJson.encodeToString(r)) }
                }
                return@withContext r
            }
            val idx = localIndex(id)
            val text = if (idx != null) localText(id) else null
            if (idx != null && text != null) {
                val m = idx.getOrNull(index) ?: return@withContext null
                val s = m.start.coerceIn(0, text.length)
                val e = (m.start + m.len).coerceIn(s, text.length)
                // 早先导入的书里存的就是乱码，读的时候顺手纠回来
                val r = RChap(index, BookParser.repairStored(m.title), BookParser.repairStored(text.substring(s, e)), isVolume = m.isVolume)
                chapCache[ck] = r
                return@withContext r
            }
            return@withContext legacyChapter(id, index)?.also { chapCache[ck] = it }
        }
        val file = "cache/${keyOf(id)}/ch-$index.json"
        val cached = fsRead(file)
        if (!cached.isNullOrBlank()) {
            runCatching { libJson.decodeFromString<RChap>(cached) }.getOrNull()?.let { return@withContext it }
        }
        val remote = runCatching { Api.chapter(b.serverId, index) }.getOrNull() ?: return@withContext null
        val ch = RChap(remote.index, remote.title, remote.body)
        fsWrite(file, libJson.encodeToString(ch))
        ch
    }

    // ── 本地书的新存法：titles+offsets 一份 json，正文一份 txt ──

    private var idxCacheId = ""
    private var idxCache: List<ChapterMeta>? = null

    /** 最近看过的几章，来回翻章就不用再读文件、再纠一遍乱码 */
    private val chapCache = object : LinkedHashMap<String, RChap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RChap>?): Boolean = size > 8
    }

    /** 懒加载书：留盘 epub 解压后的 zip（按书缓存，切书/清缓存时放掉） */
    private var zipCacheId = ""
    private var zipCache: Map<String, ByteArray>? = null

    /** 章节图片字节缓存（bookId#rel → bytes），LRU 上限；切书/清缓存放掉 */
    private val imageCache = object : LinkedHashMap<String, ByteArray>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 12
    }

    /** 懒加载书：按 rel 取章节图片字节（epub 条目 / mobi 内嵌 record）；失败返回 null。后台线程调，不卡主线程 */
    fun chapterImage(id: String, rel: String): ByteArray? {
        if (rel.isBlank()) return null
        val b = book(id) ?: return null
        if (b.srcRel.isBlank()) return null
        val key = "$id#$rel"
        imageCache[key]?.let { return it }
        val bytes = when {
            rel.startsWith("recindex:") || rel.startsWith("kindle:") || rel.startsWith("resource:") -> {
                val out = mobiOut(id, b.srcRel) ?: run { AppLog.i("img", "mobiOut 失败 rel=$rel"); return null }
                out.book?.getResourceByHref(rel)
            }
            else -> {
                val raw = fsReadBytes(b.srcRel) ?: return null
                unzipEntry(raw, rel)
            }
        }
        if (bytes == null) { AppLog.i("img", "取流失败 rel=$rel book=${id}"); return null }
        imageCache[key] = bytes
        AppLog.i("img", "取流成功 rel=$rel ${bytes.size}B")
        return bytes
    }

    /** 正文目录页锚点跳转：按目录 href（filepos/kindle:pos）反查 mobi 章节序号；找不到返回 null。 */
    fun mobiChapterIndexByHref(id: String, target: String): Int? {
        val b = book(id) ?: return null
        if (b.srcRel.isBlank()) return null
        val out = mobiOut(id, b.srcRel) ?: return null
        val tp = fileposOf(target) ?: return null
        out.hrefs.forEachIndexed { i, h ->
            if (fileposOf(h) == tp) return i
        }
        return null
    }

    private fun fileposOf(h: String): Int? {
        if (!h.startsWith("filepos:")) return null
        return h.removePrefix("filepos:").trimStart('0').toIntOrNull()
    }

    private fun epubZip(id: String, srcRel: String): Map<String, ByteArray>? {
        if (id == zipCacheId) return zipCache
        val bytes = fsReadBytes(srcRel) ?: return null
        // 阅读期只解压正文文本条目，图片/字体/媒体不进内存，避免大包 OOM 后章节被误判失败
        zipCache = unzipEpubText(bytes)
        zipCacheId = id
        return zipCache
    }

    /** 懒加载书：留盘 mobi 骨架解析结果（按书缓存，切书/清缓存时放掉） */
    private var mobiCacheId = ""
    private var mobiCache: MobiExtract.Out? = null
    private val mobiLock = Any()

    private fun mobiOut(id: String, srcRel: String): MobiExtract.Out? = synchronized(mobiLock) {
        if (id == mobiCacheId) return@synchronized mobiCache
        mobiCache?.book?.close()
        val raf = mobiOpenRandomAccess(srcRel) ?: run {
            mobiCacheId = ""; mobiCache = null
            return@synchronized null
        }
        val out = MobiExtract.extractSource(raf)
        if (out == null) {
            raf.close()
            mobiCacheId = ""; mobiCache = null
            return@synchronized null
        }
        mobiCache = out
        mobiCacheId = id
        mobiCache
    }

    /** 懒加载书：文本类整本解析结果（章节标题+正文，按书缓存，切书/清缓存时放掉） */
    private var textParsedId = ""
    private var textParsed: List<StoredChapter>? = null

    private fun textParsedBook(id: String, fileName: String, srcRel: String): List<StoredChapter>? {
        if (id == textParsedId) return textParsed
        val bytes = fsReadBytes(srcRel) ?: return null
        textParsed = BookParser.parse(fileName, bytes)?.chapters
        textParsedId = id
        return textParsed
    }

    /** 纯文本按章偏移截取：解码归一化后的整本书文本（按书缓存，不切章） */
    private var plainTextId = ""
    private var plainText = ""

    private fun plainTextBook(id: String, srcRel: String): String? {
        if (id == plainTextId && plainText.isNotEmpty()) return plainText
        val bytes = fsReadBytes(srcRel) ?: return null
        plainText = BookParser.decodePlain(bytes)
        plainTextId = id
        return plainText
    }

    /** 「缓存清理」页要看的内存占用：章节几章、正文几份 */
    fun chapterCacheCount(): Int = chapCache.size
    fun textCacheCount(): Int = (if (textCache.isNotEmpty()) 1 else 0) + (if (textCache2.isNotEmpty()) 1 else 0)

    /** 把章节、正文、目录这些内存缓存全放掉；下次打开书会重新从文件读 */
    fun clearMemoryCache() {
        chapCache.clear()
        textCacheId = ""; textCache = ""
        textCache2Id = ""; textCache2 = ""
        idxCacheId = ""; idxCache = null
        zipCacheId = ""; zipCache = null
        imageCache.clear()
        mobiCache?.book?.close()
        mobiCacheId = ""; mobiCache = null
        textParsedId = ""; textParsed = null
        plainTextId = ""; plainText = ""
        AppLog.i("cache", "清空章节/正文/目录内存缓存")
    }

    private fun localIndex(id: String): List<ChapterMeta>? {
        if (id == idxCacheId) return idxCache
        val raw = fsRead("books/${keyOf(id)}/index.json") ?: return null
        var list = runCatching { libJson.decodeFromString<List<ChapterMeta>>(raw) }.getOrNull() ?: return null
        // 老索引里没有字数（或者被别的路径写成了 0）：按偏移从正文里数一遍补回去，
        // 否则详情页和目录会整排显示「0 字」，看着像书是空的
        if (list.any { it.chars == 0 }) {
            val body = localText(id)
            if (!body.isNullOrEmpty()) {
                list = list.map { m ->
                    if (m.chars > 0) m else {
                        val end = (m.start + m.len).coerceIn(0, body.length)
                        val st = m.start.coerceIn(0, body.length)
                        m.copy(chars = if (end > st) body.substring(st, end).count { ch -> !ch.isWhitespace() } else 0)
                    }
                }
                fsWrite("books/${keyOf(id)}/index.json", libJson.encodeToString(list))
            }
        }
        idxCacheId = id
        idxCache = list
        return list
    }

    private var textCacheId = ""
    private var textCache = ""
    private var textCache2Id = ""
    private var textCache2 = ""

    private fun localText(id: String): String? {
        if (id == textCacheId && textCache.isNotEmpty()) return textCache
        if (id == textCache2Id && textCache2.isNotEmpty()) {
            textCacheId = id; textCache = textCache2
            return textCache
        }
        val raw = fsRead("books/${keyOf(id)}/body.txt") ?: return null
        textCache2Id = textCacheId; textCache2 = textCache
        textCacheId = id; textCache = raw
        return raw
    }

    /**
     * 把本机这本（手机上导入的）整本正文上传到电脑：走 /api/import 落成电脑书库里的一个 txt 文件。
     * 只做"上传"这一件事——电脑那边把它当新文件解析切章，之后网盘/NAS 想怎么存都行。
     * 返回 (成功?, 电脑上的文件名或失败原因)
     */
    suspend fun uploadToServer(id: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val b = book(id) ?: return@withContext false to "本机没有这本书的记录"
        val body = fsRead("books/${keyOf(id)}/body.txt")
        if (body.isNullOrBlank()) {
            AppLog.i("upload", "没有正文文件 key=${keyOf(id)}")
            return@withContext false to "本机没有正文文件（旧格式的书请重新导入一次）"
        }
        val title = b.title.ifBlank { "未命名" }
        val safe = title.map { ch ->
            if (ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?' || ch == '"' ||
                ch == '<' || ch == '>' || ch == '|' || ch == '\n' || ch == '\r'
            ) '_' else ch
        }.joinToString("")
        AppLog.i("upload", "POST /api/import name=$safe.txt chars=${body.length} 目标=${Api.baseUrl}")
        val bytes = body.encodeToByteArray()
        var lastErr = "未知错误"
        repeat(3) { attempt ->
            val (ok, why) = Api.importBookWhy("$safe.txt", bytes)
            if (ok) {
                AppLog.i("upload", "成功 server=$why attempt=$attempt")
                return@withContext true to why
            }
            lastErr = why
            AppLog.i("upload", "失败 attempt=$attempt $why")
            if (attempt < 2) {
                AppLog.i("upload", "第 ${attempt + 1} 次没成，2 秒后重试")
                kotlinx.coroutines.delay(2000)
            }
        }
        false to lastErr
    }

    /** 整本正文（章节标题已含在 body.txt 里），给「另存为 txt」用 */
    fun bookText(id: String): String? = fsRead("books/${keyOf(id)}/body.txt")

    // ── 跨书搜索：书架顶上那个放大镜 ──

    data class SearchHit(
        val bookId: String,
        val bookTitle: String,
        val chapter: Int,
        val chapterTitle: String,
        val snippet: String
    )

    /**
     * 在所有本地书里找词。网书（kind=server）没有本地正文，跳过不报错。
     * body.txt 一次读进来按偏移找，命中点再用章节索引二分定到第几章，不逐章读文件。
     */
    suspend fun searchAll(q: String, perBook: Int = 20, total: Int = 200): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val key = q.trim()
            if (key.isEmpty()) return@withContext emptyList()
            val out = ArrayList<SearchHit>()
            for (b in books()) {
                if (out.size >= total) break
                if (b.kind != "local") continue
                val idx = localIndex(b.id) ?: continue
                val text = bookText(b.id) ?: continue
                var from = 0
                var n = 0
                while (n < perBook && out.size < total) {
                    val at = text.indexOf(key, from, ignoreCase = true)
                    if (at < 0) break
                    val ci = chapterAt(idx, at)
                    val cTitle = idx.getOrNull(ci)?.let { BookParser.repairStored(it.title) } ?: ""
                    val s = (at - 18).coerceAtLeast(0)
                    val e = (at + key.length + 28).coerceAtMost(text.length)
                    val snip = text.substring(s, e)
                        .replace('\n', ' ').replace('\r', ' ').replace('\u3000', ' ').trim()
                    out += SearchHit(b.id, cleanTitle(b.title), ci, cTitle, snip)
                    from = at + key.length
                    n++
                }
            }
            AppLog.i("search", "跨书「$key」命中 ${out.size} 条")
            out
        }

    /** 偏移落第几章：index.json 里每章 start 递增，二分一下就行 */
    private fun chapterAt(idx: List<ChapterMeta>, at: Int): Int {
        var lo = 0
        var hi = idx.size - 1
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (idx[mid].start <= at) {
                ans = mid
                lo = mid + 1
            } else hi = mid - 1
        }
        return ans
    }

    /** 旧格式（一整本大 json）兼容读，顺便缓存，避免每次翻章都重新解 6MB */
    private var legacyId = ""
    private var legacyBook: StoredBook? = null

    private fun storedBook(id: String): StoredBook? {
        if (id == legacyId) return legacyBook
        val raw = fsRead("books/${keyOf(id)}.json") ?: return null
        val b = runCatching { libJson.decodeFromString<StoredBook>(raw) }.getOrNull()
        legacyId = id
        legacyBook = b
        return b
    }

    private fun legacyChapters(id: String): List<ChapterInfo> {
        val stored = storedBook(id) ?: return emptyList()
        return stored.chapters.mapIndexed { i, c ->
            ChapterInfo(i, i + 1, BookParser.repairStored(c.title), "local", c.body.count { !it.isWhitespace() }, "书库", "")
        }
    }

    private fun legacyChapter(id: String, index: Int): RChap? {
        val stored = storedBook(id) ?: return null
        val c = stored.chapters.getOrNull(index) ?: return null
        return RChap(index, BookParser.repairStored(c.title), BookParser.repairStored(c.body))
    }

    /** 导入一本本地 txt：切章 → 存成新的 index+body → 加进书库 */
    fun importText(fileName: String, text: String): LibBook? {
        val chapters = fitChapters(splitChapters(text))
        if (chapters.isEmpty()) return null
        val title = cleanTitle(fileName.substringBeforeLast('.'))
        val id = reuseIdFor(fileName) ?: ("loc:" + abs(nowMillis()))
        if (!writeLocal(id, chapters)) return null
        val newBook = LibBook(id, title, "local", "", chapters.size, nowMillis(), src = fileName)
        saveBooks(listOf(newBook) + books().filterNot { it.id == id })
        AppLog.i("lib", "导入 TXT《$title》src=$fileName")
        return newBook
    }

    /**
     * 换编码重新解析同一本书：不换 id，进度、封面、分组、置顶都还在。
     * 用户嫌这本书乱码（GBK 当 UTF-8 解那种），重选同一个文件后按指定编码重读一遍。
     */
    fun reimport(
        id: String,
        fileName: String,
        bytes: ByteArray,
        charset: String,
        onStage: (Float, String) -> Unit = { _, _ -> }
    ): Result<LibBook> {
        val old = book(id) ?: return Result.failure(Exception("这本书已经不在书架上了"))
        onStage(0.05f, "按 $charset 读文件")
        val parsed = BookParser.parse(fileName, bytes, charset)
            ?: return Result.failure(Exception("按 $charset 还是读不出正文，换个编码再试"))
        onStage(0.6f, "解析出 ${parsed.chapters.size} 章")
        val chapters = fitChapters(parsed.chapters)
        if (chapters.isEmpty()) return Result.failure(Exception("按 $charset 读不出正文，换个编码再试"))
        onStage(0.75f, "切章 ${chapters.size} 节")
        if (!writeLocal(id, chapters)) return Result.failure(Exception("正文写不下"))
        // 换掉正文以后旧的章节缓存和整本缓存全作废，否则阅读页还会吐出原来的乱码
        chapCache.clear()
        old.srcRel.takeIf { it.isNotBlank() }?.let {
            fsAbsolutePath(it)?.let { p -> runCatching { cacheInvalidate(p) } }
        }
        textCacheId = ""; textCache = ""
        textCache2Id = ""; textCache2 = ""
        idxCacheId = ""; idxCache = null
        val fresh = old.copy(
            title = parsed.title.ifBlank { old.title },
            chapterCount = chapters.size,
            updatedAt = nowMillis()
        )
        saveBooks(books().map { if (it.id == id) fresh else it })
        AppLog.i("decode", "换编码重读 $id ← $charset，${chapters.size} 章")
        onStage(1f, "重新解析完成")
        return Result.success(fresh)
    }

    /** 写新格式：index.json（标题 + 偏移）+ body.txt（正文），翻章只读一小段，快得多 */
    private fun writeLocal(id: String, chapters: List<StoredChapter>): Boolean {
        val sb = StringBuilder()
        val meta = ArrayList<ChapterMeta>(chapters.size)
        chapters.forEach { c ->
            meta.add(ChapterMeta(c.title, sb.length, c.body.length, c.body.count { !it.isWhitespace() }, isVolume = c.isVolume))
            sb.append(c.body).append('\n')
        }
        val key = keyOf(id)
        if (!fsWrite("books/$key/index.json", libJson.encodeToString(meta))) return false
        if (!fsWrite("books/$key/body.txt", sb.toString())) return false
        return true
    }

    /** 导入时碰到书库里已有同一本书：合并到原记录，还是照样另存一份副本 */
    enum class DupMode { MERGE, COPY }

    /**
     * 这个文件是不是已经在书库里了（按 src 全名 → 去扩展名的文件名 → 书名三级匹配）。
     * 命中就返回那条已有记录，UI 拿去问用户「合并还是继续导入」。
     */
    fun duplicateOf(fileName: String, title: String = ""): LibBook? {
        val t = if (title.isBlank()) cleanTitle(fileName.substringBeforeLast('.')) else title
        val id = dupIdsFor(fileName, t).firstOrNull() ?: return null
        return books().firstOrNull { it.id == id }
    }

    /** 继续导入时的副本名：原名后面接（1）（2）…，撞了就往下顺 */
    private fun copyTitle(base: String): String {
        val used = books().map { it.title }.toSet()
        var n = 1
        while (true) {
            val t = "$base（$n）"
            if (t !in used) return t
            n++
        }
    }

    /**
     * 懒加载目录导入的通用落盘：原文件留盘 src.<ext>，只写目录 index.json；封面单独存。
     */
    private fun saveTocBook(
        doc: BookParser.TocDoc,
        fileName: String,
        ext: String,
        bytes: ByteArray,
        mode: DupMode,
        onStage: (Float, String) -> Unit
    ): Result<LibBook> {
        val dupIds = dupIdsFor(fileName, doc.title)
        val old = if (mode == DupMode.MERGE)
            dupIds.firstOrNull()?.let { rid -> books().firstOrNull { it.id == rid } } else null
        val id = old?.id ?: ("loc:" + abs(nowMillis()) + ":" + abs(fileName.hashCode()))
        val keepTitle = if (mode == DupMode.COPY && dupIds.isNotEmpty()) copyTitle(doc.title) else doc.title
        val key = keyOf(id)
        val srcRel = "books/$key/src.$ext"
        if (!fsWriteBytes(srcRel, bytes)) return Result.failure(Exception("原文件存不下"))
        val meta = doc.entries.map {
            ChapterMeta(
                it.title, start = it.start, len = it.len, chars = it.len,
                href = it.href, isVolume = it.isGroup, level = it.level
            )
        }
        if (!fsWrite("books/$key/index.json", libJson.encodeToString(meta))) {
            // 回滚半成品：原文件已落盘但目录没写成，删掉残留，别在书库里留一本打不开的空壳
            fsDelete(srcRel)
            return Result.failure(Exception("目录存不下"))
        }
        // 旧格式残留清掉，避免被当成 body.txt 偏移链路读
        fsDelete("books/$key/body.txt")
        fsDelete("books/$key.json")
        var coverRel = ""
        doc.cover?.let { cv ->
            val cext = when {
                cv.size > 3 && cv[0] == 0xFF.toByte() && cv[1] == 0xD8.toByte() -> "jpg"
                cv.size > 4 && cv[0] == 0x89.toByte() -> "png"
                else -> "webp"
            }
            val rel = "covers/${key}.$cext"
            if (fsWriteBytes(rel, cv)) coverRel = rel
        }
        val newBook = LibBook(
            id, keepTitle, "local", "", meta.size, nowMillis(),
            coverRel, coverRel.isNotBlank(), src = fileName, srcRel = srcRel
        )
        saveBooks(listOf(newBook) + books().filterNot { it.id == id })
        if (mode == DupMode.MERGE) dupIds.drop(1).forEach { deleteBook(it) }
        onStage(1f, "导入完成")
        return Result.success(newBook)
    }

    /**
     * epub 懒加载导入：原文件留盘 src.epub，只解析目录（标题 + 条目 href）与封面，正文翻开时按需从原文件解。
     */
    private fun importEpubToc(
        fileName: String,
        bytes: ByteArray,
        mode: DupMode,
        onStage: (Float, String) -> Unit
    ): Result<LibBook> {
        onStage(0.2f, "读取目录 ${bytes.size / 1024} KB")
        val doc = BookParser.parseTocEpub(fileName, bytes)
            ?: return Result.failure(Exception("这个 epub 读不出目录"))
        onStage(0.7f, "目录 ${doc.entries.size} 章 · ${doc.title}")
        return saveTocBook(doc, fileName, "epub", bytes, mode, onStage)
    }

    /**
     * mobi/azw3 懒加载导入：骨架目录解析成功才走新链路；失败返回 null，由调用方回退旧 body.txt 落盘。
     */
    private fun importMobiToc(
        fileName: String,
        ext: String,
        bytes: ByteArray,
        mode: DupMode,
        onStage: (Float, String) -> Unit
    ): Result<LibBook>? {
        val doc = BookParser.parseTocMobi(fileName, bytes) ?: return null
        onStage(0.2f, "读取目录 ${bytes.size / 1024} KB")
        onStage(0.7f, "目录 ${doc.entries.size} 章 · ${doc.title}")
        return saveTocBook(doc, fileName, ext, bytes, mode, onStage)
    }

    /** 文本类（txt/md/rtf/html/fb2/docx）懒加载导入：整本解析结果阅读时按书缓存，不落 body.txt。 */
    private fun importTextToc(
        fileName: String,
        ext: String,
        bytes: ByteArray,
        mode: DupMode,
        onStage: (Float, String) -> Unit
    ): Result<LibBook>? {
        val doc = BookParser.parseTocTextLike(fileName, bytes) ?: return null
        onStage(0.2f, "读取目录 ${bytes.size / 1024} KB")
        onStage(0.7f, "目录 ${doc.entries.size} 章 · ${doc.title}")
        return saveTocBook(doc, fileName, ext, bytes, mode, onStage)
    }

    /** 导入任意格式：本机解析 epub/mobi/docx/txt/html…，连封面一起取出来 */
    fun importBook(
        fileName: String,
        bytes: ByteArray,
        mode: DupMode = DupMode.MERGE,
        onStage: (Float, String) -> Unit = { _, _ -> }
    ): Result<LibBook> {
        if (bytes.isEmpty()) return Result.failure(Exception("文件是空的"))
        val ext0 = fileName.substringAfterLast('.', "").lowercase()
        if (ext0 == "pdf") return importPdf(fileName, bytes, mode, onStage)
        if (ext0 == "cbz") return importCbz(fileName, bytes, mode, onStage)
        if (ext0 == "epub") return importEpubToc(fileName, bytes, mode, onStage)
        if (ext0 in setOf("mobi", "azw", "azw3", "prc", "pdb")) {
            importMobiToc(fileName, ext0, bytes, mode, onStage)?.let { return it }
            // 骨架解析失败：落回旧的整本解析落盘链路
        }
        if (ext0 in setOf("txt", "text", "md", "markdown", "docx", "html", "htm", "xhtml", "fb2", "rtf")) {
            importTextToc(fileName, ext0, bytes, mode, onStage)?.let { return it }
        }
        onStage(0.05f, "读取文件 ${bytes.size / 1024} KB")
        val parsed = BookParser.parse(fileName, bytes)
            ?: return Result.failure(Exception("这个文件读不出正文"))
        onStage(0.62f, "解析出 ${parsed.chapters.size} 章 · ${parsed.title}")
        val chapters = fitChapters(parsed.chapters)
        if (chapters.isEmpty()) return Result.failure(Exception("这个文件读不出正文"))
        onStage(0.76f, "切章 ${chapters.size} 节")
        // 合并：认 src / 文件名 / 书名复用原来的 id，正文重写、封面重烘，分组、进度、书签都还是原来那份
        // 继续导入：另生成一条记录，书名接（1），两条各自独立
        val dupIds = dupIdsFor(fileName, parsed.title)
        val old = if (mode == DupMode.MERGE)
            dupIds.firstOrNull()?.let { rid -> books().firstOrNull { it.id == rid } } else null
        val id = old?.id ?: ("loc:" + abs(nowMillis()) + ":" + abs(fileName.hashCode()))
        val keepTitle = if (mode == DupMode.COPY && dupIds.isNotEmpty()) copyTitle(parsed.title) else parsed.title
        if (!writeLocal(id, chapters)) return Result.failure(Exception("正文存不下"))
        // 旧的大 json 不再写，顺手清掉同名残留
        fsDelete("books/${keyOf(id)}.json")
        onStage(0.92f, "写入书库")
        var coverRel = ""
        val cv = parsed.coverBytes
        if (cv != null && cv.isNotEmpty()) {
            val ext = when {
                cv.size > 3 && cv[0] == 0xFF.toByte() -> "jpg"
                cv.size > 4 && cv[0] == 0x89.toByte() -> "png"
                else -> "webp"
            }
            val rel = "covers/${keyOf(id)}.$ext"
            if (fsWriteBytes(rel, cv)) coverRel = rel
            onStage(0.97f, if (coverRel.isNotBlank()) "存封面" else "封面存不下")
        }
        val newBook = LibBook(
            id, keepTitle, "local", "", chapters.size, nowMillis(),
            coverRel, coverRel.isNotBlank(), src = fileName
        )
        // 新书插到最前面；合并的那本就地替换，条数不变
        saveBooks(listOf(newBook) + books().filterNot { it.id == id })
        AppLog.i("lib", when {
            mode == DupMode.COPY && dupIds.isNotEmpty() -> "另存副本《$keepTitle》src=$fileName"
            old != null -> "重导覆盖《$keepTitle》src=$fileName"
            else -> "新增《$keepTitle》src=$fileName"
        })
        // 合并时把以前重复导入留下的同书副本清掉（正文、缓存、进度一起删），书库里只留这一条；
        // 继续导入是用户明确要两份，不动已有记录
        if (mode == DupMode.MERGE) dupIds.drop(1).forEach {
            AppLog.i("lib", "清理重复导入的旧记录 $it")
            deleteBook(it)
        }
        onStage(1f, "导入完成")
        return Result.success(newBook)
    }

    // ── 图片页书（PDF / CBZ）：逐页看图，不走正文链路 ──
    private fun imgKey(id: String) = keyOf(id)

    /** "pdf" 或 "img"（CBZ 那种一堆图片） */
    fun imgKind(id: String): String = Prefs.get("imgKind:${imgKey(id)}", "")

    fun isImgBook(id: String): Boolean = imgKind(id).isNotEmpty()

    /** CBZ 每页图片的相对路径，按页序；PDF 返回空 */
    fun imgPages(id: String): List<String> {
        val raw = Prefs.get("imgPages:${imgKey(id)}", "")
        if (raw.isBlank()) return emptyList()
        return runCatching { libJson.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun pdfRel(id: String): String = "books/${imgKey(id)}/src.pdf"

    fun imgPageSaved(id: String): Int = Prefs.get("imgpage:$id", "").toIntOrNull() ?: 0

    fun saveImgPage(id: String, page: Int) = Prefs.put("imgpage:$id", page.toString())

    private fun writePageIndex(key: String, pages: Int): Boolean {
        val meta = (0 until pages).map { ChapterMeta("第 ${it + 1} 页", 0, 0, 0) }
        if (!fsWrite("books/$key/index.json", libJson.encodeToString(meta))) return false
        return fsWrite("books/$key/body.txt", "")
    }

    private fun importPdf(fileName: String, bytes: ByteArray, mode: DupMode, onStage: (Float, String) -> Unit): Result<LibBook> {
        val dup = duplicateOf(fileName)
        val reuse = if (mode == DupMode.MERGE) reuseIdFor(fileName) else null
        val id = reuse ?: ("loc:" + abs(nowMillis()) + ":" + abs(fileName.hashCode()))
        val key = imgKey(id)
        onStage(0.12f, "存 PDF ${bytes.size / 1024} KB")
        if (!fsWriteBytes("books/$key/src.pdf", bytes)) return Result.failure(Exception("PDF 存不下"))
        onStage(0.35f, "打开 PDF")
        val pages = PdfPainter.pageCount("books/$key/src.pdf")
        if (pages <= 0) return Result.failure(Exception("这个 PDF 打不开：可能加密、损坏，或只是纯文字流"))
        onStage(0.6f, "共 $pages 页")
        if (!writePageIndex(key, pages)) return Result.failure(Exception("页索引存不下"))
        fsDelete("books/$key.json")
        Prefs.put("imgKind:$key", "pdf")
        val baseTitle = fileName.substringBeforeLast('.').ifBlank { "PDF" }
        val title = if (mode == DupMode.COPY && dup != null) copyTitle(baseTitle) else baseTitle
        val b = LibBook(id, title, "pdf", "", pages, nowMillis(), "", false, src = fileName)
        saveBooks(listOf(b) + books().filterNot { it.id == id })
        AppLog.i("import", "PDF 导入：$title 共 $pages 页" + if (reuse != null) "（覆盖旧记录）" else "")
        onStage(1f, "导入完成")
        return Result.success(b)
    }

    private fun importCbz(fileName: String, bytes: ByteArray, mode: DupMode, onStage: (Float, String) -> Unit): Result<LibBook> {
        val zip = unzipBytes(bytes) ?: return Result.failure(Exception("CBZ 解不开"))
        val ok = setOf("jpg", "jpeg", "png", "webp")
        val imgs = zip.keys.filter { it.substringAfterLast('.', "").lowercase() in ok }
            .sortedWith(compareBy({ it.length }, { it.lowercase() }))
        if (imgs.isEmpty()) return Result.failure(Exception("CBZ 里没有图片页"))
        val dup = duplicateOf(fileName)
        val reuse = if (mode == DupMode.MERGE) reuseIdFor(fileName) else null
        val id = reuse ?: ("loc:" + abs(nowMillis()) + ":" + abs(fileName.hashCode()))
        val key = imgKey(id)
        val rels = ArrayList<String>(imgs.size)
        imgs.forEachIndexed { i, name ->
            val ext = name.substringAfterLast('.', "").lowercase()
            val rel = "books/$key/img/p${i.toString().padStart(4, '0')}.$ext"
            if (fsWriteBytes(rel, zip.getValue(name))) rels.add(rel)
            if (i % 10 == 0) onStage(0.1f + 0.8f * i / imgs.size, "写入第 ${i + 1}/${imgs.size} 页")
        }
        if (rels.isEmpty()) return Result.failure(Exception("CBZ 里没有图片页"))
        if (!writePageIndex(key, rels.size)) return Result.failure(Exception("页索引存不下"))
        fsDelete("books/$key.json")
        Prefs.put("imgKind:$key", "img")
        Prefs.put("imgPages:$key", libJson.encodeToString(rels))
        val baseTitle = fileName.substringBeforeLast('.').ifBlank { "漫画" }
        val title = if (mode == DupMode.COPY && dup != null) copyTitle(baseTitle) else baseTitle
        val b = LibBook(id, title, "img", "", rels.size, nowMillis(), "", false, src = fileName)
        saveBooks(listOf(b) + books().filterNot { it.id == id })
        AppLog.i("import", "CBZ 导入：$title 共 ${rels.size} 页" + if (reuse != null) "（覆盖旧记录）" else "")
        onStage(1f, "导入完成")
        return Result.success(b)
    }

    // ── 重复书查找 / 合并 ──
    /**
     * 同一个源文件重复导入时复用它原来的 id：进度、分组、书签、阅读记录都接着用，
     * 不会在多出一条「同名但进度不同步」的副本。认 src 全名，认不到再比去扩展名后的书名。
     */
    private fun normTitle(t: String): String = cleanTitle(t)
        .replace(Regex("[《》【】（）()〈〉「」·:：★☆,，。\\s-]"), "")
        .lowercase()

    /**
     * 同一本书重复导入时把已有记录交回来（第一条就是该留的那条）：
     * 认 src 全名 → 认去掉扩展名的文件名 → 认书名（老记录没存 src 时靠这条兜住）。
     * 命中多条说明之前已经重复导入过，多的那些在导入结束后删掉，只留读过的/章数多的那条。
     */
    private fun dupIdsFor(fileName: String, title: String): List<String> {
        val srcName = fileName.trim()
        val base = normTitle(fileName.substringBeforeLast('.'))
        val bookTitle = normTitle(title)
        val hits = books().filter { b ->
            (srcName.isNotEmpty() && b.src.equals(srcName, ignoreCase = true)) ||
                (base.isNotEmpty() && b.src.isNotBlank() && normTitle(b.src.substringBeforeLast('.')) == base) ||
                (bookTitle.isNotEmpty() && normTitle(b.title) == bookTitle)
        }
        return hits.sortedWith(
            compareByDescending<LibBook> { progress(it.id) != null }
                .thenByDescending { it.chapterCount }
        ).map { it.id }
    }

    private fun reuseIdFor(fileName: String): String? =
        dupIdsFor(fileName, cleanTitle(fileName.substringBeforeLast('.'))).firstOrNull()

    // 同名书（书名去掉标点、书名号、星号后再比）视为一组重复；
    // 合并时留「读过的那本」优先，其次章数多的，其余连同正文一起删掉。
    fun duplicateGroups(): List<List<LibBook>> {
        fun norm(t: String): String = t
            .replace(Regex("[《》【】（）()〈〉「」·:：★☆,，。\\s-]"), "")
            .lowercase()
        return books()
            .filter { norm(it.title).isNotEmpty() }
            .groupBy { norm(it.title) }
            .filter { it.value.size > 1 }
            .values.toList()
    }

    fun mergeDuplicates(): Int {
        var dropped = 0
        duplicateGroups().forEach { grp ->
            val keep = grp.maxWithOrNull(
                compareBy(
                    { if (progress(it.id) != null) 1 else 0 },
                    { it.chapterCount },
                    { -grp.indexOf(it) }
                )
            ) ?: return@forEach
            grp.filter { it.id != keep.id }.forEach { dup ->
                AppLog.i("dedupe", "合并重复书：留 ${keep.title} 删 ${dup.title}(${dup.id})")
                deleteBook(dup.id)
                dropped++
            }
        }
        return dropped
    }

    fun deleteBook(id: String) {
        val srcRel = book(id)?.srcRel.orEmpty()
        saveBooks(books().filter { it.id != id })
        fsDelete("books/${keyOf(id)}.json")
        fsDelete("books/${keyOf(id)}/index.json")
        fsDelete("books/${keyOf(id)}/body.txt")
        if (srcRel.isNotBlank()) {
            fsAbsolutePath(srcRel)?.let { runCatching { cacheInvalidate(it) } }
            fsDelete(srcRel)
        }
        Prefs.put("progress:$id", "")
        Prefs.put("imgKind:${keyOf(id)}", "")
        Prefs.put("imgPages:${keyOf(id)}", "")
        Prefs.put("imgpage:$id", "")
    }

    // ── 书籍信息 / 分组（文件夹） ──

    private const val GROUP_KEY = "libraryGroups"

    fun groups(): List<LibGroup> {
        val raw = Prefs.get(GROUP_KEY, "")
        if (raw.isBlank()) return emptyList()
        return runCatching { libJson.decodeFromString<List<LibGroup>>(raw) }.getOrDefault(emptyList())
    }

    fun saveGroups(list: List<LibGroup>) = Prefs.put(GROUP_KEY, libJson.encodeToString(list))

    private fun update(id: String, f: (LibBook) -> LibBook) {
        val all = books()
        if (all.none { it.id == id }) return
        saveBooks(all.map { if (it.id == id) f(it) else it })
    }

    /** 改书名、作者 */
    fun editInfo(id: String, title: String, author: String) = update(id) {
        it.copy(title = title.trim().ifBlank { it.title }, author = author.trim())
    }

    /** 换封面：字节存进 covers/ 里，再改书目录 */
    fun setCover(id: String, bytes: ByteArray): Boolean {
        val b = book(id) ?: return false
        val ext = when {
            bytes.size > 3 && bytes[0] == 0xFF.toByte() -> "jpg"
            bytes.size > 4 && bytes[0] == 0x89.toByte() -> "png"
            else -> "webp"
        }
        val rel = "covers/${keyOf(id)}.$ext"
        if (!fsWriteBytes(rel, bytes)) return false
        update(id) { it.copy(cover = rel, hasCover = true) }
        Covers.map.remove(id)
        Covers.tint.remove(id)
        return true
    }

    /** 新建一个文件夹，把 ids 放进去；location 见 LibGroup 注释。非 local 时在授权目录找/建映射文件夹（轻量，不阻断建分组） */
    fun newGroup(name: String, ids: List<String>, location: String = "local"): LibGroup {
        val t = name.trim().ifBlank { "分组" }
        val dirUri = if (location == "local") "" else ensureGroupFolder(location, t) ?: ""
        val g = LibGroup("grp:" + abs(nowMillis()), t, nowMillis(), location, dirUri)
        saveGroups(groups() + g)
        if (ids.isNotEmpty()) setGroup(ids, g.id)
        return g
    }

    /** 按名复用已有分组；没有才新建。返回对应分组。 */
    fun ensureGroup(name: String, location: String = "local"): LibGroup {
        val t = name.trim()
        groups().firstOrNull { it.name == t }?.let { return it }
        return newGroup(t, emptyList(), location)
    }

    fun renameGroup(gid: String, name: String) =
        saveGroups(groups().map { if (it.id == gid) it.copy(name = name.trim().ifBlank { it.name }) else it })

    fun setGroup(ids: List<String>, gid: String) {
        val all = books()
        val set = ids.toSet()
        saveBooks(all.map { if (it.id in set) it.copy(group = gid) else it })
    }

    fun booksIn(gid: String): List<LibBook> = books().filter { it.group == gid }

    /** 解散文件夹：书都放回书架，文件夹本身删掉 */
    fun dissolveGroup(gid: String) {
        setGroup(booksIn(gid).map { it.id }, "")
        saveGroups(groups().filter { it.id != gid })
    }

    /** 连书一起删 */
    fun deleteGroupWithBooks(gid: String) {
        booksIn(gid).forEach { deleteBook(it.id) }
        saveGroups(groups().filter { it.id != gid })
    }

    // ── 进度 ──

    fun progress(id: String): ReadProgress? {
        val raw = Prefs.get("progress:$id", "") 
        if (raw.isBlank()) return null
        return runCatching { libJson.decodeFromString<ReadProgress>(raw) }.getOrNull()
    }

    fun saveProgress(p: ReadProgress) {
        Prefs.put("progress:${p.bookId}", libJson.encodeToString(p))
    }


    /** 把本机导入的书逐本上传到电脑书库，返回 成功本数 to 总本数 */
    suspend fun uploadAllLocal(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val list = books().filter { it.kind != "server" }
        var ok = 0
        list.forEach { b ->
            val r = uploadToServer(b.id)
            if (r.first) ok++ else AppLog.i("sync", "上传失败 ${b.title}：${r.second}")
            kotlinx.coroutines.delay(300)
        }
        AppLog.i("sync", "上传本地书 $ok/${list.size}")
        ok to list.size
    }

    /** 最近的同步记录（运行日志里带 [sync]/[net]/[upload] 的几行） */
    fun recentSyncLog(limit: Int = 12): List<String> =
        AppLog.lines().filter { it.contains("[sync]") || it.contains("[net]") || it.contains("[upload]") }
            .takeLast(limit)

    fun serverAddr(): String = Prefs.get("serverUrl", Api.baseUrl)

    /** 连接自检：给「同步」面板和「未连接」提示一个明确的说法 */
    suspend fun pingServer(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val r = Api.ping()
        AppLog.i("net", "自检 ${if (r.first) "通" else "不通"} · ${r.second}")
        r
    }

    // ── 默认封面 ──
    // 用户上传的一张图，存成 covers/__default__.*；开了「全部用默认封面」以后
    // 所有书都不再按各自的封面解，统一用这张。
    fun defaultCover(): String = Prefs.get("defaultCover", "")

    fun setDefaultCover(bytes: ByteArray, ext: String = "png"): Boolean {
        val rel = "covers/__default__.$ext"
        if (!fsWriteBytes(rel, bytes)) return false
        Prefs.put("defaultCover", rel)
        AppLog.i("cover", "设置默认封面 ${bytes.size} B → $rel")
        return true
    }

    fun clearDefaultCover() {
        val rel = defaultCover()
        if (rel.isNotBlank()) fsDelete(rel)
        Prefs.put("defaultCover", "")
        Prefs.put("coverDefaultAll", "false")
        AppLog.i("cover", "清除默认封面")
    }

    fun coverDefaultAll(): Boolean = Prefs.get("coverDefaultAll", "false") == "true"
    fun setCoverDefaultAll(v: Boolean) = Prefs.put("coverDefaultAll", if (v) "true" else "false")
}

// 标题行的判法放宽：中文回目动辄二三十字，以前卡 40 字上限，整本五百万字只切出十几章
private val chapterHead = Regex(
    "^第[0-9０-９零〇一二三四五六七八九十百千万两]{1,12}[章节回卷篇集幕][^\\n]{0,70}$"
)
private val chapterHeadEn = Regex(
    "^(?:Chapter|CHAPTER|chapter)\\s{0,2}[0-9]{1,4}\\b[^\\n]{0,50}$"
)
private val chapterHeadMisc = Regex(
    "^(?:序章|序言|序|楔子|引子|前言|后记|尾声|终章|完结|番外|外传|附录)[^\\n]{0,30}$"
)
// 「一、」「（二）」「３、」这类旧式回目
private val chapterHeadNum = Regex(
    "^[（(]?[0-9０-９一二三四五六七八九十百零〇]{1,6}[）)]?[、．.：:]\\s?[^\\n]{1,50}$"
)
private val tocHead = Regex("^(?:目录|目次|目 录|CONTENTS|Contents)$")



/** 按「第X章」这类标题行切章；没有标题就整本当一章 */
fun splitChapters(raw: String): List<StoredChapter> =
    splitChaptersWithOff(raw).map { StoredChapter(it.title, it.bodyText(raw), it.isVolume) }

/**
 * 带字符偏移切章：产出每章在归一化纯文本里的 [start, len)。
 * 偏移基于 [splitChaptersWithOff] 内部归一化后的文本；读取侧须按同一规则归一化后再 substring。
 */
fun splitChaptersWithOff(raw: String): List<StoredChapOff> {
    val text = BookParser.normalizePlain(raw)
    val lines = text.split("\n")
    val lineStart = IntArray(lines.size)
    var acc = 0
    for (i in lines.indices) { lineStart[i] = acc; acc += lines[i].length + 1 }
    fun lineToRange(from: Int, to: Int): IntRange {
        val s = if (from < lines.size) lineStart[from] else text.length
        val e = when {
            to <= 0 -> s
            to > lines.size -> text.length
            else -> lineStart[to - 1] + lines[to - 1].length
        }
        return s..e.coerceAtLeast(s)
    }
    /** 裁掉区间前后空白，返回（绝对起点，裁后正文） */
    fun trimmed(range: IntRange): Pair<Int, String> {
        var s = range.first
        var e = range.last
        while (s < e && text[s].isWhitespace()) s++
        while (e > s && text[e - 1].isWhitespace()) e--
        return s to text.substring(s, e)
    }
    // 开头一块样本先选一条最贴合的目录规则（对齐 Legado）；选中后只用这一条判标题，不再并列匹配
    val selected = Regu.pickTocRule(text.take(20000))
    fun isHead(t: String): Boolean = when {
        selected != null && Regu.matchHead(selected, t) -> true
        else -> chapterHead.matches(t) || chapterHeadEn.matches(t) ||
            (chapterHeadMisc.matches(t) && t.length <= 20) ||
            (chapterHeadNum.matches(t) && t.length <= 30)
    }
    val heads = mutableListOf<Triple<Int, String, Boolean>>()
    lines.forEachIndexed { i, line ->
        val t = line.trim()
        if (t.isEmpty()) return@forEachIndexed
        if (t.length <= 12 && tocHead.matches(t)) return@forEachIndexed
        if (t.startsWith("#")) {
            heads += Triple(i, t.trimStart('#').trim(), false)
            return@forEachIndexed
        }
        val vol = selected != null && Regu.matchVolume(selected, t)
        if (isHead(t) || vol) heads += Triple(i, t, vol)
    }
    if (heads.isEmpty()) {
        val (bs, body) = trimmed(0..text.length)
        if (body.isEmpty()) return emptyList()
        // 一个章节标题都认不出来时，按「无规则匹配章节分割字数」硬切
        // （阅读界面里可调，默认 3000 字一段），免得整本变成一章、翻页卡死
        val step = (Prefs.get("splitChars", "3000").toIntOrNull() ?: 3000).coerceIn(800, 20000)
        if (body.length <= step * 1.5) return listOf(StoredChapOff("正文", bs, body.length))
        val cut = mutableListOf<StoredChapOff>()
        var i = 0
        var n = 0
        while (i < body.length) {
            var end = (i + step).coerceAtMost(body.length)
            if (end < body.length) {
                // 尽量断在句号或换行上，别腰斩一句话
                val win = body.lastIndexOf('。', end).takeIf { it > i + step / 2 }
                    ?: body.lastIndexOf('\n', end).takeIf { it > i + step / 2 }
                if (win != null) end = win + 1
            }
            val rawSeg = body.substring(i, end)
            val seg = rawSeg.trim()
            val head = seg.firstOrNull()
            val relHead = if (head != null) rawSeg.indexOf(head) else 0
            val segStart = bs + i + relHead
            n++
            cut += StoredChapOff("第 ${n} 段", segStart, seg.length)
            i = end
        }
        AppLog.i("scan", "无章节标题 → 按 $step 字切成 ${cut.size} 段")
        return cut
    }

    // 开头那段「目录」里逐条列标题、每条底下没有正文，算作重复项
    fun rangeOf(k: Int): IntRange {
        val from = heads[k].first + 1
        val to = if (k + 1 < heads.size) heads[k + 1].first else lines.size
        return lineToRange(from, to)
    }

    val out = mutableListOf<StoredChapOff>()
    val head = heads.first()
    if (head.first > 0) {
        val (ps, pre) = trimmed(lineToRange(0, head.first))
        if (pre.isNotEmpty() && pre.length > 40) out += StoredChapOff("卷首", ps, pre.length)
    }
    heads.forEachIndexed { k, h ->
        val (rs, body) = trimmed(rangeOf(k))
        if (h.third) {
            // 卷标题独立成条目（卷名下可无正文），目录里作层级标记
            out += StoredChapOff(h.second.take(60), rs, body.length, isVolume = true)
            return@forEachIndexed
        }
        if (body.isEmpty()) return@forEachIndexed
        // 目录式的条目：正文只有一两行且紧接下一个标题，跳过，等真正的同名标题
        if (body.length < 40 && k + 1 < heads.size && body.count { it == '\n' } <= 1 &&
            out.isNotEmpty() && out.last().len > 200
        ) {
            // 偏移链路下短目录条目不并入上一章文本区间，保留上一章区间不变，避免截取越界
            return@forEachIndexed
        }
        out += StoredChapOff(h.second.take(60), rs, body.length)
    }
    return out
}

/** 按偏移从归一化纯文本里取回章节正文（供旧链路 StoredChapter 映射用） */
private fun StoredChapOff.bodyText(raw: String): String {
    val text = BookParser.normalizePlain(raw)
    return text.substring(start, (start + len).coerceAtMost(text.length))
}

/** 数字转中文序号：1→一，11→十一，20→二十，99→九十九 */
fun numCn(n: Int): String {
    val d = "零一二三四五六七八九"
    if (n <= 10) return if (n == 10) "十" else d[n.coerceIn(0, 9)].toString()
    if (n < 20) return "十" + d[n - 10]
    if (n < 100) {
        val t = n / 10
        val u = n % 10
        return d[t].toString() + "十" + if (u == 0) "" else d[u].toString()
    }
    return n.toString()
}

/** 单章太长就按段落切开（10 万字一章分页要算很久，往后翻必卡） */
fun fitChapters(src: List<StoredChapter>, maxLen: Int = 6000): List<StoredChapter> {
    val out = ArrayList<StoredChapter>(src.size)
    // 合集本会出现同名回目（一册一套回目），重名的补「·之二」区分，目录里才找得到
    val seen = HashMap<String, Int>()
    src.forEach { c ->
        if (c.body.length <= maxLen * 1.4f) { out += c; return@forEach }
        val body = c.body
        var i = 0
        val parts = ArrayList<String>()
        while (i < body.length) {
            var end = (i + maxLen).coerceAtMost(body.length)
            if (end < body.length) {
                val nl = body.lastIndexOf('\n', end)
                if (nl > i + maxLen / 3) end = nl
            }
            parts += body.substring(i, end).trim()
            i = maxOf(end, i + 1)
        }
        parts.forEachIndexed { j, p ->
            if (p.isEmpty()) return@forEachIndexed
            val suffix = if (parts.size > 1) "（${numCn(j + 1)}）" else ""
            out += StoredChapter(c.title.take(50) + suffix, p, isVolume = c.isVolume)
        }
    }
    // 同名章再挂个次序，不然目录里一排看不出区别
    val dedup = ArrayList<StoredChapter>(out.size)
    out.forEach { c ->
        val k = seen[c.title] ?: 0
        seen[c.title] = k + 1
        dedup += if (k == 0) c else StoredChapter(c.title + "·" + numCn(k + 1), c.body, isVolume = c.isVolume)
    }
    return dedup
}

/** 预加载章数（默认 5） */
fun prefetchCount(): Int = Prefs.get("prefetch", "5").toIntOrNull()?.coerceIn(1, 20) ?: 5
fun setPrefetchCount(n: Int) = Prefs.put("prefetch", n.coerceIn(1, 20).toString())
