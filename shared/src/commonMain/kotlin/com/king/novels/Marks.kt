package com.king.novels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToInt

// ─────────────────────── 书签 ───────────────────────

/** 一条书签：记章号 + 章内位置比例（比例比页号抗排版变化，改字号也不会跑偏） */
@Serializable
data class BookMark(
    val book: String,
    val chapter: Int,
    val frac: Float,
    val title: String,
    val snippet: String,
    val at: Long = 0L
)

object Marks {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun keyOf(book: String) = "marks:$book"

    fun list(book: String): List<BookMark> {
        val raw = Prefs.get(keyOf(book), "")
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<BookMark>>(raw) }.getOrDefault(emptyList())
            .sortedByDescending { it.at }
    }

    fun count(book: String): Int = list(book).size

    fun all(): List<BookMark> = Library.books().flatMap { list(it.id) }.sortedByDescending { it.at }

    private fun save(book: String, list: List<BookMark>) {
        Prefs.put(keyOf(book), json.encodeToString(list))
        AppLog.i("mark", "书签 ${book.takeLast(8)} 共 ${list.size} 条")
    }

    /** 同一章同一处不重复加，返回 true 表示真的加上了 */
    fun add(m: BookMark): Boolean {
        val cur = list(m.book)
        if (cur.any { it.chapter == m.chapter && abs(it.frac - m.frac) < 0.03f }) return false
        save(m.book, cur + m.copy(at = if (m.at > 0) m.at else nowMillis()))
        return true
    }

    fun remove(book: String, chapter: Int, frac: Float) {
        save(book, list(book).filterNot { it.chapter == chapter && abs(it.frac - frac) < 0.03f })
    }

    fun clear(book: String) = save(book, emptyList())

    /** 全部书一共多少条书签 */
    fun total(): Int = Library.books().sumOf { count(it.id) }

    /** 一键清空所有书签（不分书） */
    fun clearAll() {
        Library.books().forEach { save(it.id, emptyList()) }
        AppLog.i("mark", "清空全部书签")
    }
}

// ─────────────────────── 笔记 ───────────────────────

/** 一条笔记：挂在一章的某一行上，正文是用户自己写的字 */
@Serializable
data class BookNote(
    val book: String,
    val chapter: Int,
    val line: Int,
    val snippet: String,
    val text: String,
    val at: Long = 0L
)

object Notes {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun keyOf(book: String) = "notes:$book"

    fun list(book: String): List<BookNote> {
        val raw = Prefs.get(keyOf(book), "")
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<BookNote>>(raw) }.getOrDefault(emptyList())
            .sortedByDescending { it.at }
    }

    fun count(book: String): Int = list(book).size

    fun of(book: String, chapter: Int, line: Int): BookNote? =
        list(book).firstOrNull { it.chapter == chapter && it.line == line }

    /** 同一行只留一条：再写就是改 */
    fun save(n: BookNote) {
        val cur = list(n.book).filterNot { it.chapter == n.chapter && it.line == n.line }
        val s = json.encodeToString(cur + n.copy(at = if (n.at > 0) n.at else nowMillis()))
        Prefs.put(keyOf(n.book), s)
        AppLog.i("note", "笔记 ${n.book.takeLast(8)} 共 ${cur.size + 1} 条")
    }

    fun remove(book: String, chapter: Int, line: Int) {
        Prefs.put(keyOf(book), json.encodeToString(list(book).filterNot { it.chapter == chapter && it.line == line }))
    }

    /** 全部书一共多少条笔记 */
    fun total(): Int = Library.books().sumOf { count(it.id) }

    /** 一键清空所有笔记（不分书） */
    fun clearAll() {
        Library.books().forEach { Prefs.put(keyOf(it.id), "") }
        AppLog.i("note", "清空全部笔记")
    }
}

