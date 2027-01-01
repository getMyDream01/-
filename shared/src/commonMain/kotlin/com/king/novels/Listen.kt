package com.king.novels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 此刻正在听的那一本。阅读页开始朗读时写进来，「统计」「我的」读出去。
 * 只记当下，不落盘：它是「现在在干嘛」，不是历史。
 */
object Listen {
    var on by mutableStateOf(false)
    var bookId by mutableStateOf("")
    var bookTitle by mutableStateOf("")
    var chapter by mutableIntStateOf(0)
    var chapterTitle by mutableStateOf("")
    var page by mutableIntStateOf(0)
    var since by mutableLongStateOf(0L)

    fun start(bookId: String, bookTitle: String, chapter: Int, chapterTitle: String, page: Int) {
        if (!on) since = nowMillis()
        this.bookId = bookId
        this.bookTitle = bookTitle
        this.chapter = chapter
        this.chapterTitle = chapterTitle
        this.page = page
        on = true
    }

    fun stop() {
        on = false
        since = 0L
    }

    /** 已经念了多久（分钟）；不到一分钟也返回 0 */
    fun minutes(): Int = if (!on || since <= 0L) 0 else ((nowMillis() - since) / 60_000L).toInt()
}

/**
 * 听书（书的朗读）。
 *
 * 这把「读」的状态从阅读页里搬了出来：阅读页排版完成后把分页交给它，
 * 它自己记着读到第几页、第几页里的第几句、这一句压在哪些行上，
 * 所以退出阅读页去「播放」页、去书架，朗读都不会断；书的页码和进度也跟着走。
 *
 * 真正开口的那一下挂在 AppRoot 的 LaunchedEffect 上（那里一直在组合树上），
 * 每念完一句回调一次、token +1 再念下一句。
 */
object Read {
    var on by mutableStateOf(false)
    var playing by mutableStateOf(false)
    var bookId by mutableStateOf("")
    var bookTitle by mutableStateOf("")
    var chapter by mutableIntStateOf(0)
    var chapterTitle by mutableStateOf("")
    var page by mutableIntStateOf(0)
    var pageCount by mutableIntStateOf(1)
    var seg by mutableIntStateOf(0)
    var segCount by mutableIntStateOf(0)
    /** 当前这句压在页面上的行区间（含），给阅读页做选中高亮 */
    var lineStart by mutableIntStateOf(0)
    var lineEnd by mutableIntStateOf(-1)
    var token by mutableLongStateOf(0L)
    var note by mutableStateOf("")
    var since by mutableLongStateOf(0L)

    private data class Seg(val page: Int, val text: String, val ls: Int, val le: Int)

    private var segs: List<Seg> = emptyList()
    private var boundKey = ""
    private var autoLoaded = false

    val rate: Float get() = Prefs.get("ttsRate", "1.0").toFloatOrNull() ?: 1.0f

    /** 当前这句原文：全屏听书页把这句话摆到中间 */
    val curText: String
        get() = segs.getOrNull(seg.coerceIn(0, (segs.size - 1).coerceAtLeast(0)))?.text.orEmpty()

    /** 下一句：压在下面当预览，念完就顶上来 */
    val nextText: String get() = segs.getOrNull(seg + 1)?.text.orEmpty()

    /** 全书进度（0–1），播放页那根进度条用 */
    val percent: Float
        get() {
            val total = runCatching { Library.chapters(bookId).size }.getOrDefault(0)
            if (total <= 0) return 0f
            val pc = pageCount.coerceAtLeast(1)
            return ((chapter + (page + 1f) / pc) / total).coerceIn(0f, 1f)
        }

    // ── 起停 ─────────────────────────────────────────────

    /** 从这一页的第一句开始念；pages 是阅读页刚排好的分页，没排好就传空 */
    fun start(
        bookId: String, bookTitle: String, chapter: Int, chapterTitle: String,
        pages: List<RPage>, page: Int, segIdx: Int = 0
    ): Boolean {
        if (!Speech.available()) {
            note = "这端没有系统朗读，听书请在安卓手机上用"
            AppLog.i("tts", "开始听书失败：本端不支持")
            return false
        }
        this.bookId = bookId
        this.bookTitle = bookTitle
        this.chapter = chapter
        this.chapterTitle = chapterTitle
        segs = emptyList()
        boundKey = ""
        autoLoaded = false
        bindPages(pages, page)
        this.page = page.coerceAtLeast(0)
        this.seg = segIdx.coerceIn(0, (segs.size - 1).coerceAtLeast(0))
        if (!audioMixOn()) runCatching { MusicPlayer.pauseIfPlaying() }
        on = true
        playing = true
        note = ""
        since = nowMillis()
        saveProgress()
        AppLog.i("tts", "开始听书《$bookTitle》第 ${chapter + 1} 章 第 ${page + 1} 页 第 ${seg + 1} 句")
        token += 1L
        return true
    }

