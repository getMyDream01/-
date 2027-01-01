package com.king.novels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 设置页 —— 对齐参考项目 ConfigNavScreen：
 * 顶栏（返回 + 「设置」+ 搜索动作）、搜索后用一栏胶囊搜索框、
 * 每个分组一张 16dp 圆角卡、组内行是 SettingItem（标题 + 描述 + Chevron）。
 * 内容项按我们工程真实存在的功能列，参考项目里没有对应实现的项不造。
 */
@Composable
fun SettingsPage(
    onBack: () -> Unit,
    onAppearance: () -> Unit = {},
    onDock: () -> Unit = {},
    onReading: () -> Unit = {},
    onListen: () -> Unit = {},
    onFolders: () -> Unit = {},
    onCache: () -> Unit = {},
    onBackup: () -> Unit = {},
    onLog: () -> Unit = {},
    onLock: () -> Unit = {},
    onPrivate: () -> Unit = {},
    onAbout: () -> Unit = {}
) {
    PlatformBackHandler(enabled = true) { onBack() }
    var searching by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }

    data class Row1(val title: String, val desc: String, val act: () -> Unit)
    data class Grp(val name: String, val rows: List<Row1>)

    val groups = listOf(
        Grp(
            "外观", listOf(
                Row1("主题", "模式、主题色、纸色与阅读背景") { onAppearance() },
                Row1("底部导航条", "阅读 · 音乐 · 我的") { onDock() }
            )
        ),
        Grp(
            "安全与隐私", listOf(
                Row1("应用锁", if (Lock.hasCode()) "已开启 · 冷启动要输四位密码" else "没开 · 顺手守住私密书架") { onLock() },
                Row1("私密书架", "${Library.privateBooks().size} 本 · " + (if (Lock.hasCode()) "点进去看" else "先设应用锁")) { onPrivate() }
            )
        ),
        Grp(
            "阅读与听书", listOf(
                Row1("阅读界面", "翻页方式、排版、边距与点击区域") { onReading() },
                Row1("朗读", "引擎、音色、语速与定时") { onListen() }
            )
        ),
        // 「文件夹与同步 / 文件管理」在「我的 · 传书与存储」里只有一条入口，这里不再挂第二条
        Grp(
            "关于", listOf(
                Row1("运行日志", "${AppLog.lines().size} 条") { onLog() }
            )
        )
    )

    val key = q.trim()
    val shown = if (key.isEmpty()) groups else groups.map { g ->
        g.copy(rows = g.rows.filter { it.title.contains(key) || it.desc.contains(key) })
    }.filter { it.rows.isNotEmpty() }

    Box(Modifier.fillMaxSize().background(Jin.paper)) {
        // 内容层：在固定顶栏下方滚动，钻到顶栏渐变尾带之下
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = if (isDesktop) 44.dp else 16.dp)
                .padding(top = if (isDesktop) 28.dp else 56.dp, bottom = 96.dp)
        ) {
            if (searching) {
                Spacer(Modifier.height(4.dp))
                MdSearchField(value = q, hint = "搜索设置项", onValueChange = { q = it })
                Spacer(Modifier.height(6.dp))
            }

            shown.forEach { g ->
                MdSection(g.name) {
                    g.rows.forEach { r ->
                        MdItem(title = r.title, desc = r.desc, onClick = r.act)
                    }
                }
            }

            if (shown.isEmpty()) {
                MdEmpty("没有匹配的设置项")
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(start = 4.dp)) {
                androidx.compose.material3.Text(
                    "改动即时生效，写进本地设置", fontSize = 12.sp, color = Jin.inkSoft
                )
            }
        }
        // 前景层：返回 + 标题 + 搜索，固定在顶部、不随内容滚动
        MdTopBar(
            title = "设置",
            onBack = onBack,
            actions = {
                MdIconButton(Icons.Default.Search, "搜索设置") {
                    searching = !searching
                    if (!searching) q = ""
                    AppLog.i("settings", if (searching) "打开设置搜索" else "关闭设置搜索")
                }
            }
        )
    }
}
