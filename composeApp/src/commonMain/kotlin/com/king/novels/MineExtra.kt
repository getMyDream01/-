package com.king.novels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ────────────────────────────────────────────────────────────────
   「我的」四个分组里点进去的那些页：书签 / 阅读记录 / 替换净化 /
   TXT 目录规则 / 字典规则 / 标签规则。
   形制照参考项目：一张 16dp 圆角卡包一组行、行内标题 + 说明 + Chevron，
   右下角一枚圆形「＋」加条目，每行右端可删。都不是摆设：
   替换规则、目录规则会真的作用到阅读与导入，词表与标签会真的用在正文上。
   ──────────────────────────────────────────────────────────────── */

// ─────────────────────────── 通用小件 ───────────────────────────

/** 单行输入弹窗（正则、词条、标签名都走这个） */
@Composable
internal fun OneFieldDialog(
    title: String,
    hint: String,
    initial: String,
    onCancel: () -> Unit,
    onOk: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    MdDialogSurface {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
        Spacer(Modifier.height(10.dp))
        FieldBox(text, hint) { text = it }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            MdTonalButton("取消", onClick = onCancel)
            Spacer(Modifier.width(8.dp))
            MdPrimaryButton("保存", onClick = { if (text.isNotBlank()) onOk(text.trim()) })
        }
    }
}

/** 两个输入框的弹窗（替换规则：正则 → 替换为） */
@Composable
internal fun TwoFieldDialog(
    title: String,
    hintA: String,
    initA: String,
    hintB: String,
    initB: String,
    onCancel: () -> Unit,
    onOk: (String, String) -> Unit
) {
    var a by remember { mutableStateOf(initA) }
    var b by remember { mutableStateOf(initB) }
    MdDialogSurface {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
        Spacer(Modifier.height(10.dp))
        FieldBox(a, hintA) { a = it }
        Spacer(Modifier.height(8.dp))
        FieldBox(b, hintB) { b = it }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            MdTonalButton("取消", onClick = onCancel)
            Spacer(Modifier.width(8.dp))
            MdPrimaryButton("保存", onClick = { if (a.isNotBlank()) onOk(a.trim(), b) })
        }
    }
}

/** 卡内一格输入：白底、圆角、贴纸色的光标 */
@Composable
private fun FieldBox(value: String, hint: String, onChange: (String) -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Jin.paper)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) Text(hint, fontSize = 13.sp, color = Jin.inkFaint)
        BasicTextField(
            value = value, onValueChange = onChange,
            textStyle = TextStyle(fontSize = 14.sp, color = Jin.ink),
            cursorBrush = SolidColor(Jin.ember),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 行尾那枚「×」：删掉这一条 */
@Composable
private fun DeleteDot(onClick: () -> Unit) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(Jin.paper)
            .clickable(interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource(), indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.Close, contentDescription = "删除", tint = Jin.inkSoft, modifier = Modifier.size(15.dp)) }
}

/** 组尾那枚圆形「＋」：加一条 */
@Composable
private fun AddCircle(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(Jin.ember.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Add, contentDescription = null, tint = Jin.ember, modifier = Modifier.size(16.dp)) }
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 14.sp, color = Jin.ember, fontWeight = FontWeight.Medium)
    }
}

private fun fmtSec(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return when {
        sec <= 0 -> "0 分钟"
        h > 0 -> "${h} 小时 ${m} 分"
        else -> "$m 分钟"
    }
}

private fun ago(ms: Long): String {
    if (ms <= 0L) return ""
    val d = (nowMillis() - ms) / 1000L
    return when {
        d < 60 -> "刚刚"
        d < 3600 -> "${d / 60} 分钟前"
        d < 86400 -> "${d / 3600} 小时前"
        d < 86400L * 30 -> "${d / 86400} 天前"
        else -> "${d / 86400L / 30} 个月前"
    }
}

// ─────────────────────────── 书签 ───────────────────────────