    /**
     * 只念这一段（长按选中后的「朗读」）：不动整本书的连续朗读状态，
     * 念完就结束，不会自己往下翻页。
     */
    fun speakOnce(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        if (!Speech.available()) {
            note = "这端没有系统朗读，听书请在安卓手机上用"
            AppLog.i("tts", "朗读选中段失败：本端不支持")
            return false
        }
        if (!audioMixOn()) runCatching { MusicPlayer.pauseIfPlaying() }
        runCatching { Speech.stop() }
        Speech.speak(t) { }
        AppLog.i("tts", "朗读选中段 ${t.length} 字：${t.take(14)}…")
        return true
    }

    fun resume() {
        if (!on) return
        if (!audioMixOn()) runCatching { MusicPlayer.pauseIfPlaying() }
        playing = true
        since = if (since <= 0L) nowMillis() else since
        token += 1L
        AppLog.i("tts", "继续朗读 第 ${chapter + 1} 章 第 ${page + 1} 页")
    }

    fun pause() {
        playing = false
        runCatching { Speech.stop() }
        Listen.stop()
        AppLog.i("tts", "暂停朗读 第 ${chapter + 1} 章 第 ${page + 1} 页 第 ${seg + 1} 句")
    }

    fun toggle() {
        if (!on) return
        if (playing) pause() else resume()
    }

    /** 往上退一句；只在句内退，句首再点不动（不跨页，免得跟翻页打架） */
    fun prevSeg() {
        if (segs.isEmpty() || seg <= 0) return
        seg -= 1
        locate()
        saveProgress()
        if (playing) token += 1L
        AppLog.i("tts", "上一句 → 第 ${seg + 1}/${segs.size}")
    }

    /** 往下一句；已经是最后一句就按念完处理（翻页 / 换章） */
    fun nextSeg() {
        if (segs.isEmpty()) return
        if (seg + 1 < segs.size) {
            seg += 1
            locate()
            saveProgress()
            if (playing) token += 1L
            AppLog.i("tts", "下一句 → 第 ${seg + 1}/${segs.size}")
        } else {
            onDone()
        }
    }

    /** 目录里直接跳章：清掉当前章的分句，等 take() 重新装 */
    fun gotoChapter(idx: Int) {
        if (bookId.isBlank()) return
        val total = runCatching { Library.chapters(bookId).size }.getOrDefault(0)
        if (idx < 0 || (total > 0 && idx >= total)) return
        chapter = idx
        chapterTitle = ""
        segs = emptyList()
        seg = 0
        page = 0
        pageCount = 1
        segCount = 0
        lineStart = 0
        lineEnd = -1
        boundKey = ""
        autoLoaded = false
        saveProgress()
        if (playing) token += 1L
        AppLog.i("tts", "跳章 → 第 ${idx + 1} 章")
    }

    fun stop() {
        playing = false
        on = false
        note = ""
        since = 0L
        runCatching { Speech.stop() }
        Listen.stop()
        token += 1L
        AppLog.i("tts", "停止朗读")
    }

    // ── 阅读页那边喂过来的排版 ───────────────────────────

    /**
     * 阅读页每次排好版（换章、改字号、改边距）都调这里。
     * 只在读到这一本、这一章时才接：别的书的分页不能把当前进度挤掉。
     */
    fun bindPages(pages: List<RPage>, pageIdx: Int = page) {
        if (bookId.isBlank()) return
        val key = "$bookId#$chapter#${pages.size}:${pages.firstOrNull()?.lines?.size ?: 0}"
        if (key == boundKey) return
        val prevText = segs.getOrNull(seg)?.text.orEmpty()
        segs = pages.flatMapIndexed { i, p -> splitPage(p, i) }
        boundKey = key
        pageCount = pages.size.coerceAtLeast(1)
        autoLoaded = false
        // 换版之后按「刚才念到的那句」重新对上位置，对不上就落回这一页的头一句
        val keep = if (prevText.length >= 6) {
            segs.indexOfFirst { it.text.startsWith(prevText.take(6)) }
        } else -1
        seg = when {
            keep >= 0 -> keep
            pageIdx in 0 until pageCount -> segs.indexOfFirst { it.page >= pageIdx }.let { if (it < 0) 0 else it }
            else -> 0
        }
        segCount = segs.size
        locate()
    }

    /** 用户在阅读页自己翻页 / 跳章：跟着他的页面重新从第一句念 */
    fun seek(chapter: Int, chTitle: String, page: Int, pages: List<RPage>) {
        val moved = chapter != this.chapter || page != this.page
        this.chapter = chapter
        if (chTitle.isNotBlank()) chapterTitle = chTitle
        if (pages.isNotEmpty()) {
            if (pages.size != pageCount || boundKey.isEmpty()) bindPages(pages, page)
        }
        this.page = page.coerceAtLeast(0)
        val first = segs.indexOfFirst { it.page >= page }
        seg = if (first < 0) 0 else first
        segCount = segs.size
        locate()
        saveProgress()
        if (moved && playing) token += 1L
    }

