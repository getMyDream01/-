package com.king.novels

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 阅读界面 —— 照参考项目 ReadConfigScreen 的三组搬过来：
 * 屏幕显示与亮度 / 翻页控制 / 其它。
 *
 * 只留这端真有对应实现的项：每一行改完都真的写进 Prefs 或 ReaderSettings，
 * 阅读页当场或重进时能看到差别（护眼强度、菜单不透明度、滑动条常驻、阈值、
 * 菜单图标、顶部附加区域、震动、护眼色强度的钩子都已接进 Reader.kt / Paged.kt / Local.kt）。
 * 参考里靠它自己排版引擎的项（平板双页、多栏、鼠标滚轮、进度条跳章、
 * 自动换源、桌面图标、亮度控件）这边没有对应能力，不摆进来充数。
 */
@Composable
fun ReadInterfaceBody() {
    var st by remember { mutableStateOf(loadSettings()) }
    fun put(s: ReaderSettings) { st = s; saveSettings(s) }

    // 屏幕
    val orients = listOf("跟随系统", "竖屏", "横屏")
    var orient by remember { mutableStateOf(Prefs.get("screenOrientation", "跟随系统")) }
    var alwaysOn by remember { mutableStateOf(Prefs.get("screenTimeout", "true").toBoolean()) }
    var hideStatus by remember { mutableStateOf(globalHideStatus()) }
    var hideNav by remember { mutableStateOf(globalHideNav()) }
    var fillCut by remember { mutableStateOf(Prefs.get("fillCutout", "false").toBoolean()) }
    var expandCut by remember { mutableStateOf(Prefs.get("expandCutout", "false").toBoolean()) }
    var menuAlpha by remember { mutableStateOf(Prefs.get("menuAlpha", "100").toFloatOrNull() ?: 100f) }
    var eyeStr by remember { mutableStateOf(Prefs.get("eyeStrength", "30").toFloatOrNull() ?: 30f) }
    var selectText by remember { mutableStateOf(Prefs.get("selectText", "true").toBoolean()) }

    MdSection("屏幕显示与亮度") {
        MdChoice(
            "屏幕方向", orients, orients.indexOf(orient).coerceAtLeast(0),
            desc = "只在阅读页生效；改完马上转"
        ) { i ->
            orient = orients[i]
            Prefs.put("screenOrientation", orient)
            setScreenOrientation(orient)
            AppLog.i("reader", "屏幕方向 → $orient")
        }
        MdSwitchItem(
            "屏幕超时", alwaysOn,
            desc = if (alwaysOn) "阅读时不自动熄屏" else "按系统时间熄屏"
        ) { v ->
            alwaysOn = v
            Prefs.put("screenTimeout", v.toString())
            keepScreenOn(v)
            AppLog.i("reader", "常亮 = $v")
        }
        MdSwitchItem(
            "全局隐藏状态栏", hideStatus,
            desc = "书架、我的、音乐这些页面都不显示；阅读页另有自己的开关"
        ) { v ->
            hideStatus = v
            setHideStatus(v)
            AppLog.i("edge", "全局隐藏状态栏 = $v")
        }
        MdSwitchItem(
            "全局隐藏导航栏", hideNav,
            desc = "主界面底部三键／手势条收起来；阅读页另有自己的开关"
        ) { v ->
            hideNav = v
            setHideNav(v)
            AppLog.i("edge", "全局隐藏导航栏 = $v")
        }
        MdSwitchItem("填充刘海区域", fillCut, desc = "正文顶到刘海两侧的空白里") { v ->
            fillCut = v
            Prefs.put("fillCutout", v.toString())
            setDisplayCompat(fillCut, expandCut, Prefs.get("optOutEdge", "false").toBoolean())
            AppLog.i("edge", "填充刘海 = $v")
        }
        MdSwitchItem("扩展到刘海", expandCut, desc = "连刘海那一块也铺纸，不留黑边") { v ->
            expandCut = v
            Prefs.put("expandCutout", v.toString())
            setDisplayCompat(fillCut, expandCut, Prefs.get("optOutEdge", "false").toBoolean())
            AppLog.i("edge", "扩展到刘海 = $v")
        }
        MdSliderItem(
            "菜单不透明度", menuAlpha, 45f..100f, "${menuAlpha.toInt()}", "%",
            desc = "阅读页底部那块菜单面板；越低越透出正文", step = 5f
        ) { v ->
            menuAlpha = v
            Prefs.put("menuAlpha", v.toInt().toString())
        }
        var brightBar by remember { mutableStateOf(Prefs.get("brightnessBar", "false").toBoolean()) }
        MdSwitchItem(
            "显示亮度调节控件", brightBar,
            desc = "阅读页底栏多一条亮度条，可自动跟随系统或自己拖"
        ) { v ->
            brightBar = v
            Prefs.put("brightnessBar", v.toString())
            if (!v) setBrightness(-1)
            AppLog.i("reader", "亮度控件 = $v")
        }
        MdSwitchItem(
            "文字两端对齐", st.justify,
            desc = "每行左右都顶齐；关掉就是自然断行"
        ) { put(st.copy(justify = it)) }
        MdSwitchItem(
            "长按选择文本", selectText,
            desc = "关掉后长按正文不弹选标签的浮层，免得误触"
        ) { v ->
            selectText = v
            Prefs.put("selectText", v.toString())
            AppLog.i("reader", "长按选择文本 = $v")
        }
        var lpTag by remember { mutableStateOf(Prefs.get("lpTag", "true").toBoolean()) }
        var lpWord by remember { mutableStateOf(Prefs.get("lpWord", "true").toBoolean()) }
        MdSwitchItem(
            "长按弹层：划线", lpTag,
            desc = "长按正文那层浮窗里显示打标签的那一排"
        ) { v ->
            lpTag = v; Prefs.put("lpTag", v.toString())
            AppLog.i("reader", "长按划线 = $v")
        }
        MdSwitchItem(
            "长按弹层：查词", lpWord,
            desc = "长按正文那层浮窗里显示查词结果"
        ) { v ->
            lpWord = v; Prefs.put("lpWord", v.toString())
            AppLog.i("reader", "长按查词 = $v")
        }
        MdSwitchItem(
            "护眼", st.eyeCare,
            desc = "阅读页盖一层暖色，强度在下面调"
        ) { put(st.copy(eyeCare = it)) }
        MdSliderItem(
            "护眼强度", eyeStr, 0f..90f, "${eyeStr.toInt()}", "%",
            desc = "护眼关着时这一项不起作用", step = 5f
        ) { v ->
            eyeStr = v
            Prefs.put("eyeStrength", v.toInt().toString())
        }
    }

    // 翻页控制
    var sliderAlways by remember { mutableStateOf(Prefs.get("sliderAlways", "false").toBoolean()) }
    var volumeTurn by remember { mutableStateOf(Prefs.get("volumeTurn", "true").toBoolean()) }
    var slop by remember { mutableStateOf(Prefs.get("turnSlop", "24").toFloatOrNull() ?: 24f) }
    var hot by remember { mutableStateOf(Prefs.get("hotZone", "0.28").toFloatOrNull() ?: 0.28f) }

    MdSection("翻页控制") {
        MdSwitchItem(
            "滑动条常驻", sliderAlways,
            desc = "菜单收起时底边也留一条本章进度，按住就能拖"
        ) { v ->
            sliderAlways = v
            Prefs.put("sliderAlways", v.toString())
            AppLog.i("page", "滑动条常驻 = $v")
        }
        MdSwitchItem(
            "音量键翻页", volumeTurn,
            desc = "阅读页里音量加＝下一页、音量减＝上一页；面板开着交回系统调音量"
        ) { v ->
            volumeTurn = v
            Prefs.put("volumeTurn", v.toString())
            AppLog.i("page", "音量键翻页 = $v")
        }
        MdSliderItem(
            "滑动翻页阈值", slop, 12f..60f, "${slop.toInt()}", "dp",
            desc = "手指横向滑过这么远才算起手翻页；调小更灵敏，调大更防误触", step = 2f
        ) { v ->
            slop = v
            Prefs.put("turnSlop", v.toInt().toString())
        }
        MdSliderItem(
            "点击区域设置", hot * 100f, 15f..40f, "${(hot * 100).toInt()}", "%",
            desc = "屏幕左右各留这么宽的翻页热区，中间剩下的是呼出菜单", step = 1f
        ) { v ->
            hot = v / 100f
            Prefs.put("hotZone", hot.toString())
        }
        MdSwitchItem(
            "上下翻页按钮", st.navButtons,
            desc = "阅读页右侧浮出两枚上下箭头"
        ) { put(st.copy(navButtons = it)) }
    }

    // 其它
    var hapticSlider by remember { mutableStateOf(Prefs.get("hapticSlider", "true").toBoolean()) }
    var hapticSelect by remember { mutableStateOf(Prefs.get("hapticSelect", "false").toBoolean()) }
    var splitChars by remember { mutableStateOf(Prefs.get("splitChars", "3000").toFloatOrNull() ?: 3000f) }
    var topExtra by remember { mutableStateOf(Prefs.get("topExtra", "true").toBoolean()) }
    var menuIcons by remember { mutableStateOf(Prefs.get("menuIcons", "true").toBoolean()) }

    MdSection("其它") {
        MdSwitchItem(
            "滑动进度条时震动", hapticSlider,
            desc = "每滑过一页轻震一下"
        ) { v ->
            hapticSlider = v
            Prefs.put("hapticSlider", v.toString())
            if (v) buzz(6)
        }
        MdSwitchItem(
            "选择文本时震动", hapticSelect,
            desc = "长按选中一行时轻震一下"
        ) { v ->
            hapticSelect = v
            Prefs.put("hapticSelect", v.toString())
            if (v) buzz(12)
        }
        MdSliderItem(
            "无规则匹配章节分割字数", splitChars, 1000f..8000f, "${splitChars.toInt()}", "字",
            desc = "一个章节标题都认不出来时，按这个字数硬切；对已导入的书要重新导入才生效",
            step = 500f
        ) { v ->
            splitChars = v
            Prefs.put("splitChars", v.toInt().toString())
        }
        MdSwitchItem(
            "展示顶部工具栏附加区域", topExtra,
            desc = "顶栏右侧显示本章页码／整本章数"
        ) { v ->
            topExtra = v
            Prefs.put("topExtra", v.toString())
        }
        MdSwitchItem(
            "展示菜单项图标", menuIcons,
            desc = "底栏五个圆钮：开＝矢量图标，关＝文字标签"
        ) { v ->
            menuIcons = v
            Prefs.put("menuIcons", v.toString())
        }
    }

    Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 6.dp)) {
        Text(
            "这些设置影响阅读页，改完回去看就是新的排版与手感。",
            fontSize = 11.sp, color = Jin.inkFaint
        )
        Spacer(Modifier.height(2.dp))
        Text("烬读天下 3.40.0 · 阅读界面", fontSize = 11.sp, color = Jin.inkFaint)
    }
    Spacer(Modifier.height(8.dp))
}
