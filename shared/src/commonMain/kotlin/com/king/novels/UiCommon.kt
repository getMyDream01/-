package com.king.novels

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

data class ReaderSettings(
    val fontSize: Float = 18f,
    val lineHeight: Float = 1.9f,
    val margin: Float = 20f,
    val indent: Boolean = true,
    val justify: Boolean = false,
    // 段间距：相对行高的额外空白，0 = 不留缝（老样子），0.3 大约是“段间空小半行”
    val paraGap: Float = 0f,
    // 繁体显示：只换字形，不改原文
    val hant: Boolean = false,
    val theme: String = "day",
    val pageMode: String = "scroll",
    val bgDay: String = "",
    val bgNight: String = "",
    // 四个主题各一张背景图（月白 / 暖纸）
    val bgGreen: String = "",
    val bgSepia: String = "",
    // 背景图处理：去色程度 0-1，蒙版（盖主题纸色的强度）0-0.9
    val bgGray: Float = 0f,
    val bgDim: Float = 0f,
    // 背景颜色：跟着「这套主题」走，白天/夜间各一个 #AARRGGBB；空串表示用纸样自己的底色
    val bgDayColor: String = "",
    val bgNightColor: String = "",
    // 页眉页脚（书页里的信息区）
    val headerOn: Boolean = false,
    val headerLeft: String = "书名",
    val headerCenter: String = "章节",
    val headerRight: String = "无",
    val footerOn: Boolean = true,
    val footerLeft: String = "时间",
    val footerCenter: String = "页码",
    val footerRight: String = "电量",
    val headerLine: Boolean = false,
    val footerLine: Boolean = false,
    // 页眉页脚字号（sp）：参考项目各自可调
    val hdrSize: Float = 10f,
    val ftrSize: Float = 10f,
    val padTop: Float = 6f,
    val padBottom: Float = 8f,
    val padSide: Float = 6f,
    // 版心左右各自独立：参考项目把正文边距拆成上/下/左/右四条绝对值滑块
    val padLeft: Float = 25f,
    val padRight: Float = 25f,
    val eyeCare: Boolean = false,
    val cnLineBreak: Boolean = false,
    // 屏幕上浮出的上/下翻页按钮（不喜欢点击翻页的人用按键）
    val navButtons: Boolean = false,
    // 左右点击热区（占屏宽的比例，0.2 就是左边 20% 点一下翻上一页）
    val hotZone: Float = 0.24f,
    // 翻页动画时长倍数，1.0 是默认速度
    val animScale: Float = 1f,
    // 是否逐像素跟手：关掉就退化成「手指一滑，松手才翻」
    val followFinger: Boolean = true,
    // 滑动翻页触发距离（dp）：横向拖过这么多就判定翻页，默认 28
    val turnSlop: Float = 28f,
    // 自动翻页与间隔（秒）
    val autoTurn: Boolean = false,
    val autoTurnSec: Float = 6f,
    // 音量键翻页：音量上＝上一页，下＝下一页
    val volumeTurn: Boolean = true,
    // 字体：serif 衬线 / sans 黑体 / mono 等宽；字重：light 细 / normal 常规 / bold 中黑
    val fontFamily: String = "serif",
    val fontWeight: String = "normal",
    // 字距附加量（sp，可正可负）：0 是字体本身的自然字距
    val letterGap: Float = 0f,
    // 页眉自己的四边距（dp，绝对）：上边距＝离版心顶多远，下边距＝页眉条与正文之间的空白，
    // 左右＝页眉文字离纸边多远（跟正文一样是绝对值，25 就是和正文左/右对齐）
    val hdrTop: Float = 10f,
    val hdrLeft: Float = 25f,
    val hdrRight: Float = 25f,
    val hdrBottom: Float = 0f,
    // 页脚四边距：上边距＝正文与页脚之间的空白，下边距＝页脚离纸边多远，左右同上
    val ftrTop: Float = 0f,
    val ftrBottom: Float = 8f,
    val ftrLeft: Float = 25f,
    val ftrRight: Float = 25f,
    // 排版·标题：字号偏移（sp，相对正文字号）、字重（400–900）、与正文的间距（dp）、是否居中
    val titleSize: Float = 0f,
    val titleWeight: Int = 500,
    val titleGap: Float = 0f,
    // 标题上边距（dp）：标题上方留白，参考项目把标题间距拆成上和下两条
    val titleGapTop: Float = 0f,
    // 同标题去重：正文开头又写了一遍章节名的，摘掉只留标题
    val sameTitleDrop: Boolean = true,
    val titleCenter: Boolean = true,
    // 排版·正文：斜体
    val bodyItalic: Boolean = false,
    // 正文 / 标题颜色：ink（跟主题）、gray、brown、green、blue
    // 划线（长按标注）的样式与粗细：fill 底色 / solid 实线 / dash 虚线 / wave 波浪 / double 双线
    val markStyle: String = "fill",
    val markWeight: Float = 2f,
    val bodyColor: String = "ink",
    val titleColor: String = "ink",
    // 标题位置：center 居中 / left 居左 / hide 不显示（照参考项目三态）
    val titleAlign: String = "center",
    // 页眉页脚文字浓淡：light 淡 / mid 中 / deep 浓
    val hdrTone: String = "mid",
    val ftrTone: String = "mid",
    // 页眉页脚分隔线浓淡：light / mid / deep
    val lineTone: String = "mid",
    // 自带 CSS 样式：开关 + 自定义样式表文本（只解析阅读器认得的排版属性）
    val cssEnabled: Boolean = false,
    val cssSource: String = ""
)