    // ── 念 ─────────────────────────────────────────────

    /** 取出当前这句要念的字；这一章还没装载就先装载（后台换章走这条路） */
    suspend fun take(): String? {
        if (segs.isEmpty() || seg >= segs.size || seg < 0) {
            if (segs.isEmpty()) loadAuto()
            if (segs.isEmpty()) return null
        }
        val s = segs.getOrNull(seg.coerceIn(0, segs.size - 1)) ?: return null
        locate()
        return s.text
    }

    private suspend fun loadAuto() {
        if (bookId.isBlank()) return
        val ch = runCatching { Library.chapter(bookId, chapter) }.getOrNull() ?: return
        if (ch.title.isNotBlank()) chapterTitle = ch.title
        segs = autoChunks(ch.body)
        pageCount = 1
        page = 0
        seg = 0
        segCount = segs.size
        autoLoaded = true
        boundKey = "$bookId#$chapter#auto"
        AppLog.i("tts", "后台装载第 ${chapter + 1} 章：${segs.size} 句")
    }

    /** 念完一句：同一页接着下一句，页末翻页，章末进下一章 */
    fun onDone() {
        if (!playing) return
        if (seg + 1 < segs.size) {
            seg += 1
            locate()
            saveProgress()
            token += 1L
            return
        }
        val total = runCatching { Library.chapters(bookId).size }.getOrDefault(0)
        if (total > 0 && chapter + 1 < total) {
            chapter += 1
            chapterTitle = ""
            segs = emptyList()
            seg = 0
            page = 0
            pageCount = 1
            segCount = 0
            lineStart = 0
            lineEnd = -1
            boundKey = ""
            autoLoaded = false
            saveProgress()
            AppLog.i("tts", "本章念完 → 第 ${chapter + 1} 章")
            token += 1L
        } else {
            playing = false
            note = "全书念完了"
            Listen.stop()
            AppLog.i("tts", "全书念完 $bookTitle")
        }
    }

    private fun locate() {
        val s = segs.getOrNull(seg.coerceIn(0, (segs.size - 1).coerceAtLeast(0))) ?: return
        if (s.page >= 0) page = s.page
        lineStart = s.ls
        lineEnd = s.le
        segCount = segs.size
    }

    private fun saveProgress() {
        if (bookId.isBlank()) return
        val total = runCatching { Library.chapters(bookId).size }.getOrDefault(0).coerceAtLeast(1)
        val pc = pageCount.coerceAtLeast(1)
        val pct = ((chapter + (page + 1f) / pc) / total).coerceIn(0f, 1f)
        runCatching {
            Library.saveProgress(
                ReadProgress(bookId, chapter, page.coerceAtLeast(0), pc, pct, nowMillis(), chapterTitle)
            )
        }
        Listen.start(bookId, bookTitle, chapter, chapterTitle, page)
    }

    // ── 切句 ───────────────────────────────────────────

    /** 一页切成几句：按句号收尾，一句 80–160 字，行区间留给高亮 */
    private fun splitPage(p: RPage, pIdx: Int): List<Seg> {
        val out = ArrayList<Seg>()
        val buf = StringBuilder()
        var ls = 0
        var le = -1
        fun flush() {
            val t = buf.toString().trim()
            if (t.isNotEmpty()) out.add(Seg(pIdx, t, ls, le.coerceAtLeast(ls)))
            buf.setLength(0)
            le = -1
        }
        p.lines.forEachIndexed { i, raw ->
            val l = raw.trim()
            if (l.isEmpty()) return@forEachIndexed
            if (buf.isEmpty()) ls = i
            buf.append(l)
            le = i
            val tail = l.lastOrNull()
            val endP = tail != null && tail in "。！？…”』」）"
            if ((buf.length >= 80 && endP) || buf.length >= 170) flush()
        }
        flush()
        return out
    }

    /** 没有排版信息时（后台续章）按段落切 */
    private fun autoChunks(body: String): List<Seg> {
        val t = body.replace("\r\n", "\n").replace('\u3000', ' ').trim()
        if (t.isEmpty()) return emptyList()
        val out = ArrayList<Seg>()
        var i = 0
        while (i < t.length) {
            var end = (i + 200).coerceAtMost(t.length)
            if (end < t.length) {
                val cut = t.lastIndexOfAny(charArrayOf('。', '！', '？', '\n'), end)
                if (cut > i + 60) end = cut + 1
            }
            val seg = t.substring(i, end).trim()
            if (seg.isNotEmpty()) out.add(Seg(0, seg, 0, 0))
            i = end
        }
        return out
    }
}