/** 写笔记：长按那一行的「笔记」进来，已有笔记就带出来接着改 */
@Composable
fun NoteEditDialog(
    paper: Color, ink: Color, accent: Color,
    bookId: String, chapter: Int, line: Int, snippet: String,
    onSaved: () -> Unit, onDismiss: () -> Unit
) {
    val old = remember(bookId, chapter, line) { Notes.of(bookId, chapter, line) }
    var text by remember { mutableStateOf(old?.text ?: "") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = true)) {
        DialogNoDim()
        Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(
                    if (old == null) "写笔记" else "改笔记",
                    fontFamily = FontFamily.Serif, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, color = ink
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    snippet.trim().take(48), fontSize = 11.sp, color = ink.copy(alpha = 0.55f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = ink),
                    placeholder = { Text("这一句想记下什么", fontSize = 13.sp, color = ink.copy(alpha = 0.4f)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (old != null) {
                        Text(
                            "删除", fontSize = 13.sp, color = ink.copy(alpha = 0.5f),
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null
                            ) {
                                Notes.remove(bookId, chapter, line)
                                onSaved()
                            }.padding(end = 18.dp, top = 6.dp, bottom = 6.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "取消", fontSize = 13.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onDismiss() }.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    Text(
                        "保存", fontSize = 13.sp, color = accent,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            if (text.isNotBlank()) {
                                Notes.save(
                                    BookNote(
                                        book = bookId, chapter = chapter, line = line,
                                        snippet = snippet.trim().take(60), text = text.trim()
                                    )
                                )
                            }
                            onSaved()
                        }.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
// ─────────────────────── 全书搜索 ───────────────────────

/** 一条搜索结果：章号、章内位置比例、命中的那点上下文 */
data class BookHit(
    val chapter: Int,
    val title: String,
    val frac: Float,
    val snippet: String
)

/**
 * 全书搜关键词：按章读出来扫一遍（本地书正文本来就在一个 body.txt 里，
 * 逐章 substring 很便宜；电脑书要一章一章拉网络，这里先只支持本机书）。
 */
suspend fun searchBook(bookId: String, q: String, limit: Int = 60): List<BookHit> = withContext(Dispatchers.IO) {
    val query = q.trim()
    if (query.isEmpty()) return@withContext emptyList()
    val kind = Library.book(bookId)?.kind ?: return@withContext emptyList()
    if (kind != "local") return@withContext emptyList()
    val chapters = Library.chapters(bookId)
    if (chapters.isEmpty()) return@withContext emptyList()
    val out = ArrayList<BookHit>()
    for (i in chapters.indices) {
        if (out.size >= limit) break
        val ch = Library.chapter(bookId, i) ?: continue
        val body = ch.body
        if (body.isEmpty()) continue
        var from = 0
        var inChapter = 0
        while (out.size < limit && inChapter < 4) {
            val at = body.indexOf(query, from, ignoreCase = true)
            if (at < 0) break
            val s = (at - 14).coerceAtLeast(0)
            val e = (at + query.length + 26).coerceAtMost(body.length)
            val snip = body.substring(s, e).replace('\n', ' ').replace("\r", "").trim()
            out += BookHit(
                chapter = i,
                title = ch.title,
                frac = (at.toFloat() / body.length).coerceIn(0f, 1f),
                snippet = snip
            )
            inChapter++
            from = at + query.length
        }
    }
    AppLog.i("search", "搜「$query」命中 ${out.size} 条 / 共 ${chapters.size} 章")
    out
}

// ─────────────────────── 书签列表弹窗 ───────────────────────

@Composable
fun BookmarkDialog(
    bookId: String,
    paper: Color,
    ink: Color,
    accent: Color,
    onJump: (BookMark) -> Unit,
    onDismiss: () -> Unit,
    chapters: List<ChapterInfo> = emptyList()
) {
    var tab by remember(bookId) { mutableStateOf(0) }
    var list by remember(bookId) { mutableStateOf(Marks.list(bookId)) }
    var hls by remember(bookId) { mutableStateOf(Regu.highlightsOf(bookId)) }
    var notes by remember(bookId) { mutableStateOf(Notes.list(bookId)) }
    val tags = remember(Regu.hlVersion) { Regu.tags() }
    val titles = remember(chapters) { chapters.map { it.title } }
    // 跟「阅读界面」「目录」用同一套弹层骨架（贴底、把手、点空白关、让开手势条）
    MdSheet(onDismiss = onDismiss, surface = paper) {
                // 两个页签：书签 / 划线（划线是长按正文打了标签的那些行）
                Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    @Composable fun tabText(name: String, n: Int, idx: Int) {
                        Text(
                            "$name $n",
                            fontFamily = FontFamily.Serif, fontSize = 16.sp,
                            fontWeight = if (tab == idx) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (tab == idx) accent else ink.copy(alpha = 0.45f),
                            modifier = Modifier.clickable { tab = idx }.padding(end = 22.dp, top = 2.dp, bottom = 2.dp)
                        )
                    }
                    tabText("书签", list.size, 0)
                    tabText("划线", hls.size, 1)
                    tabText("笔记", notes.size, 2)
                }
                Box(Modifier.height(1.dp).fillMaxWidth().background(ink.copy(alpha = 0.10f)))
                if (tab == 0) {
                    if (list.isEmpty()) {
                        Text("还没有书签。阅读页顶上那枚书签图标，点一下就把当前位置记下来。",
                            fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                            modifier = Modifier.padding(24.dp))
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                            items(list.size) { i ->
                                val m = list[i]
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        Modifier.weight(1f).thresholdTap { onDismiss(); onJump(m) }
                                    ) {
                                        Text(
                                            m.title.ifBlank { "第 ${m.chapter + 1} 章" },
                                            fontSize = 13.sp, fontFamily = FontFamily.Serif,
                                            color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            "${(m.frac * 100).roundToInt()}% · ${m.snippet}",
                                            fontSize = 10.sp, color = ink.copy(alpha = 0.5f),
                                            maxLines = 2, overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        "删", fontSize = 11.sp, color = accent.copy(alpha = 0.85f),
                                        modifier = Modifier.clickable {
                                            Marks.remove(m.book, m.chapter, m.frac)
                                            list = Marks.list(bookId)
                                            AppLog.i("mark", "删书签 ch=${m.chapter}")
                                        }.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.06f)))
                            }
                        }
                    }
                } else if (tab == 1) {
                    if (hls.isEmpty()) {
                        Text("还没有划线。在正文里长按一行，选一种标签就记下了。",
                            fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                            modifier = Modifier.padding(24.dp))
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                            items(hls.size) { i ->
                                val h = hls[i]
                                val tg = tags.getOrNull(h.tagIndex)
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(8.dp).background(
                                            Color(tg?.argb ?: 0xFFC8462F.toInt()), RoundedCornerShape(999.dp)
                                        )
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            titles.getOrElse(h.chapter) { "第 ${h.chapter + 1} 章" },
                                            fontSize = 13.sp, fontFamily = FontFamily.Serif,
                                            color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            (tg?.name ?: "划线") + " · 第 ${h.line + 1} 行" +
                                                if (h.snippet.isBlank()) "" else " · ${h.snippet}",
                                            fontSize = 10.sp, color = ink.copy(alpha = 0.5f),
                                            maxLines = 2, overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        "删", fontSize = 11.sp, color = accent.copy(alpha = 0.85f),
                                        modifier = Modifier.clickable {
                                            Regu.setHighlight(bookId, h.chapter, h.line, null)
                                            hls = Regu.highlightsOf(bookId)
                                            AppLog.i("mark", "删划线 ch=${h.chapter} 行 ${h.line}")
                                        }.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.06f)))
                            }
                        }
                    }
                } else {
                    if (notes.isEmpty()) {
                        Text("还没有笔记。长按正文那一行，点「笔记」写几句就存这儿了。",
                            fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                            modifier = Modifier.padding(24.dp))
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                            items(notes.size) { i ->
                                val n = notes[i]
                                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            titles.getOrElse(n.chapter) { "第 ${n.chapter + 1} 章" } + " · 第 ${n.line + 1} 行",
                                            fontSize = 12.sp, color = ink.copy(alpha = 0.75f),
                                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "删", fontSize = 11.sp, color = accent.copy(alpha = 0.85f),
                                            modifier = Modifier.clickable {
                                                Notes.remove(bookId, n.chapter, n.line)
                                                notes = Notes.list(bookId)
                                                AppLog.i("note", "删笔记 ch=${n.chapter} 行 ${n.line}")
                                            }.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (n.snippet.isNotBlank()) {
                                        Text(
                                            n.snippet, fontSize = 10.sp, color = ink.copy(alpha = 0.45f),
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                    }
                                    Text(
                                        n.text, fontSize = 13.sp, fontFamily = FontFamily.Serif,
                                        color = ink.copy(alpha = 0.9f), maxLines = 4, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.06f)))
                            }
                        }
                    }
        }
    }
}