/**
 * 章标题的实际字号（sp）= 正文字号 + 用户给的增量（-6..+20）。
 * 以前是「15 + 增量」，跟正文字号无关，加到顶也只有 27，看着像被卡死在 12。
 */
fun ReaderSettings.titleSp(): Float = (fontSize + titleSize).coerceIn(12f, 40f)

fun loadSettings(): ReaderSettings {
    val d = ReaderSettings()
    // 一次性迁移：老版本的四条边距滑块写多少都不是纸面上的真值（左右各叠了一个隐藏 margin，
    // 上下还把标题带算进去了）。换成绝对值模型后老值再留着会离谱，这里统一落到跟参考项目一致的基准。
    if (Prefs.get("marginModel2", "0") != "1") {
        Prefs.put("padTop", "6")
        Prefs.put("padBottom", "8")
        Prefs.put("padLeft", "25")
        Prefs.put("padRight", "25")
        Prefs.put("hdrTop", "10")
        Prefs.put("hdrBottom", "0")
        Prefs.put("ftrTop", "0")
        Prefs.put("ftrBottom", "8")
        Prefs.put("marginModel2", "1")
        AppLog.i("margin", "边距模型换成绝对值，已重置到参考基准 6/8/25/25")
    }
    // 第二次迁移：页眉/页脚的左右边距以前是「相对版心再缩进」，现在跟正文一样是绝对值
    if (Prefs.get("marginModel3", "0") != "1") {
        Prefs.put("hdrLeft", "25")
        Prefs.put("hdrRight", "25")
        Prefs.put("ftrLeft", "25")
        Prefs.put("ftrRight", "25")
        Prefs.put("marginModel3", "1")
        AppLog.i("margin", "页眉/页脚左右边距改成绝对值，已重置为 25/25")
    }
    return ReaderSettings(
        fontSize = Prefs.get("fontSize", d.fontSize.toString()).toFloatOrNull() ?: d.fontSize,
        lineHeight = Prefs.get("lineHeight", d.lineHeight.toString()).toFloatOrNull() ?: d.lineHeight,
        margin = Prefs.get("margin", d.margin.toString()).toFloatOrNull() ?: d.margin,
        indent = Prefs.get("indent", d.indent.toString()).toBoolean(),
        justify = Prefs.get("justify", d.justify.toString()).toBoolean(),
        paraGap = Prefs.get("paraGap", d.paraGap.toString()).toFloatOrNull() ?: d.paraGap,
        hant = Prefs.get("hant", d.hant.toString()).toBoolean(),
        theme = Prefs.get("theme", d.theme),
        pageMode = Prefs.get("pageMode", d.pageMode),
        bgDay = Prefs.get("bgDay", ""),
        bgNight = Prefs.get("bgNight", ""),
        bgGreen = Prefs.get("bgGreen", ""),
        bgSepia = Prefs.get("bgSepia", ""),
        bgGray = Prefs.get("bgGray", d.bgGray.toString()).toFloatOrNull() ?: d.bgGray,
        bgDim = Prefs.get("bgDim", d.bgDim.toString()).toFloatOrNull() ?: d.bgDim,
        bgDayColor = Prefs.get("bgDayColor", ""),
        bgNightColor = Prefs.get("bgNightColor", ""),
        headerOn = Prefs.get("headerOn", d.headerOn.toString()).toBoolean(),
        headerLeft = Prefs.get("headerLeft", d.headerLeft),
        headerCenter = Prefs.get("headerCenter", d.headerCenter),
        headerRight = Prefs.get("headerRight", d.headerRight),
        footerOn = Prefs.get("footerOn", d.footerOn.toString()).toBoolean(),
        footerLeft = Prefs.get("footerLeft", d.footerLeft),
        footerCenter = Prefs.get("footerCenter", d.footerCenter),
        footerRight = Prefs.get("footerRight", d.footerRight),
        headerLine = Prefs.get("headerLine", d.headerLine.toString()).toBoolean(),
        footerLine = Prefs.get("footerLine", d.footerLine.toString()).toBoolean(),
        hdrSize = Prefs.get("hdrSize", d.hdrSize.toString()).toFloatOrNull() ?: d.hdrSize,
        ftrSize = Prefs.get("ftrSize", d.ftrSize.toString()).toFloatOrNull() ?: d.ftrSize,
        padTop = Prefs.get("padTop", d.padTop.toString()).toFloatOrNull() ?: d.padTop,
        padBottom = Prefs.get("padBottom", d.padBottom.toString()).toFloatOrNull() ?: d.padBottom,
        padSide = Prefs.get("padSide", d.padSide.toString()).toFloatOrNull() ?: d.padSide,
        padLeft = Prefs.get("padLeft", Prefs.get("padSide", "6")).toFloatOrNull() ?: d.padLeft,
        padRight = Prefs.get("padRight", Prefs.get("padSide", "6")).toFloatOrNull() ?: d.padRight,
        eyeCare = Prefs.get("eyeCare", d.eyeCare.toString()).toBoolean(),
        cnLineBreak = Prefs.get("cnLineBreak", d.cnLineBreak.toString()).toBoolean(),
        navButtons = Prefs.get("navButtons", d.navButtons.toString()).toBoolean(),
        hotZone = Prefs.get("hotZone", d.hotZone.toString()).toFloatOrNull() ?: d.hotZone,
        animScale = Prefs.get("animScale", d.animScale.toString()).toFloatOrNull() ?: d.animScale,
        followFinger = Prefs.get("followFinger", d.followFinger.toString()).toBoolean(),
        turnSlop = Prefs.get("turnSlop", d.turnSlop.toString()).toFloatOrNull() ?: d.turnSlop,
        autoTurn = Prefs.get("autoTurn", d.autoTurn.toString()).toBoolean(),
        autoTurnSec = Prefs.get("autoTurnSec", d.autoTurnSec.toString()).toFloatOrNull() ?: d.autoTurnSec,
        volumeTurn = Prefs.get("volumeTurn", d.volumeTurn.toString()).toBoolean(),
        fontFamily = Prefs.get("fontFamily", d.fontFamily),
        fontWeight = Prefs.get("fontWeight", d.fontWeight),
        letterGap = Prefs.get("letterGap", d.letterGap.toString()).toFloatOrNull() ?: d.letterGap,
        hdrTop = Prefs.get("hdrTop", d.hdrTop.toString()).toFloatOrNull() ?: d.hdrTop,
        // 老版本只有一条「左右边距」hdrSide/ftrSide：升级过来时左右都按它起步
        hdrLeft = Prefs.get("hdrLeft", Prefs.get("hdrSide", d.hdrLeft.toString())).toFloatOrNull() ?: d.hdrLeft,
        hdrRight = Prefs.get("hdrRight", Prefs.get("hdrSide", d.hdrRight.toString())).toFloatOrNull() ?: d.hdrRight,
        hdrBottom = Prefs.get("hdrBottom", d.hdrBottom.toString()).toFloatOrNull() ?: d.hdrBottom,
        ftrTop = Prefs.get("ftrTop", d.ftrTop.toString()).toFloatOrNull() ?: d.ftrTop,
        ftrBottom = Prefs.get("ftrBottom", d.ftrBottom.toString()).toFloatOrNull() ?: d.ftrBottom,
        ftrLeft = Prefs.get("ftrLeft", Prefs.get("ftrSide", d.ftrLeft.toString())).toFloatOrNull() ?: d.ftrLeft,
        ftrRight = Prefs.get("ftrRight", Prefs.get("ftrSide", d.ftrRight.toString())).toFloatOrNull() ?: d.ftrRight,
        titleSize = Prefs.get("titleSize", d.titleSize.toString()).toFloatOrNull() ?: d.titleSize,
        titleWeight = Prefs.get("titleWeight", d.titleWeight.toString()).toIntOrNull() ?: d.titleWeight,
        titleGap = Prefs.get("titleGap", d.titleGap.toString()).toFloatOrNull() ?: d.titleGap,
        titleGapTop = Prefs.get("titleGapTop", d.titleGapTop.toString()).toFloatOrNull() ?: d.titleGapTop,
        sameTitleDrop = Prefs.get("sameTitleDrop", d.sameTitleDrop.toString()).toBoolean(),
        titleCenter = Prefs.get("titleCenter", d.titleCenter.toString()).toBoolean(),
        bodyItalic = Prefs.get("bodyItalic", d.bodyItalic.toString()).toBoolean(),
        markStyle = Prefs.get("markStyle", d.markStyle),
        markWeight = Prefs.get("markWeight", d.markWeight.toString()).toFloatOrNull() ?: d.markWeight,
        bodyColor = Prefs.get("bodyColor", d.bodyColor),
        titleColor = Prefs.get("titleColor", d.titleColor),
        // 老版本只有「标题居中」开关：升级过来时按它折成居左/居中
        titleAlign = Prefs.get(
            "titleAlign",
            if (Prefs.get("titleCenter", "true").toBoolean()) "center" else "left"
        ),
        hdrTone = Prefs.get("hdrTone", d.hdrTone),
        ftrTone = Prefs.get("ftrTone", d.ftrTone),
        lineTone = Prefs.get("lineTone", d.lineTone),
        cssEnabled = Prefs.get("cssEnabled", d.cssEnabled.toString()).toBoolean(),
        cssSource = Prefs.get("cssSource", "")
    )
}