/** 书签：按书分组，点一条直接回到那一章，点右端的 × 删掉；顶上一行能把全部标注一次清干净 */
@Composable
fun MineBookmarksBody(onOpen: (String, Int) -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
    var clearAsk by remember { mutableStateOf(false) }
    val all = remember(tick) { Marks.all() }
    val hl = remember(tick) { Regu.highlightCount() }
    val nt = remember(tick) { Notes.total() }
    if (all.isEmpty() && hl == 0 && nt == 0) {
        MdEmpty("还没有书签。看书时顶栏右侧点「书签」就夹在这里")
        return
    }
    MdSection("标注") {
        MdItem(
            title = "清空全部标注",
            desc = "划线 $hl 条 · 书签 ${all.size} 条 · 笔记 $nt 条",
            value = "清空", chevron = false
        ) { clearAsk = true }
    }
    all.groupBy { it.book }.forEach { (bid, list) ->
        val name = Library.book(bid)?.let { cleanTitle(it.title) } ?: bid
        MdSection(name) {
            list.forEach { m ->
                MdItem(
                    title = m.title.ifBlank { "第 ${m.chapter + 1} 章" },
                    desc = "第 ${m.chapter + 1} 章 · ${ago(m.at)}" + if (m.snippet.isBlank()) "" else " · ${m.snippet.take(40)}",
                    trailing = {
                        DeleteDot {
                            Marks.remove(bid, m.chapter, m.frac)
                            AppLog.i("mark", "删掉书签 ${bid.takeLast(6)} 第 ${m.chapter + 1} 章")
                            tick++
                        }
                    }
                ) { onOpen(bid, m.chapter) }
            }
        }
    }
    if (clearAsk) {
        MdDialog(
            title = "清空全部标注？",
            onDismiss = { clearAsk = false },
            buttons = {
                MdTextButton("取消") { clearAsk = false }
                Spacer(Modifier.width(6.dp))
                MdFilledButton("清空") {
                    Marks.clearAll()
                    Notes.clearAll()
                    Regu.clearAllHighlights()
                    AppLog.i("mark", "清空全部标注：书签 ${all.size} / 划线 $hl / 笔记 $nt")
                    clearAsk = false
                    tick++
                }
            },
            content = {
                Text(
                    "划线、书签、笔记会一起清掉；读到第几页、阅读时长这些记录不动。",
                    fontSize = 12.sp, color = Jin.inkSoft
                )
            }
        )
    }
}

// ─────────────────────────── 阅读记录 ───────────────────────────

/** 阅读记录：最近在读（读到哪、什么时候读的）+ 本周 / 连续 / 累计 */
@Composable
fun MineHistoryBody() {
    val rows = remember {
        Library.books().mapNotNull { b -> Library.progress(b.id)?.let { b to it } }
            .sortedByDescending { it.second.updatedAt }
    }
    val totalSec = remember { Stats.allDays().values.sum() }
    if (rows.isEmpty() && totalSec <= 0L) {
        MdEmpty("还没有阅读记录。随便翻开一章，这里就会记下来")
        return
    }
    MdSection("最近在读") {
        rows.take(20).forEach { (b, p) ->
            MdItem(
                title = cleanTitle(b.title),
                desc = "第 ${p.chapter + 1} 章 · 读到 ${(p.percent * 100).toInt()}%",
                value = ago(p.updatedAt)
            ) { AppLog.i("mine", "阅读记录 → 回到《${cleanTitle(b.title)}》第 ${p.chapter + 1} 章") }
        }
        if (rows.isEmpty()) MdEmpty("还没有读到哪一章")
    }
    MdSection("时长") {
        MdItem("本周阅读", value = fmtSec(Stats.weekSeconds()), chevron = false)
        MdItem("连续阅读", value = "${Stats.streak()} 天", chevron = false)
        MdItem("累计时长", value = fmtSec(totalSec), chevron = false)
    }
}

// ─────────────────────────── 替换净化 ───────────────────────────

