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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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

/** 规则导入弹窗：粘贴 / 选本地文件 / 在线网址拉取 Legado / Lumi 规则 JSON，导入后展示条数 */
@Composable
private fun ImportRuleDialog(
    title: String,
    onCancel: () -> Unit,
    onImport: (json: String) -> Regu.RuleImportResult
) {
    var text by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pickedName by remember { mutableStateOf("") }
    var fetching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    MdDialogSurface {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
        Spacer(Modifier.height(10.dp))
        // 在线网址拉取行
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(Jin.paper).padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (url.isEmpty()) {
                    Text("在线规则 JSON 网址 https://…", fontSize = 13.sp, color = Jin.inkFaint)
                }
                BasicTextField(
                    value = url, onValueChange = { url = it; note = "" },
                    textStyle = TextStyle(fontSize = 13.sp, color = Jin.ink),
                    cursorBrush = SolidColor(Jin.ember),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(8.dp))
            MdTonalButton(
                if (fetching) "拉取中" else "拉取",
                enabled = url.isNotBlank() && !fetching
            ) {
                scope.launch {
                    fetching = true
                    note = "正在拉取…"
                    val t = Regu.fetchRuleText(url)
                    fetching = false
                    if (t != null) {
                        text = t
                        pickedName = ""
                        note = "已从网址拉取，可核对后导入"
                    } else {
                        note = "网址拉取失败，检查网络或链接"
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 180.dp)
                .clip(RoundedCornerShape(12.dp)).background(Jin.paper).padding(12.dp)
        ) {
            if (text.isEmpty()) {
                Text("粘贴 Legado / Lumi 规则 JSON，或从本地选 .json/.txt 文件", fontSize = 13.sp, color = Jin.inkFaint)
            }
            BasicTextField(
                value = text, onValueChange = { text = it; note = ""; pickedName = "" },
                textStyle = TextStyle(fontSize = 13.sp, color = Jin.ink),
                cursorBrush = SolidColor(Jin.ember),
                singleLine = false,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (pickedName.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("已读取：$pickedName", fontSize = 12.sp, color = Jin.inkSoft)
        }
        if (note.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(note, fontSize = 13.sp, color = Jin.ember)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            MdTonalButton("选文件") {
                pickTextFile { t ->
                    if (t != null) {
                        text = t.text
                        pickedName = t.fileName
                        note = ""
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            MdTonalButton("取消", onClick = onCancel)
            Spacer(Modifier.width(8.dp))
            MdPrimaryButton("导入", enabled = text.isNotBlank()) {
                val r = onImport(text.trim())
                note = if (r.added == 0 && r.updated == 0 && r.skipped == 0) {
                    "没解析到有效规则，检查 JSON 格式"
                } else {
                    "新增 ${r.added} · 更新 ${r.updated} · 跳过 ${r.skipped}"
                }
            }
        }
    }
}

/** 目录规则弹窗：名称 + 章节正则 + 分卷正则 + 示例；取消 / 重置 / 保存 */
@Composable
internal fun TocRuleDialog(
    title: String,
    initName: String,
    initRule: String,
    initVolume: String,
    initExample: String,
    onCancel: () -> Unit,
    onOk: (name: String, rule: String, volume: String, example: String) -> Unit
) {
    var name by remember { mutableStateOf(initName) }
    var rule by remember { mutableStateOf(initRule) }
    var volume by remember { mutableStateOf(initVolume) }
    var example by remember { mutableStateOf(initExample) }
    val canSave = name.isNotBlank() && rule.isNotBlank()
    MdDialogSurface {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
        Spacer(Modifier.height(10.dp))
        FieldBox(name, "名称（如：第X章）") { name = it }
        Spacer(Modifier.height(8.dp))
        FieldBox(rule, "章节正则，例如 ^第[0-9零一二三四五六七八九十百]+章.*$") { rule = it }
        Spacer(Modifier.height(8.dp))
        FieldBox(volume, "分卷正则（可留空）") { volume = it }
        Spacer(Modifier.height(8.dp))
        FieldBox(example, "示例标题行（可留空）", multiline = true) { example = it }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            MdTonalButton("取消", onClick = onCancel)
            Spacer(Modifier.width(8.dp))
            MdOutlinedButton("重置", onClick = {
                name = initName; rule = initRule; volume = initVolume; example = initExample
            })
            Spacer(Modifier.width(8.dp))
            MdPrimaryButton("保存", enabled = canSave) {
                onOk(name.trim(), rule.trim(), volume.trim(), example.trim())
            }
        }
    }
}

/** 卡内一格输入：白底、圆角、贴纸色的光标；multiline 时允许多行 */
@Composable
private fun FieldBox(
    value: String,
    hint: String,
    multiline: Boolean = false,
    onChange: (String) -> Unit
) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Jin.paper)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) Text(hint, fontSize = 13.sp, color = Jin.inkFaint)
        BasicTextField(
            value = value, onValueChange = onChange,
            textStyle = TextStyle(fontSize = 14.sp, color = Jin.ink),
            cursorBrush = SolidColor(Jin.ember),
            singleLine = !multiline,
            maxLines = if (multiline) 4 else 1,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var v = bytes.toDouble()
    var u = 0
    while (v >= 1024 && u < units.lastIndex) { v /= 1024; u++ }
    return String.format("%.1f %s", v, units[u])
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

/** 替换净化：选中文字 → 替换为（空＝删掉）。启用的规则会在每章排版前跑一遍 */
@Composable
fun MineReplaceBody() {
    var tick by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Int?>(null) }
    var importOpen by remember { mutableStateOf(false) }
    val all = remember(tick) { Regu.replaceRules() }
    val bookNames = remember(tick) { Library.books().associate { it.id to it.title } }
    val q = query.trim()
    val shown = remember(all, q) {
        val mapped = all.mapIndexed { idx, r -> idx to r }
        if (q.isBlank()) mapped else mapped.filter { (_, r) ->
            r.regex.contains(q, true) || r.repl.contains(q, true)
        }
    }

    MdSection("替换净化") {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            FieldBox(query, "搜索要净化的文字") { query = it }
        }
        if (shown.isEmpty()) {
            MdEmpty(if (q.isBlank()) "还没有净化规则；阅读时长按正文选中文字即可添加" else "没有匹配「$q」的规则")
        }
        shown.forEach { (idx, r) ->
            val scope = if (r.bookId.isBlank()) "全局" else bookNames[r.bookId] ?: "已移除的书"
            ReplaceRuleRow(
                rule = r,
                scope = scope,
                isFirst = idx == 0,
                isLast = idx == all.lastIndex,
                onToggle = { on ->
                    val list = Regu.replaceRules().toMutableList()
                    if (idx in list.indices) list[idx] = list[idx].copy(on = on)
                    Regu.saveReplaceRules(list)
                    AppLog.i("rule", "替换规则 ${if (on) "启用" else "停用"} ${r.regex}")
                    tick++
                },
                onEdit = { editing = idx },
                onMoveTop = {
                    val list = Regu.replaceRules().toMutableList()
                    if (idx in list.indices) {
                        val item = list.removeAt(idx)
                        list.add(0, item)
                        Regu.saveReplaceRules(list)
                        tick++
                    }
                },
                onMoveBottom = {
                    val list = Regu.replaceRules().toMutableList()
                    if (idx in list.indices) {
                        val item = list.removeAt(idx)
                        list.add(item)
                        Regu.saveReplaceRules(list)
                        tick++
                    }
                },
                onDelete = {
                    val list = Regu.replaceRules().toMutableList()
                    if (idx in list.indices) list.removeAt(idx)
                    Regu.saveReplaceRules(list)
                    AppLog.i("rule", "删掉替换规则 ${r.regex}")
                    tick++
                }
            )
        }
        AddCircle("新增一条") { editing = -1 }
        AddCircle("导入规则 JSON") { importOpen = true }
    }

    when (val e = editing) {
        null -> {}
        -1 -> TwoFieldDialog(
            "新增净化规则", "要净化的文字", "", "替换为（留空即删掉）", "",
            onCancel = { editing = null }
        ) { find, repl ->
            val list = Regu.replaceRules().toMutableList()
            list += Regu.ReRule(find, repl.take(60), true, true, "")
            Regu.saveReplaceRules(list)
            AppLog.i("rule", "落字面量净化规则 $find")
            editing = null; tick++
        }
        else -> {
            val old = all.getOrNull(e)
            if (old == null) editing = null else TwoFieldDialog(
                "改净化规则", "要净化的文字", old.regex, "替换为（留空即删掉）", old.repl,
                onCancel = { editing = null }
            ) { find, repl ->
                val list = Regu.replaceRules().toMutableList()
                if (e in list.indices) list[e] = list[e].copy(regex = find, repl = repl.take(60))
                Regu.saveReplaceRules(list)
                AppLog.i("rule", "改净化规则 $find")
                editing = null; tick++
            }
        }
    }

    if (importOpen) {
        ImportRuleDialog(
            "导入净化规则",
            onCancel = { importOpen = false }
        ) { json ->
            val r = Regu.importReplaceRules(json)
            tick++
            r
        }
    }
}

/** 单条净化规则行：开关 + 编辑钮 + 三点菜单（置顶/置底/编辑/删除） */
@Composable
private fun ReplaceRuleRow(
    rule: Regu.ReRule,
    scope: String,
    isFirst: Boolean,
    isLast: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onMoveTop: () -> Unit,
    onMoveBottom: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val badge = if (rule.literal) "字面" else "正则"
    MdItem(
        title = rule.regex,
        desc = "→ ${if (rule.repl.isBlank()) "（删掉）" else rule.repl} · $scope",
        descMaxLines = 2,
        badge = badge,
        chevron = false,
        onClick = onEdit,
        trailing = {
            Switch(
                checked = rule.on,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Jin.white,
                    checkedTrackColor = Jin.ember,
                    uncheckedThumbColor = Color(0xFFD8D2C6),
                    uncheckedTrackColor = Jin.hairline.copy(alpha = 0.55f),
                    uncheckedBorderColor = Color.Transparent
                ),
                modifier = Modifier.scale(0.7f)
            )
            MdIconButton(Icons.Default.Edit, "编辑", onEdit)
            Box {
                MdIconButton(Icons.Default.MoreVert, "更多") { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("置顶", fontSize = 14.sp) },
                        enabled = !isFirst,
                        onClick = { menuOpen = false; onMoveTop() }
                    )
                    DropdownMenuItem(
                        text = { Text("置底", fontSize = 14.sp) },
                        enabled = !isLast,
                        onClick = { menuOpen = false; onMoveBottom() }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑", fontSize = 14.sp) },
                        onClick = { menuOpen = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("删除", fontSize = 14.sp, color = Jin.ember) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    )
}

// ─────────────────────────── TXT 目录规则 ───────────────────────────

/** 目录规则：一条正则算一行标题，导入 TXT/纯文本切章时先认这些；可单独开关 */
@Composable
fun MineTocBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var importOpen by remember { mutableStateOf(false) }
    var sample by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    val rules = remember(tick) { Regu.tocRules() }

    MdSection("章节标题正则") {
        if (rules.isEmpty()) MdEmpty("还没有规则，现在用的是内置的「第X章」那几条")
        rules.forEachIndexed { i, r ->
            TocRuleRow(
                rule = r,
                index = i,
                isFirst = i == 0,
                isLast = i == rules.lastIndex,
                onToggle = { v ->
                    val list = Regu.tocRules().toMutableList()
                    if (i in list.indices) list[i] = list[i].copy(enable = v)
                    Regu.saveTocRules(list)
                    AppLog.i("toc", "目录规则 ${r.name} ${if (v) "启用" else "停用"}")
                    tick++
                },
                onEdit = { editing = i },
                onMoveTop = {
                    val list = Regu.tocRules().toMutableList()
                    if (i in list.indices) {
                        val item = list.removeAt(i)
                        list.add(0, item)
                        Regu.saveTocRules(list)
                        tick++
                    }
                },
                onMoveBottom = {
                    val list = Regu.tocRules().toMutableList()
                    if (i in list.indices) {
                        val item = list.removeAt(i)
                        list.add(item)
                        Regu.saveTocRules(list)
                        tick++
                    }
                },
                onDelete = {
                    val list = Regu.tocRules().toMutableList()
                    if (i in list.indices) list.removeAt(i)
                    Regu.saveTocRules(list)
                    AppLog.i("toc", "删掉目录规则 ${r.name}")
                    tick++
                }
            )
        }
        AddCircle("新增一条") { editing = -1 }
        AddCircle("导入规则 JSON") { importOpen = true }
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
        -1 -> TocRuleDialog(
            "新增目录规则", "", "", "", "",
            onCancel = { editing = null }
        ) { name, rule, volume, example ->
            Regu.saveTocRules(Regu.tocRules() + Regu.TocRule(name.ifBlank { "规则" }, rule, true, volume, example))
            AppLog.i("toc", "新增目录规则 $rule")
            editing = null; tick++
        }
        else -> {
            val old = rules.getOrNull(e)
            if (old == null) editing = null else TocRuleDialog(
                "改目录规则", old.name, old.rule, old.volumeRule, old.example,
                onCancel = { editing = null }
            ) { name, rule, volume, example ->
                val list = Regu.tocRules().toMutableList()
                if (e in list.indices) list[e] = list[e].copy(
                    name = name.ifBlank { old.name }, rule = rule, volumeRule = volume, example = example
                )
                Regu.saveTocRules(list)
                AppLog.i("toc", "改目录规则 $rule")
                editing = null; tick++
            }
        }
    }

    if (importOpen) {
        ImportRuleDialog(
            "导入目录规则",
            onCancel = { importOpen = false }
        ) { json ->
            val r = Regu.importTocRules(json)
            tick++
            r
        }
    }
}

/** 单条目录规则行：开关 + 编辑钮 + 三点菜单（置顶/置底/编辑/删除） */
@Composable
private fun TocRuleRow(
    rule: Regu.TocRule,
    index: Int,
    isFirst: Boolean,
    isLast: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onMoveTop: () -> Unit,
    onMoveBottom: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val desc = buildList {
        add(rule.rule)
        if (rule.volumeRule.isNotBlank()) add("卷：${rule.volumeRule}")
    }.joinToString(" · ")
    MdItem(
        title = rule.name.ifBlank { "规则 ${index + 1}" },
        desc = desc,
        descMaxLines = 2,
        chevron = false,
        onClick = onEdit,
        trailing = {
            Switch(
                checked = rule.enable,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Jin.white,
                    checkedTrackColor = Jin.ember,
                    uncheckedThumbColor = Color(0xFFD8D2C6),
                    uncheckedTrackColor = Jin.hairline.copy(alpha = 0.55f),
                    uncheckedBorderColor = Color.Transparent
                ),
                modifier = Modifier.scale(0.7f)
            )
            MdIconButton(Icons.Default.Edit, "编辑", onEdit)
            Box {
                MdIconButton(Icons.Default.MoreVert, "更多") { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("置顶", fontSize = 14.sp) },
                        enabled = !isFirst,
                        onClick = { menuOpen = false; onMoveTop() }
                    )
                    DropdownMenuItem(
                        text = { Text("置底", fontSize = 14.sp) },
                        enabled = !isLast,
                        onClick = { menuOpen = false; onMoveBottom() }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑", fontSize = 14.sp) },
                        onClick = { menuOpen = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("删除", fontSize = 14.sp, color = Jin.ember) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    )
}

// ─────────────────────────── 字典规则 ───────────────────────────


/** 字典：在线词典走浏览器；已下载词库落盘后可在本地查、可删除；本地另存的词条在「我的词条」里查 */
@Composable
fun MineDictBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var confirmCat by remember { mutableStateOf<DictCatalog?>(null) }
    val scope = rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val words = remember(tick) { Regu.words() }
    val packs = remember(tick) { Regu.dictPacks() }

    MdSection("离线词库") {
        Regu.dictCatalog().forEach { cat ->
            val installed = Regu.dictInstalled(cat.id)
            val st = DictDl.state(cat.id)
            val downloading = st.phase == DictDlPhase.DOWNLOADING || st.phase == DictDlPhase.INSTALLING
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Jin.card)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        cat.name, fontSize = 15.sp, color = Jin.ink, fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    when {
                        installed != null -> Text("已安装 · ${installed.count} 条", fontSize = 12.sp, color = Jin.ember)
                        downloading -> Text(
                            if (st.total > 0) "${formatBytes(st.bytes)} / ${formatBytes(st.total)}" else "下载中",
                            fontSize = 12.sp, color = Jin.inkSoft
                        )
                        else -> Text(
                            if (st.phase == DictDlPhase.FAILED) "重试" else "下载",
                            fontSize = 12.sp, color = Jin.ember,
                            modifier = Modifier.clickable { confirmCat = cat }
                        )
                    }
                }
                Text(cat.desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f))
                Text(
                    "v${cat.version}" + if (cat.entryCount > 0) " · ${cat.entryCount} 条" else "",
                    fontSize = 11.sp, color = Jin.inkFaint
                )
                if (cat.source.isNotBlank()) {
                    val srcMod = if (cat.sourceUrl.isNotBlank()) {
                        Modifier.clickable { runCatching { uriHandler.openUri(cat.sourceUrl) } }
                    } else Modifier
                    Text(
                        "来源：${cat.source} · ${cat.license}",
                        fontSize = 11.sp, color = Jin.ember.copy(alpha = 0.8f),
                        modifier = srcMod
                    )
                }
                if (downloading) {
                    val prog = if (st.total > 0) (st.bytes.toFloat() / st.total).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth())
                }
                st.error?.let { Text(it, fontSize = 12.sp, color = Jin.ember) }
                if (installed != null) {
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        DeleteDot { DictDl.remove(cat.id); tick++ }
                    }
                }
            }
        }
    }

    confirmCat?.let { cat ->
        MdDialogSurface {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Text("下载词包", fontSize = 19.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
                Spacer(Modifier.height(14.dp))
                Text(cat.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
                Spacer(Modifier.height(4.dp))
                Text(cat.desc, fontSize = 13.sp, color = Jin.inkSoft)
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (cat.sizeBytes > 0) {
                        Text("大小：${formatBytes(cat.sizeBytes)}", fontSize = 12.sp, color = Jin.inkFaint)
                    }
                    if (cat.source.isNotBlank()) {
                        val srcMod = if (cat.sourceUrl.isNotBlank()) {
                            Modifier.clickable { runCatching { uriHandler.openUri(cat.sourceUrl) } }
                        } else Modifier
                        Text(
                            "来源：${cat.source}", fontSize = 12.sp, color = Jin.ember.copy(alpha = 0.85f),
                            modifier = srcMod
                        )
                    }
                    val licMod = if (cat.licenseUrl.isNotBlank()) {
                        Modifier.clickable { runCatching { uriHandler.openUri(cat.licenseUrl) } }
                    } else Modifier
                    Text(
                        "许可：${cat.license}", fontSize = 12.sp, color = Jin.inkFaint,
                        modifier = licMod
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    MdTonalButton("取消") { confirmCat = null }
                    Spacer(Modifier.width(8.dp))
                    MdPrimaryButton("下载") {
                        confirmCat = null
                        scope.launch { DictDl.install(cat); tick++ }
                    }
                }
            }
        }
    }

    val catalogIds = remember { Regu.dictCatalog().map { it.id }.toSet() }
    val localPacks = remember(tick) { packs.filter { it.id !in catalogIds } }

    if (localPacks.isNotEmpty()) {
        MdSection("本地词库 ${localPacks.size} 个") {
            localPacks.forEach { p ->
                MdItem(
                    title = p.name,
                    desc = "${p.count} 条 · ${formatBytes(p.sizeBytes)}",
                    chevron = false,
                    trailing = {
                        DeleteDot {
                            Regu.deleteDictPack(p.id)
                            AppLog.i("dict", "删掉词库 ${p.name}")
                            tick++
                        }
                    }
                )
            }
        }
    }

    MdSection("我的词条 ${words.size} 条") {
        if (words.isEmpty()) MdEmpty("还没有词条。加几条人名、地名、功法名，长按正文就能查")
        words.forEachIndexed { i, w ->
            MdItem(
                title = w.word,
                desc = w.mean,
                chevron = false,
                trailing = {
                    Text(
                        "改", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable { editing = i }.padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                    DeleteDot {
                        val list = Regu.words().toMutableList()
                        if (i in list.indices) list.removeAt(i)
                        Regu.saveWords(list)
                        AppLog.i("dict", "删掉词条 ${w.word}")
                        tick++
                    }
                }
            )
        }
        AddCircle("新增词条") { editing = -1 }
    }

    MdSection("怎么用") {
        MdItem("长按正文取词", desc = "在阅读页长按一行，取到词条里的词就弹释义", chevron = false)
        MdItem("认词顺序", desc = "个人词条优先，再从已下载词库里找最长匹配", chevron = false)
    }

    MdSection("来源与许可") {
        Regu.dictCatalog().forEach { cat ->
            MdItem(
                title = cat.name,
                desc = "来源：${cat.source} · ${cat.license}",
                chevron = false,
                onClick = if (cat.sourceUrl.isNotBlank()) {
                    { runCatching { uriHandler.openUri(cat.sourceUrl) } }
                } else null
            )
        }
        Text(
            "词表经离线脚本裁剪、去重与格式转换，释义归原作者所有；CC BY 4.0 须保留署名，MIT 可自由使用。",
            fontSize = 11.sp, color = Jin.inkFaint,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.dp)
        )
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

/** 重点划线：正文长按可打的几种颜色标签。改完回阅读页长按划线就按这里的颜色来 */
@Composable
fun MineTagsBody() {
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var pickColor by remember { mutableStateOf(0) }
    var nameDraft by remember { mutableStateOf("") }
    val tags = remember(tick) { Regu.tags() }

    MdSection("重点划线 ${tags.size} 个") {
        tags.forEachIndexed { i, t ->
            MdItem(
                title = t.name,
                desc = "选中后在正文该行铺一层它的底色",
                chevron = false,
                trailing = {
                    Box(
                        Modifier.size(18.dp).clip(CircleShape).background(Color(t.argb))
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "改", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable {
                            nameDraft = t.name
                            pickColor = tagPalette.indexOfFirst { it.second == t.argb }.coerceAtLeast(0)
                            editing = i
                        }.padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                    DeleteDot {
                        val list = Regu.tags().toMutableList()
                        if (i in list.indices) list.removeAt(i)
                        Regu.saveTags(list)
                        AppLog.i("tag", "删掉标签 ${t.name}")
                        tick++
                    }
                }
            )
        }
        AddCircle("新增划线标签") {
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
            Text(if (editing == -1) "新增划线标签" else "改划线标签", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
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
