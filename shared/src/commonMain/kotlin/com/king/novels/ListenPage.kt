package com.king.novels

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 全屏听书页是否开着。阅读页左下那条迷你条、播放页的书卡都往这儿跳，
 * 开着的时候盖在一切之上，退出后朗读本身还在跑（Read 不跟着关）。
 */
object ListenUi {
    var open by mutableStateOf(false)
}

/**
 * 全屏听书：大封面 → 当前这句 → 下一句 → 进度 → 五键。
 * 只认 Read 的实时状态，自己不留副本；关掉它不会打断朗读。
 */
@Composable
fun ListenPage(onClose: () -> Unit) {
    val paper = Jin.paper
    val ink = Jin.ink
    var board by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val backdrop = rememberPageBackdrop()

    PlatformBackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize().background(paper)) {
        // 顶部：返回 + 标题（统一 MdTopBar 规格）
        MdTopBar(title = "听书", onBack = onClose, backdrop = backdrop)

        Column(
            Modifier.fillMaxSize().pageBackdropRecord(backdrop)
                .padding(horizontal = 26.dp).padding(top = 54.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))
            CoverBox()
            Spacer(Modifier.height(16.dp))
            Text(
                Read.bookTitle.ifBlank { "未在朗读" },
                fontFamily = FontFamily.Serif, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (Read.on) {
                    listOfNotNull(
                        "第 ${Read.chapter + 1} 章",
                        Read.chapterTitle.ifBlank { null }
                    ).joinToString(" · ")
                } else "—",
                fontSize = 11.sp, color = ink.copy(alpha = 0.45f), maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.weight(1f))

            // 正在念的这一句：整段抬上来，下一句压暗在下面
            Text(
                Read.curText.ifBlank { if (Read.on) "…" else "从阅读页或播放页开始听书" },
                fontSize = 16.sp, lineHeight = 27.sp, color = ink.copy(alpha = 0.92f),
                textAlign = TextAlign.Center, maxLines = 5, overflow = TextOverflow.Ellipsis
            )
            if (Read.nextText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    Read.nextText,
                    fontSize = 12.sp, lineHeight = 19.sp, color = ink.copy(alpha = 0.35f),
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            if (Read.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(Read.note, fontSize = 11.sp, color = Jin.ember, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.weight(1f))

            // 进度
            Box(
                Modifier.fillMaxWidth().height(3.dp)
                    .background(ink.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
            ) {
                Box(
                    Modifier.fillMaxWidth(Read.percent.coerceIn(0f, 1f)).height(3.dp)
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFFF3BF84), Jin.ember)),
                            RoundedCornerShape(2.dp)
                        )
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "全本 ${(Read.percent * 100).toInt()}%",
                    fontSize = 10.sp, color = ink.copy(alpha = 0.4f)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "第 ${Read.seg + 1}/${Read.segCount.coerceAtLeast(1)} 句",
                    fontSize = 10.sp, color = ink.copy(alpha = 0.4f)
                )
            }

            Spacer(Modifier.height(22.dp))

            // 五键：目录 / 上一句 / 播放暂停 / 下一句 / 朗读设置
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ListenKey("目录", onClick = { picker = true }) {
                    Icon(Icons.Outlined.PlaylistPlay, contentDescription = null, tint = ink.copy(alpha = 0.7f))
                }

                ListenKey("上一句", onClick = { Read.prevSeg() }) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null, tint = ink.copy(alpha = 0.7f))
                }

                // 中间那颗大键：实心，一眼就是主操作
                Box(
                    Modifier.size(64.dp).background(Jin.ember, CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { AppLog.i("tts", "全屏页点主键"); Read.toggle() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (Read.playing) Icons.Outlined.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (Read.playing) "暂停" else "继续",
                        tint = Color.White, modifier = Modifier.size(30.dp)
                    )
                }

                ListenKey("下一句", onClick = { Read.nextSeg() }) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = ink.copy(alpha = 0.7f))
                }

                ListenKey("朗读", onClick = { board = true }) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = ink.copy(alpha = 0.7f))
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text(
                    "语速 ×${Prefs.get("ttsRate", "1.0")} · 音调 ${Prefs.get("ttsPitch", "1.0")}",
                    fontSize = 10.sp, color = ink.copy(alpha = 0.35f)
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    "结束朗读",
                    fontSize = 10.sp, color = ink.copy(alpha = 0.45f),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) {
                        AppLog.i("tts", "全屏页结束朗读")
                        Read.stop(); onClose()
                    }.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }

    // 弹层最后声明、压在主页面之上，避免被主 Box 盖住只在节点树里可见
    if (board) {
        TtsSettingsSheet(paper = paper, ink = ink, accent = Jin.ember) { board = false }
    }
    if (picker) {
        ChapterPicker(onClose = { picker = false })
    }
}

@Composable
private fun CoverBox() {
    val bmp = Covers.bitmap(Read.bookId)
    Box(
        Modifier.size(width = 152.dp, height = 202.dp)
            .shadow(16.dp, RoundedCornerShape(0.dp))
            .background(Jin.card, RoundedCornerShape(0.dp))
            .border(1.dp, Jin.ink.copy(alpha = 0.07f), RoundedCornerShape(0.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
        } else {
            Text(
                Read.bookTitle.ifBlank { "听书" }.take(12).chunked(2).joinToString("\n"),
                fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 26.sp,
                color = Jin.ink.copy(alpha = 0.75f), textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ListenKey(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(44.dp).background(Jin.ink.copy(alpha = 0.05f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { onClick() },
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 9.sp, color = Jin.ink.copy(alpha = 0.4f))
    }
}

/** 章节目录：只换听的位置，不动阅读页 */
@Composable
private fun ChapterPicker(onClose: () -> Unit) {
    val list = remember(Read.bookId) { runCatching { Library.chapters(Read.bookId) }.getOrDefault(emptyList()) }
    Box(
        Modifier.fillMaxSize().background(Color(0x66000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().height(520.dp)
                .background(Jin.paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(top = 14.dp)
        ) {
            Text(
                "共 ${list.size} 章 · 点一章接着听",
                fontSize = 12.sp, color = Jin.ink.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            LazyColumn(Modifier.fillMaxWidth()) {
                items(list) { c ->
                    val on = c.index == Read.chapter
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (on) Jin.emberSoft else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null
                            ) {
                                AppLog.i("tts", "目录跳到第 ${c.index + 1} 章")
                                Read.gotoChapter(c.index)
                                onClose()
                            }
                            .padding(horizontal = 20.dp, vertical = 11.dp)
                    ) {
                        Text(
                            c.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (on) Jin.ember else Jin.ink, modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
