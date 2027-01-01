package com.king.novels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** 桌面模式：拟物书架（默认） / 经典九宫格 */
object DeskMode {
    var mode by mutableStateOf(Prefs.get("deskMode", "classic"))
        private set

    fun toDesk() {
        mode = "desk"
        Prefs.put("deskMode", "desk")
        AppLog.i("desk", "桌面模式 → 拟物书架")
    }

    fun toClassic() {
        mode = "classic"
        Prefs.put("deskMode", "classic")
        AppLog.i("desk", "桌面模式 → 经典书架")
    }
}

/**
 * 拟物桌面那一排书的上下沿（各占屏高的比例），由 android 端量完回报。
 * 横滑换屏只认书排之外的两条空白带，所以要拿到真实的书顶/书底位置。
 */
object ShelfDeskBand {
    var topF by mutableStateOf(0.26f)
    var bottomF by mutableStateOf(0.80f)
}

/**
 * 拟物书架桌面（整段照 书架Demo 1.5 的 ShelfModel / BookArt / Backdrop 搬）。
 * 只在安卓端实现：那套预渲染要用 android.graphics 烘位图。
 */
@Composable
expect fun ShelfDeskHost(
    novels: List<NovelInfo>,
    onOpen: (String, Int) -> Unit,
    onClassic: () -> Unit,
    onAdd: () -> Unit = {},
    modifier: Modifier = Modifier
)