fun saveSettings(s: ReaderSettings) {
    Prefs.put("fontSize", s.fontSize.toString())
    Prefs.put("lineHeight", s.lineHeight.toString())
    Prefs.put("margin", s.margin.toString())
    Prefs.put("indent", s.indent.toString())
    Prefs.put("justify", s.justify.toString())
    Prefs.put("paraGap", s.paraGap.toString())
    Prefs.put("hant", s.hant.toString())
    Prefs.put("theme", s.theme)
    Prefs.put("pageMode", s.pageMode)
    Prefs.put("bgDay", s.bgDay)
    Prefs.put("bgNight", s.bgNight)
    Prefs.put("bgGreen", s.bgGreen)
    Prefs.put("bgSepia", s.bgSepia)
    Prefs.put("bgGray", s.bgGray.toString())
    Prefs.put("bgDim", s.bgDim.toString())
    Prefs.put("bgDayColor", s.bgDayColor)
    Prefs.put("bgNightColor", s.bgNightColor)
    Prefs.put("headerOn", s.headerOn.toString())
    Prefs.put("headerLeft", s.headerLeft)
    Prefs.put("headerCenter", s.headerCenter)
    Prefs.put("headerRight", s.headerRight)
    Prefs.put("footerOn", s.footerOn.toString())
    Prefs.put("footerLeft", s.footerLeft)
    Prefs.put("footerCenter", s.footerCenter)
    Prefs.put("footerRight", s.footerRight)
    Prefs.put("headerLine", s.headerLine.toString())
    Prefs.put("footerLine", s.footerLine.toString())
    Prefs.put("hdrSize", s.hdrSize.toString())
    Prefs.put("ftrSize", s.ftrSize.toString())
    Prefs.put("padTop", s.padTop.toString())
    Prefs.put("padBottom", s.padBottom.toString())
    Prefs.put("padSide", s.padSide.toString())
    Prefs.put("padLeft", s.padLeft.toString())
    Prefs.put("padRight", s.padRight.toString())
    Prefs.put("eyeCare", s.eyeCare.toString())
    Prefs.put("cnLineBreak", s.cnLineBreak.toString())
    Prefs.put("navButtons", s.navButtons.toString())
    Prefs.put("hotZone", s.hotZone.toString())
    Prefs.put("animScale", s.animScale.toString())
    Prefs.put("followFinger", s.followFinger.toString())
    Prefs.put("turnSlop", s.turnSlop.toString())
    Prefs.put("autoTurn", s.autoTurn.toString())
    Prefs.put("autoTurnSec", s.autoTurnSec.toString())
    Prefs.put("volumeTurn", s.volumeTurn.toString())
    // 这三项以前漏了落盘：面板上换了字体/字重/字距，重开 App 又回默认
    Prefs.put("fontFamily", s.fontFamily)
    Prefs.put("fontWeight", s.fontWeight)
    Prefs.put("letterGap", s.letterGap.toString())
    // 页眉页脚各自的四边距与标题排版
    Prefs.put("hdrTop", s.hdrTop.toString())
    Prefs.put("hdrLeft", s.hdrLeft.toString())
    Prefs.put("hdrRight", s.hdrRight.toString())
    Prefs.put("hdrBottom", s.hdrBottom.toString())
    Prefs.put("ftrTop", s.ftrTop.toString())
    Prefs.put("ftrBottom", s.ftrBottom.toString())
    Prefs.put("ftrLeft", s.ftrLeft.toString())
    Prefs.put("ftrRight", s.ftrRight.toString())
    Prefs.put("titleSize", s.titleSize.toString())
    Prefs.put("titleWeight", s.titleWeight.toString())
    Prefs.put("titleGap", s.titleGap.toString())
    Prefs.put("titleGapTop", s.titleGapTop.toString())
    Prefs.put("sameTitleDrop", s.sameTitleDrop.toString())
    Prefs.put("titleCenter", s.titleCenter.toString())
    Prefs.put("bodyItalic", s.bodyItalic.toString())
    Prefs.put("markStyle", s.markStyle)
    Prefs.put("markWeight", s.markWeight.toString())
    Prefs.put("bodyColor", s.bodyColor)
    Prefs.put("titleColor", s.titleColor)
    Prefs.put("titleAlign", s.titleAlign)
    Prefs.put("hdrTone", s.hdrTone)
    Prefs.put("ftrTone", s.ftrTone)
    Prefs.put("lineTone", s.lineTone)
    Prefs.put("cssEnabled", s.cssEnabled.toString())
    Prefs.put("cssSource", s.cssSource)
    SettingsBus.bump()
}