/** 替换净化：正则 → 替换为。启用的规则会在每章排版前跑一遍 */
@Composable
fun MineReplaceBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }   // -1 = 新建
    var sample by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf("") }
    val rules = remember(tick) { Regu.replaceRules() }

    MdSection("替换规则") {
        if (rules.isEmpty()) MdEmpty("还没有规则。下面「新增一条」里写个正则就能用")
        rules.forEachIndexed { i, r ->
            MdSwitchItem(
                title = r.regex,
                checked = r.on,
                desc = "→ ${if (r.repl.isBlank()) "（删掉）" else r.repl}"
            ) { on ->
                val list = Regu.replaceRules().toMutableList()
                list[i] = list[i].copy(on = on)
                Regu.saveReplaceRules(list)
                AppLog.i("rule", "替换规则 ${if (on) "启用" else "停用"} ${r.regex}")
                tick++
            }
            Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.CenterEnd) {
                Row {
                    Text(
                        "改", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable { editing = i }.padding(8.dp)
                    )
                    DeleteDot {
                        val list = Regu.replaceRules().toMutableList()
                        if (i in list.indices) list.removeAt(i)
                        Regu.saveReplaceRules(list)
                        AppLog.i("rule", "删掉替换规则 ${r.regex}")
                        tick++
                    }
                }
            }
        }
        AddCircle("新增一条") { editing = -1 }
    }

    MdSection("试一下") {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            FieldBox(sample, "贴一小段正文，看看启用的规则跑完变成什么样") { sample = it }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
            MdSmallPlainButton(Icons.Default.Check, "跑一遍") {
                preview = Regu.purify(sample)
                AppLog.i("rule", "试跑替换 入 ${sample.length} 字 → 出 ${preview.length} 字")
            }
        }
        if (preview.isNotEmpty()) {
            Text(
                preview, fontSize = 13.sp, color = Jin.ink,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }

    when (val e = editing) {
        null -> {}
        -1 -> TwoFieldDialog(
            "新增替换规则", "正则，例如 本章未完，请点击下一页", "",
            "替换为，留空就是删掉", "",
            onCancel = { editing = null }
        ) { a, b ->
            Regu.saveReplaceRules(Regu.replaceRules() + Regu.ReRule(a, b, true))
            AppLog.i("rule", "新增替换规则 $a → $b")
            editing = null; tick++
        }
        else -> {
            val r = rules.getOrNull(e)
            if (r == null) editing = null else TwoFieldDialog(
                "改替换规则", "正则", r.regex, "替换为，留空就是删掉", r.repl,
                onCancel = { editing = null }
            ) { a, b ->
                val list = Regu.replaceRules().toMutableList()
                if (e in list.indices) list[e] = list[e].copy(regex = a, repl = b)
                Regu.saveReplaceRules(list)
                AppLog.i("rule", "改替换规则 $a → $b")
                editing = null; tick++
            }
        }
    }
}

// ─────────────────────────── TXT 目录规则 ───────────────────────────

/** TXT 目录规则：一条正则算一行标题，导入 TXT 切章时先认这些 */
@Composable
fun MineTocBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var sample by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    val rules = remember(tick) { Regu.tocRules() }

    MdSection("章节标题正则") {
        if (rules.isEmpty()) MdEmpty("还没有规则，现在用的是内置的「第X章」那几条")
        rules.forEachIndexed { i, r ->
            MdItem(title = r, chevron = false)
            Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.CenterEnd) {
                Row {
                    Text(
                        "改", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable { editing = i }.padding(8.dp)
                    )
                    DeleteDot {
                        val list = Regu.tocRules().toMutableList()
                        if (i in list.indices) list.removeAt(i)
                        Regu.saveTocRules(list)
                        AppLog.i("toc", "删掉目录规则 $r")
                        tick++
                    }
                }
            }
        }
        AddCircle("新增一条") { editing = -1 }
    }

    MdSection("试一下") {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            FieldBox(sample, "贴几行目录，规则认得出来的算一章") { sample = it }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
            MdSmallPlainButton(Icons.Default.Check, "数一数") {
                val n = Regu.countHeads(sample)
                result = if (n == 0) "一行都没认出来，规则再放宽一点" else "认出 $n 个章节标题"
                AppLog.i("toc", "试跑目录规则 认出 $n 个标题")
            }
        }
        if (result.isNotEmpty()) {
            Text(result, fontSize = 13.sp, color = Jin.ink, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }

    when (val e = editing) {
        null -> {}
        -1 -> OneFieldDialog("新增目录规则", "正则，例如 ^第[0-9零一二三四五六七八九十百]+章.*$", "", onCancel = { editing = null }) { a ->
            Regu.saveTocRules(Regu.tocRules() + a)
            AppLog.i("toc", "新增目录规则 $a")
            editing = null; tick++
        }
        else -> OneFieldDialog("改目录规则", "正则", rules.getOrNull(e).orEmpty(), onCancel = { editing = null }) { a ->
            val list = Regu.tocRules().toMutableList()
            if (e in list.indices) list[e] = a
            Regu.saveTocRules(list)
            AppLog.i("toc", "改目录规则 $a")
            editing = null; tick++
        }
    }
}

// ─────────────────────────── 字典规则 ───────────────────────────

