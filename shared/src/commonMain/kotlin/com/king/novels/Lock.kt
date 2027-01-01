package com.king.novels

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 应用锁：4 位数字。冷启动先过这一关；设了锁，私密书架才允许打开。
 * 只记在本机 Prefs，不联网、不上传。
 */
object Lock {
    private const val KEY = "appLockCode"

    fun hasCode(): Boolean = Prefs.get(KEY, "").length >= 4
    fun code(): String = Prefs.get(KEY, "")
    fun setCode(c: String) = Prefs.put(KEY, c)
    fun clear() = Prefs.put(KEY, "")

    /** 冷启动后是否还锁着；解锁后置 false，App 存活期间不再锁 */
    var locked by mutableStateOf(false)

    fun verify(input: String): Boolean = input == code()
}

/** 锁屏：四个点 + 数字键盘，输满四位自动校验 */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf("") }
    val ink = Jin.ink

    fun push(c: String) {
        if (input.length >= 4) return
        input += c
        tip = ""
        if (input.length == 4) {
            if (Lock.verify(input)) {
                AppLog.i("lock", "解锁成功")
                Lock.locked = false
                onUnlock()
            } else {
                AppLog.i("lock", "解锁失败")
                tip = "密码不对"
                input = ""
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Jin.paper), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("烬读天下", fontFamily = FontFamily.Serif, fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold, color = ink)
            Spacer(Modifier.height(6.dp))
            Text("输入四位密码", fontSize = 12.sp, color = ink.copy(alpha = 0.5f))
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier.size(14.dp)
                            .background(
                                if (i < input.length) Jin.ember else ink.copy(alpha = 0.14f),
                                CircleShape
                            )
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(tip, fontSize = 11.sp, color = Jin.ember)
            Spacer(Modifier.height(26.dp))
            // 3×4 键盘
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "⌫")
            ).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { k ->
                        if (k.isBlank()) {
                            Spacer(Modifier.size(64.dp))
                        } else {
                            Box(
                                Modifier.size(64.dp)
                                    .background(ink.copy(alpha = 0.04f), CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (k == "⌫") input = input.dropLast(1) else push(k)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(k, fontSize = if (k == "⌫") 16.sp else 22.sp,
                                    color = ink.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/** 应用锁设置：设新码 / 关锁。改码要连输两次确认 */
@Composable
fun LockSetupPage(onBack: () -> Unit) {
    var stage by remember { mutableIntStateOf(0) }   // 0 概览 1 第一次输入 2 再输一次
    var buf1 by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf("") }
    val ink = Jin.ink

    PlatformBackHandler(onBack = onBack)

    fun push(c: String) {
        if (input.length >= 4) return
        input += c
        if (input.length < 4) return
        when (stage) {
            1 -> {
                buf1 = input
                input = ""
                stage = 2
                tip = "再输一次"
            }
            2 -> {
                if (input == buf1) {
                    Lock.setCode(input)
                    AppLog.i("lock", "设置应用锁")
                    stage = 0
                    input = ""
                    tip = "已开启应用锁"
                } else {
                    tip = "两次不一致，重来"
                    input = ""
                    buf1 = ""
                    stage = 1
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Jin.paper).padding(horizontal = 18.dp)) {
        MdTopBar(title = "应用锁", onBack = onBack)
        Spacer(Modifier.height(18.dp))
        if (stage == 0) {
            Text(
                if (Lock.hasCode()) "已开启：每次冷启动都要输入四位密码；私密书架也要用它进。"
                else "没开。开一把四位数字锁，冷启动先过这一关，顺带守住私密书架。",
                fontSize = 12.sp, color = ink.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(if (Lock.hasCode()) "换一个密码" else "开启应用锁", filled = true) {
                    stage = 1; input = ""; buf1 = ""; tip = "设一个四位数字"
                }
                if (Lock.hasCode()) {
                    OutlinePill("关掉") {
                        Lock.clear()
                        AppLog.i("lock", "关闭应用锁")
                        tip = "已关闭"
                    }
                }
            }
            if (tip.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(tip, fontSize = 12.sp, color = Jin.ember)
            }
            Spacer(Modifier.height(10.dp))
            Text("忘了密码只能清 App 数据重装，书和进度都在本机目录里，重装后重新导入即可。",
                fontSize = 10.sp, color = ink.copy(alpha = 0.45f))
        } else {
            Text(if (stage == 1) "设一个四位数字" else "再输一次确认", fontSize = 13.sp, color = ink)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier.size(12.dp).background(
                            if (i < input.length) Jin.ember else ink.copy(alpha = 0.14f), CircleShape
                        )
                    )
                }
            }
            if (tip.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(tip, fontSize = 11.sp, color = ink.copy(alpha = 0.55f))
            }
            Spacer(Modifier.height(18.dp))
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "⌫")
            ).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { k ->
                        if (k.isBlank()) Spacer(Modifier.size(60.dp)) else Box(
                            Modifier.size(60.dp).background(ink.copy(alpha = 0.04f), CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (k == "⌫") input = input.dropLast(1) else push(k)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(k, fontSize = if (k == "⌫") 15.sp else 20.sp, color = ink.copy(alpha = 0.8f))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

/** 私密书架：只有解锁后进得来；点一本直接读，右边一键移出私密 */
@Composable
fun PrivateShelfPage(onBack: () -> Unit, onOpen: (String) -> Unit) {
    var ver by remember { mutableIntStateOf(0) }
    val list = remember(ver) { Library.privateBooks() }
    val ink = Jin.ink

    PlatformBackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().background(Jin.paper).padding(horizontal = 18.dp)) {
        MdTopBar(
            title = "私密书架",
            onBack = onBack,
            actions = {
                Text("${list.size} 本", fontSize = 11.sp, color = ink.copy(alpha = 0.45f))
            }
        )
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) {
            Text("还没有私密书。在书籍详情右上角点锁，就把这本收进来。",
                fontSize = 12.sp, color = ink.copy(alpha = 0.55f))
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(list) { b ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        Modifier.weight(1f).clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            AppLog.i("lock", "私密书架打开 ${b.id}")
                            onOpen(b.id)
                        }
                    ) {
                        Text(
                            cleanTitle(b.title), fontFamily = FontFamily.Serif, fontSize = 15.sp,
                            color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${b.chapterCount} 章 · ${if (b.kind == "local") "本机" else "电脑"}",
                            fontSize = 10.sp, color = ink.copy(alpha = 0.45f)
                        )
                    }
                    Text(
                        "移出",
                        fontSize = 11.sp, color = ink.copy(alpha = 0.5f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            Library.setPrivate(b.id, false)
                            AppLog.i("lock", "移出私密 ${b.id}")
                            ver++
                        }.padding(8.dp)
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.07f)))
            }
        }
    }
}