/**
 * 排版设置的全局版本号：只要 saveSettings 落过一次盘就 +1。
 * 主界面据此把内存里那份 ReaderSettings 重新读一遍——否则「外观」页（字体、纸色、
 * 字号）改完只写进了 Prefs，阅读页拿到的还是进 App 时读的旧一份，改了像没改。
 */
/**
 * 阅读界面面板开着没有：面板浮起时阅读页的顶栏、底栏先退场，
 * 别跟面板抢地方（参考项目里也是这样）。
 */
object ReaderPanel {
    var open by mutableStateOf(false)
    var sub by mutableStateOf<String?>(null)
}
object SettingsBus {
    var version by mutableStateOf(0)
        private set

    fun bump() {
        version++
    }
}

/** 页眉页脚每个槽能放的信息 */
val slotOptions = listOf("无", "书名", "章节", "页码", "进度", "时间", "电量")

fun nextSlot(v: String): String {
    val i = slotOptions.indexOf(v)
    return slotOptions[(i + 1) % slotOptions.size]
}

/**
 * 自带 CSS 样式解析结果：只认阅读器能落地的排版属性，其余忽略。
 * 单位：字号/字距按 sp；行距/段距按相对行高倍数；颜色取 #RRGGBB / #AARRGGBB / rgb()；
 * 对齐取 left/center/right/justify；首行缩进是字数（全角）。
 */