// ─────────────────────── 全书搜索弹窗 ───────────────────────

@Composable
fun SearchDialog(
    bookId: String,
    paper: Color,
    ink: Color,
    accent: Color,
    onJump: (BookHit) -> Unit,
    onDismiss: () -> Unit,
    // 从长按正文「搜索」进来时带一个初值，不用手打
    initial: String = ""
) {
    var q by remember { mutableStateOf(initial) }
    var hits by remember { mutableStateOf<List<BookHit>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val isLocal = remember(bookId) { (Library.book(bookId)?.kind ?: "") == "local" }

    LaunchedEffect(q) {
        if (q.trim().length < 2) { hits = emptyList(); done = false; return@LaunchedEffect }
        delay(350)
        busy = true
        val r = runCatching { searchBook(bookId, q) }.getOrDefault(emptyList())
        hits = r
        busy = false
        done = true
    }

    MdSheet(onDismiss = onDismiss, surface = paper) {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    Text("搜这本书", fontFamily = FontFamily.Serif, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold, color = ink)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = q, onValueChange = { q = it },
                        singleLine = true,
                        placeholder = { Text("输入至少两个字", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (!isLocal) "电脑上的书要一章一章下载，暂时只能搜本机导入的书"
                        else if (busy) "正在全书扫描…"
                        else if (done) "命中 ${hits.size} 条"
                        else "整本书正文一起搜，命中处会标出前后文",
                        fontSize = 10.sp, color = ink.copy(alpha = 0.5f)
                    )
                }
                Box(Modifier.height(1.dp).fillMaxWidth().background(ink.copy(alpha = 0.10f)))
                if (busy) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 1.6.dp, color = accent)
                        Spacer(Modifier.width(8.dp))
                        Text("扫描中…", fontSize = 11.sp, color = ink.copy(alpha = 0.55f))
                    }
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(hits.size) { i ->
                        val h = hits[i]
                        Column(
                            Modifier.fillMaxWidth().thresholdTap { onDismiss(); onJump(h) }
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            Text(
                                h.title.ifBlank { "第 ${h.chapter + 1} 章" },
                                fontSize = 12.sp, fontFamily = FontFamily.Serif,
                                color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(h.snippet, fontSize = 11.sp, color = ink.copy(alpha = 0.72f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.06f)))
                    }
                }
    }
}