/** 字典规则：自建词表。阅读时长按取到的词来查，词表里有的才给释义 */
@Composable
fun MineDictBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    val words = remember(tick) { Regu.words() }

    MdSection("词条 ${words.size} 条") {
        if (words.isEmpty()) MdEmpty("还没有词条。加几条人名、地名、功法名，长按正文就能查")
        words.forEachIndexed { i, w ->
            MdItem(title = w.word, desc = w.mean, chevron = false)
            Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.CenterEnd) {
                Row {
                    Text(
                        "改", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable { editing = i }.padding(8.dp)
                    )
                    DeleteDot {
                        val list = Regu.words().toMutableList()
                        if (i in list.indices) list.removeAt(i)
                        Regu.saveWords(list)
                        AppLog.i("dict", "删掉词条 ${w.word}")
                        tick++
                    }
                }
            }
        }
        AddCircle("新增词条") { editing = -1 }
    }

    MdSection("怎么用") {
        MdItem("长按正文取词", desc = "在阅读页长按一行，取到词表里的词就弹释义", chevron = false)
        MdItem("认词顺序", desc = "从四字往下找，命中最长的那个", chevron = false)
    }

    when (val e = editing) {
        null -> {}
        -1 -> TwoFieldDialog("新增词条", "词", "", "释义", "", onCancel = { editing = null }) { a, b ->
            Regu.saveWords(Regu.words() + Regu.Word(a, b))
            AppLog.i("dict", "新增词条 $a")
            editing = null; tick++
        }
        else -> {
            val w = words.getOrNull(e)
            if (w == null) editing = null else TwoFieldDialog(
                "改词条", "词", w.word, "释义", w.mean, onCancel = { editing = null }
            ) { a, b ->
                val list = Regu.words().toMutableList()
                if (e in list.indices) list[e] = Regu.Word(a, b)
                Regu.saveWords(list)
                AppLog.i("dict", "改词条 $a")
                editing = null; tick++
            }
        }
    }
}

// ─────────────────────────── 标签规则 ───────────────────────────

private val tagPalette = listOf(
    "朱砂" to 0xFFC8462F.toInt(),
    "青蓝" to 0xFF2F6FA8.toInt(),
    "藤紫" to 0xFF7A5EA8.toInt(),
    "金" to 0xFFB8860B.toInt(),
    "竹青" to 0xFF3E7A5E.toInt(),
    "墨" to 0xFF3A3A38.toInt()
)

/** 标签规则：划线用哪几种颜色。改完回阅读页长按划线就按这里的颜色来 */
@Composable
fun MineTagsBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var pickColor by remember { mutableStateOf(0) }
    var nameDraft by remember { mutableStateOf("") }
    val tags = remember(tick) { Regu.tags() }

    MdSection("标签 ${tags.size} 个") {
        tags.forEachIndexed { i, t ->
            MdItem(
                title = t.name,
                desc = "选中后在正文该行铺一层它的底色",
                icon = null,
                trailing = {
                    Box(
                        Modifier.size(18.dp).clip(CircleShape).background(Color(t.argb))
                    )
                    Spacer(Modifier.width(6.dp))
                },
                onClick = null
            )
            Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.CenterEnd) {
                Row {
                    Text(
                        "改", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable {
                            nameDraft = t.name
                            pickColor = tagPalette.indexOfFirst { it.second == t.argb }.coerceAtLeast(0)
                            editing = i
                        }.padding(8.dp)
                    )
                    DeleteDot {
                        val list = Regu.tags().toMutableList()
                        if (i in list.indices) list.removeAt(i)
                        Regu.saveTags(list)
                        AppLog.i("tag", "删掉标签 ${t.name}")
                        tick++
                    }
                }
            }
        }
        AddCircle("新增标签") {
            nameDraft = ""
            pickColor = 0
            editing = -1
        }
    }

    MdSection("怎么用") {
        MdItem("长按正文划线", desc = "长按某一行，选一个标签，这一行就带上颜色", chevron = false)
        MdItem("再点一次取消", desc = "同一行再划一次就是取消", chevron = false)
    }

    if (editing != null) {
        MdDialogSurface {
            Text(if (editing == -1) "新增标签" else "改标签", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
            Spacer(Modifier.height(10.dp))
            FieldBox(nameDraft, "标签名，例如 重点") { nameDraft = it }
            Spacer(Modifier.height(12.dp))
            Text("颜色", fontSize = 12.sp, color = Jin.inkSoft)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                tagPalette.forEachIndexed { i, (n, c) ->
                    MdColorDot(Color(c), n, i == pickColor) { pickColor = i }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                MdTonalButton("取消", onClick = { editing = null })
                Spacer(Modifier.width(8.dp))
                MdPrimaryButton("保存", onClick = {
                    val name = nameDraft.trim().ifBlank { tagPalette[pickColor].first }
                    val argb = tagPalette[pickColor].second
                    val list = Regu.tags().toMutableList()
                    val e = editing
                    if (e == -1) list.add(Regu.Tag(name, argb))
                    else if (e != null && e in list.indices) list[e] = Regu.Tag(name, argb)
                    Regu.saveTags(list)
                    AppLog.i("tag", "保存标签 $name")
                    editing = null; tick++
                })
            }
        }
    }
}