data class CssOverrides(
    val fontSize: Float? = null,
    val lineHeight: Float? = null,
    val letterSpacing: Float? = null,
    val fontWeight: String? = null,
    val color: String? = null,
    val textAlign: String? = null,
    val textIndent: Float? = null,
    val paraGap: Float? = null
)

private fun cssTrim(v: String): String = v.trim().removeSuffix(";").trim()

/** 把一个声明块（`body { ... }` 里那串）解析成覆写项；不认的属性跳过 */
private fun parseDeclarations(block: String, out: CssOverridesBuilder) {
    block.split(';').forEach { raw ->
        val idx = raw.indexOf(':')
        if (idx <= 0) return@forEach
        val prop = raw.substring(0, idx).trim().lowercase()
        val value = cssTrim(raw.substring(idx + 1))
        if (value.isEmpty()) return@forEach
        when (prop) {
            "font-size" -> out.fontSize = value.toCssSp()
            "line-height", "line-height:" -> out.lineHeight = value.toCssNumber()
            "letter-spacing" -> out.letterSpacing = value.toCssSp()
            "font-weight" -> out.fontWeight = when {
                value.lowercase() in listOf("light", "300", "400", "500") -> "light"
                value.lowercase() in listOf("bold", "600", "700", "800", "900") -> "bold"
                else -> "normal"
            }
            "color" -> out.color = value
            "text-align", "align" -> out.textAlign = value.lowercase()
            "text-indent" -> out.textIndent = value.toCssNumber()
            "margin-bottom", "paragraph-gap", "para-gap" -> out.paraGap = value.toCssNumber()
        }
    }
}

