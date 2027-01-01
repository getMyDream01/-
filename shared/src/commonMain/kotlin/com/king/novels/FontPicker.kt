package com.king.novels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 字体键对应的中文名：面板行上显示的那一行小字 */
internal fun fontDisplayName(key: String): String = when (key) {
    "sans" -> "黑体"
    "kai" -> "文楷"
    // 选过自导入字体但文件已经没了：实际渲染用的就是衬线，行上别再挂着「导入字体」
    "user" -> if (userFontOrNull() == null) "衬线" else userFontName()
    "mono" -> "等宽"
    else -> "衬线"
}

private data class FontChoice(val key: String, val name: String, val family: FontFamily)

private fun fontChoices(): List<FontChoice> {
    val kai = builtinKaiOrNull()
    val user = userFontOrNull()
    val list = mutableListOf(
        FontChoice("serif", "衬线体", FontFamily.Serif),
        FontChoice("sans", "黑体", FontFamily.SansSerif)
    )
    if (kai != null) list += FontChoice("kai", "文楷", kai)
    // 只有真导过字体文件，才在列表里出现一条以文件名命名的字体（照范例那张字体文件清单）
    if (user != null) list += FontChoice("user", userFontName(), user)
    return list
}

/**
 * 「选择字体」弹窗：照范例的字体页做——顶上一条搜索、下面两列大卡，
 * 每张卡用它自己的字体写自己的名字，当前那款打勾；底部一条导入字体文件。
 */
@Composable
internal fun FontPickerSheet(
    p: MdsPalette,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    var q by remember { mutableStateOf("") }
    val hasUser = Prefs.get("userFont", "").isNotBlank()
    // 选过「导入字体」但文件已经没了：这一项不该再把勾打空，落到衬线上
    val curKey = if (current == "user" && !hasUser) "serif" else current
    val all = remember(hasUser) { fontChoices() }
    val shown = if (q.isBlank()) all else all.filter { it.name.contains(q.trim(), true) }
    MdSheet(title = null, onDismiss = onDismiss, surface = p.sheet, handleColor = p.ink.copy(alpha = 0.22f)) {
        // 标题：中间一只 Tt 当题头，右边留白对齐（范例也是这么排）
        Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
            Text("选择字体", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = p.ink)
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            MdSearchField(q, "搜索…", { q = it }, pal = p)
        }
        Column(
            Modifier.fillMaxWidth().heightIn(max = 360.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            shown.chunked(2).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { f ->
                        FontCard(f, curKey == f.key, p, Modifier.weight(1f)) { onPick(f.key) }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (shown.isEmpty()) {
                Text("没有匹配的字体", fontSize = 13.sp, color = p.sub,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(p.chip)
                    .clickable { importUserFont { ok -> if (ok) onPick("user") } }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (hasUser) "换一个字体文件" else "导入字体文件", fontSize = 14.sp, color = p.ink)
            }
        }
        // 底部留白：Dialog 窗口铺到屏幕最下沿、系统手势条压在上面，不留就把这条按钮遮掉半截
        Spacer(Modifier.height(44.dp))
    }
}

@Composable
private fun FontCard(f: FontChoice, selected: Boolean, p: MdsPalette, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(76.dp)
            .clip(shape)
            .background(if (selected) p.chip else p.card)
            .then(
                if (selected) Modifier.border(1.5.dp, p.accent, shape)
                else Modifier.border(1.dp, p.ink.copy(alpha = 0.06f), shape)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            f.name, fontFamily = f.family, fontSize = 15.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            color = if (selected) p.ink else p.ink
        )
        if (selected) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp)
                    .clip(CircleShape).background(p.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Check, contentDescription = "当前字体", tint = p.onAccent,
                    modifier = Modifier.size(11.dp))
            }
        }
    }
}