// ─────────────────────── 长按：划线 / 查词 ───────────────────────

/**
 * 把一行拆成能交给系统词典的词候选：按空白和中西标点切开，2~8 字的段优先；
 * 整行都切不出来时退回前四个字，至少让「查词」有东西可查。
 */
fun wordCandidates(line: String, limit: Int = 8): List<String> {
    val t = line.trim()
    if (t.isEmpty()) return emptyList()
    val segs = t.split(Regex("""[\s\u3000“”‘’"'(),.;:!?，。、；：！？…—·（）【】《》「」『』]+"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val out = LinkedHashSet<String>()
    // 先用词表里真有的词（那才是这本词典认的），再补相邻两字的候选，最后才轮到整句
    val dict = Regu.words().map { it.word }.filter { it.isNotEmpty() }
    dict.filter { w -> t.contains(w) }.sortedByDescending { it.length }.forEach { out += it }
    // 中文没有分词器，按相邻两个字滑一遍最接近「词」：断桥 / 桥边 / 看着 / 一盏 / 盏灯
    segs.forEach { s ->
        if (s.length <= 3) out += s
        else for (i in 0 until s.length - 1) out += s.substring(i, i + 2)
    }
    out += t.take(24)
    if (out.isEmpty()) out += t.take(4)
    return out.toList().take(if (limit > 0) limit else 8)
}

/** 小药丸：一部分是颜色点（划线标签），一部分是纯字（样式、粗细） */
@Composable
private fun SheetChip(
    label: String,
    selected: Boolean,
    ink: Color,
    tone: Color,
    dot: Color? = null,
    onTap: () -> Unit
) {
    Row(
        Modifier
            .padding(end = 8.dp, bottom = 8.dp)
            .background(
                if (selected) tone.copy(alpha = 0.14f) else ink.copy(alpha = 0.05f),
                RoundedCornerShape(10.dp)
            )
            .then(
                if (selected) Modifier.border(1.dp, tone.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) {
            Box(Modifier.size(9.dp).background(dot, RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label, fontSize = 12.5.sp, maxLines = 1, softWrap = false,
            color = if (selected) tone else ink.copy(alpha = 0.78f),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/**
 * 划线设置：长按选中 → 更多 → 划线。
 * 上半是本条的颜色（点一下当场划上），下半是全局样式与粗细（改完所有划线跟着变）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HighlightSheet(
    paper: Color, ink: Color, accent: Color,
    snippet: String,
    tagIndex: Int?,
    markStyle: String,
    markWeight: Float,
    onStyle: (String) -> Unit,
    onWeight: (Float) -> Unit,
    onPick: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val tags = remember { Regu.tags() }
    val styleKeys = listOf("fill" to "底色", "solid" to "实线", "dash" to "虚线", "wave" to "波浪", "double" to "双线")
    // 划线面板画在阅读页上（不另开带遮罩的窗口）：点面板外面空白就收掉
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = paper, shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("划线", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold, color = ink)
                    Spacer(Modifier.weight(1f))
                    if (tagIndex != null) {
                        Text("清除", fontSize = 12.5.sp, color = ink.copy(alpha = 0.5f),
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null
                            ) { onPick(null) }.padding(horizontal = 4.dp, vertical = 4.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(snippet.trim(), fontSize = 11.5.sp, color = ink.copy(alpha = 0.55f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)

                Spacer(Modifier.height(12.dp))
                Text("颜色", fontSize = 11.sp, color = ink.copy(alpha = 0.42f))
                Spacer(Modifier.height(6.dp))
                FlowRow(Modifier.fillMaxWidth()) {
                    tags.forEachIndexed { i, tg ->
                        val c = Color(tg.argb)
                        SheetChip(tg.name, tagIndex == i, ink, c, dot = c) { onPick(i) }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text("样式", fontSize = 11.sp, color = ink.copy(alpha = 0.42f))
                Spacer(Modifier.height(6.dp))
                FlowRow(Modifier.fillMaxWidth()) {
                    styleKeys.forEach { (k, name) ->
                        SheetChip(name, markStyle == k, ink, accent) { onStyle(k) }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text("粗细", fontSize = 11.sp, color = ink.copy(alpha = 0.42f))
                Spacer(Modifier.height(6.dp))
                FlowRow(Modifier.fillMaxWidth()) {
                    listOf(1f to "细", 2f to "中", 3f to "粗").forEach { (v, name) ->
                        SheetChip(name, markWeight == v, ink, accent) { onWeight(v) }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.08f)))
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("取消", fontSize = 13.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onDismiss() }.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/**
 * 查词：长按选中 → 更多 → 查词。
 * 面板只负责把这一行切成几个词让人挑，真正的查询交给系统的词典/翻译（或网页词典）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordSheet(
    paper: Color, ink: Color, accent: Color,
    snippet: String,
    onLookup: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cands = remember(snippet) { wordCandidates(snippet) }
    val own = remember(snippet) {
        val dict = Regu.words().associate { it.word to it.mean }
        cands.firstNotNullOfOrNull { w -> dict[w]?.let { w to it } }
    }
    // 查词面板同样画在阅读页上，点外面空白就收掉
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = paper, shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text("查词", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, color = ink)
                Spacer(Modifier.height(4.dp))
                Text(snippet.trim(), fontSize = 11.5.sp, color = ink.copy(alpha = 0.55f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (own != null) {
                    Spacer(Modifier.height(8.dp))
                    Text("${own.first}　${own.second}", fontSize = 12.sp, color = ink.copy(alpha = 0.8f),
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(12.dp))
                Text("选一个词", fontSize = 11.sp, color = ink.copy(alpha = 0.42f))
                Spacer(Modifier.height(6.dp))
                // 候选词一行放三个上下排，点哪个就把哪个交给系统词典
                FlowRow(Modifier.fillMaxWidth()) {
                    cands.forEach { w ->
                        SheetChip(w, false, ink, accent) { onLookup(w) }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.08f)))
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("取消", fontSize = 13.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onDismiss() }.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        }
    }
}