/** 形如 18 / 18px / 18sp 的纯长度，取数字 */
private fun String.toCssSp(): Float? = Regex("(-?[0-9.]+)").find(this)?.groupValues?.get(1)?.toFloatOrNull()
private fun String.toCssNumber(): Float? = Regex("(-?[0-9.]+)").find(this)?.groupValues?.get(1)?.toFloatOrNull()

/**
 * 解析用户写的样式表。选择器取通用的 `body` / `.body` / `p` / `正文`；
 * 多条规则合并，后出现的覆盖前面。注释（/* */）先剥掉。
 */
fun parseCssSource(css: String): CssOverrides {
    val b = CssOverridesBuilder()
    if (css.isBlank()) return b.build()
    // 剥块注释和行注释
    val clean = css.replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("(^|\\n)\\s*//.*"), "$1")
    // 按 `选择器 { 声明 }` 切
    val ruleRe = Regex("([^{}]+)\\{([^{}]*)\\}", RegexOption.DOT_MATCHES_ALL)
    ruleRe.findAll(clean).forEach { m ->
        val selector = m.groupValues[1].trim().lowercase()
        val want = selector.split(',').any {
            val s = it.trim()
            s == "body" || s == ".body" || s == "p" || s == "正文" || s == "novel"
        }
        if (want) parseDeclarations(m.groupValues[2], b)
    }
    return b.build()
}

private class CssOverridesBuilder {
    var fontSize: Float? = null
    var lineHeight: Float? = null
    var letterSpacing: Float? = null
    var fontWeight: String? = null
    var color: String? = null
    var textAlign: String? = null
    var textIndent: Float? = null
    var paraGap: Float? = null
    fun build() = CssOverrides(
        fontSize, lineHeight, letterSpacing, fontWeight, color, textAlign, textIndent, paraGap
    )
}

fun paragraphsOf(body: String, indent: Boolean): List<String> {
    val cleaned = body.replace("\r\n", "\n").trim()
    return cleaned.split(Regex("\n\\s*\n")).map { p ->
        p.split("\n").joinToString("") { it.trim() }.trim()
    }.filter { it.isNotEmpty() }
        .map { if (indent) "　　$it" else it }
}

fun paginate(paras: List<String>, charsPerPage: Int): List<String> {
    if (paras.isEmpty() || charsPerPage <= 20) return listOf(paras.joinToString("\n"))
    val pages = mutableListOf<String>()
    var sb = StringBuilder()
    for (p in paras) {
        if (sb.isNotEmpty() && sb.length + p.length + 1 > charsPerPage) {
            pages.add(sb.toString()); sb = StringBuilder()
        }
        if (p.length > charsPerPage) {
            if (sb.isNotEmpty()) { pages.add(sb.toString()); sb = StringBuilder() }
            var i = 0
            while (i < p.length) {
                val end = minOf(i + charsPerPage, p.length)
                pages.add(p.substring(i, end)); i = end
            }
            continue
        }
        if (sb.isNotEmpty()) sb.append("\n")
        sb.append(p)
    }
    if (sb.isNotEmpty()) pages.add(sb.toString())
    return if (pages.isEmpty()) listOf("") else pages
}

fun nowHm(): String {
    val t = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
}

/** 4.3 万字 / 4,160 字 */
fun fmtChars(n: Long): String = when {
    n >= 10000 -> "${(n / 1000.0).roundToInt() / 10.0} 万字"
    n >= 1000 -> "${(n / 100.0).roundToInt() / 10.0} 千字"
    else -> "$n 字"
}

fun fmtCharsShort(n: Int): String = when {
    n >= 10000 -> "${(n / 1000.0).roundToInt() / 10.0} 万"
    else -> "$n"
}

/** 阅读页页脚：时间 / 页码进度 / 电量 */
@Composable
fun StatusLine(pageText: String, theme: String, modifier: Modifier = Modifier) {
    val bat = batteryPercent()
    val tint = inkColor(theme).copy(alpha = 0.5f)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(nowHm(), color = tint, fontSize = 11.sp)
        Text(pageText, color = tint, fontSize = 11.sp)
        Text(if (bat >= 0) "$bat%" else "", color = tint, fontSize = 11.sp)
    }
}


/** 运行日志弹窗，"我的"页和阅读设置里的「更多」共用。 */
@Composable
fun LogDialog(theme: String, onClose: () -> Unit) {
    val night = theme == "night"
    val ink = inkColor(theme)
    val card = if (night) Color(0xFF211F1D) else Jin.card
    var logTip by remember { mutableStateOf("") }
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    Dialog(onDismissRequest = onClose) {
        Surface(color = card, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("运行日志", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink)
                Text("翻页耗时、帧率、加载失败都记在这里", fontSize = 11.sp, color = ink.copy(alpha = 0.45f),
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 400.dp)
                        .background(ink.copy(alpha = 0.04f), RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState()).padding(10.dp)
                ) {
                    Text(AppLog.dump(), fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                        color = ink.copy(alpha = 0.82f), lineHeight = 15.sp)
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(logTip, fontSize = 10.sp, color = emberOf(theme), modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        val txt = AppLog.dump()
                        clip.setText(AnnotatedString(txt))
                        logTip = "已复制 ${txt.lineSequence().count()} 行"
                    }) {
                        Text("复制", fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        logTip = if (AppLog.export()) "已导出到 log/app.log" else "导出失败"
                    }) {
                        Text("导出到文件", fontSize = 12.sp)
                    }
                    TextButton(onClick = { AppLog.clear(); onClose() }) {
                        Text("清空", fontSize = 12.sp, color = emberOf(theme))
                    }
                    TextButton(onClick = onClose) {
                        Text("关闭", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotChip(label: String, value: String, theme: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ink = inkColor(theme)
    val sel = value != "无"
    Column(
        modifier
            .background(if (sel) ink.copy(alpha = 0.07f) else Color.Transparent, RoundedCornerShape(10.dp))
            .border(1.dp, if (sel) emberOf(theme).copy(alpha = 0.3f) else ink.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 12.sp, color = if (sel) ink else ink.copy(alpha = 0.45f), maxLines = 1)
        Text(label, fontSize = 9.sp, color = ink.copy(alpha = 0.4f))
    }
}

@Composable
private fun SliderRow(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    ink: Color, soft: Color, onChange: (Float) -> Unit
) {
    Row(
        Modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = soft, modifier = Modifier.width(40.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${value.toInt()}", fontSize = 11.sp, color = soft, modifier = Modifier.width(26.dp), textAlign = TextAlign.End)
    }
}

/** 参考图那种：独立白卡 + 左标题 + 右侧值/箭头 */
@Composable
private fun SettingRow(
    title: String,
    theme: String,
    card: Color,
    value: String,
    onClick: () -> Unit
) {
    val ink = inkColor(theme)
    Surface(color = card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable { onClick() }.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 14.sp, color = ink, modifier = Modifier.weight(1f))
            Text(value, fontSize = 13.sp, color = ink.copy(alpha = 0.5f))
            Spacer(Modifier.width(6.dp))
            Text("›", fontSize = 15.sp, color = ink.copy(alpha = 0.35f))
        }
    }
}

@Composable
private fun SettingEntry(
    title: String,
    subtitle: String,
    ink: Color,
    card: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = card, shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth().height(74.dp)
    ) {
        Row(
            Modifier.fillMaxSize().clickable { onClick() }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title, fontSize = 14.sp, color = ink,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle, fontSize = 10.sp, color = ink.copy(alpha = 0.45f),
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            Text("›", fontSize = 15.sp, color = ink.copy(alpha = 0.35f), modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    theme: String,
    card: Color,
    onChange: (Boolean) -> Unit
) {
    val ink = inkColor(theme)
    Surface(color = card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, color = ink)
                Text(subtitle, fontSize = 10.sp, color = ink.copy(alpha = 0.45f))
            }
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                modifier = Modifier.scale(0.85f),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = emberOf(theme),
                    uncheckedThumbColor = Color(0xFFD8D2C6),
                    uncheckedTrackColor = ink.copy(alpha = 0.12f),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun StepButton(label: String, ink: Color, onClick: () -> Unit) {    Box(
        Modifier.size(32.dp).background(ink.copy(alpha = 0.06f), RoundedCornerShape(999.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 15.sp, color = ink.copy(alpha = 0.8f)) }
}

@Composable
private fun BgSlot(
    label: String,
    path: String,
    theme: String,
    active: Boolean,
    onPick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bmp = remember(path) { if (path.isBlank()) null else loadImageAt(path) }
    val ink = inkColor(theme)
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().height(64.dp)
                .background(paperColor(theme), RoundedCornerShape(12.dp))
                .border(if (active) 2.dp else 1.dp,
                    if (active) emberOf(theme) else ink.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                .clickable { onPick() },
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp, contentDescription = label,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(RoundedCornerShape(12.dp))
                )
            } else {
                Text("＋", fontSize = 16.sp, color = ink.copy(alpha = 0.45f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, fontSize = 11.sp,
                color = if (active) emberOf(theme) else ink.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f), maxLines = 1
            )
            if (path.isNotBlank()) {
                Text("清除", fontSize = 10.sp, color = emberOf(theme), modifier = Modifier.clickable { onClear() })
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, theme: String) {
    Text(text, fontSize = 12.sp, color = softInk(theme))
}

@Composable
fun Chip(text: String, selected: Boolean, theme: String, onClick: () -> Unit) {
    val e = emberOf(theme)
    Box(
        modifier = Modifier
            .background(if (selected) e else inkColor(theme).copy(alpha = 0.06f), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text, fontSize = 13.sp,
            color = if (selected) Color(0xFFFFFBF4) else inkColor(theme).copy(alpha = 0.8f)
        )
    }
}

/** 翻页方式的中文名 */
fun pagemodeName(m: String): String = when (m) {
    "cover" -> "覆盖"
    "slide" -> "滑动"
    "flip" -> "仿真"
    // 老版本的 iOS / Google 仿真变体已并入「仿真」，名称不再单列
    "ios" -> "仿真"
    "google" -> "仿真"
    "parallax" -> "视差"
    "scroll" -> "滚动"
    "fade" -> "渐变"
    "none" -> "无动画"
    else -> m
}

fun fontName(f: String): String = when (f) {
    "serif" -> "衬线"
    "sans" -> "黑体"
    "mono" -> "等宽"
    "kai" -> "文楷"
    "user" -> userFontName()
    else -> f
}

fun weightName(w: String): String = when (w) {
    "light" -> "细"
    "normal" -> "常规"
    "bold" -> "中黑"
    else -> w
}

/** 信息页的一行：左标签 右值，不带箭头 */
@Composable
private fun PlainLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = Color(0xFF8A8377))
        Spacer(Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = Color(0xFF3A342C))
    }
}

/** 步进一行：标签 + 「− 值 +」。边距、标题字号/段距都用它 */
@Composable
private fun PadRow(label: String, value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = Jin.ink.copy(alpha = 0.7f), modifier = Modifier.width(48.dp))
        StepCircle("−", value > min) { onChange((value - 1f).coerceAtLeast(min)) }
        Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) {
            Text("${value.toInt()}", fontSize = 13.sp, color = Jin.ink)
        }
        StepCircle("+", value < max) { onChange((value + 1f).coerceAtMost(max)) }
        Spacer(Modifier.weight(1f))
        Text(
            "dp", fontSize = 10.sp, color = Jin.inkFaint
        )
    }
}

/** 更多页的一行入口 */
@Composable
private fun MoreRow(title: String, sub: String, ink: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = ink)
            if (sub.isNotBlank()) {
                Text(sub, fontSize = 11.sp, color = ink.copy(alpha = 0.45f), modifier = Modifier.padding(top = 2.dp))
            }
        }
        Text("›", fontSize = 17.sp, color = ink.copy(alpha = 0.32f))
    }
}
