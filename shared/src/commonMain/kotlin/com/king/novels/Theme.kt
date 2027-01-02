package com.king.novels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 全站皮肤：白天 / 黑夜两套底色 + 四支主题色 + 三种纸色。
 * 值都挂在 Skin 上，Jin 只做转发——所有老代码里写死的 Jin.paper / Jin.ember
 * 不用改一行就跟着皮肤走；Skin 里是 mutableStateOf，切换时会自动重绘。
 */
object Skin {
    // 主题模式：跟随系统 / 浅色 / 深色（参考项目 ThemeModeSelector 的 0/1/2）
    var mode by mutableStateOf(readStr("skinMode", if (readBool("skinDark", false)) "dark" else "light"))
        private set
    /** 是否深色：跟随系统时读系统配置（改系统深浅色后重进 App 生效） */
    val dark: Boolean
        get() = when (mode) {
            "dark" -> true
            "light" -> false
            else -> runCatching { systemDark() }.getOrDefault(false)
        }
    var accentKey by mutableStateOf(readStr("skinAccent", "ember"))
        private set
    /** 自定义主题色（accentKey == "custom" 时用），存 #RRGGBB */
    var customAccent by mutableStateOf(readStr("skinAccentCustom", "#A63F2B"))
        private set
    var paperKey by mutableStateOf(readStr("skinPaper", "paper"))
        private set
    /** 纯黑深色模式：夜纸压到 #000000，卡片 #0B0B0B */
    var pureBlack by mutableStateOf(readBool("skinPureBlack", false))
    /** 卡片背景不透明度 0.55–1.0（参考「容器背景不透明度」） */
    var cardAlpha by mutableStateOf(readStr("skinCardAlpha", "1").toFloatOrNull()?.coerceIn(0.55f, 1f) ?: 1f)
    /** 扁平化界面：分组直角、去边线 */
    var flat by mutableStateOf(readBool("skinFlat", false))
    /** 设置分组圆角（关掉＝直角外轮廓，参考 SplicedColumnGroup） */
    var sectionCorner by mutableStateOf(readBool("skinSectionCorner", true))
    /** 显示设置分隔线 */
    var showDivider by mutableStateOf(readBool("skinDivider", true))
    /** 护眼：全局暖色蒙层 */
    var warm by mutableStateOf(readBool("skinWarm", false))
    /** 全站界面背景图：白天 / 夜间各一张，按当前深浅模式取 [uiBg] */
    var uiBgDay by mutableStateOf(readStr("uiBgDay", ""))
    var uiBgNight by mutableStateOf(readStr("uiBgNight", ""))
    val uiBg: String get() = if (dark) uiBgNight else uiBgDay
    /** 主题风格（照参考「外观 · 主题风格」）。只有 Material Design 真正落地，
     *  其余四种先在菜单里登记、选了不生效 */
    var styleKey by mutableStateOf(readStr("skinStyle", "material"))
        private set

    private fun readBool(k: String, d: Boolean) = runCatching { Prefs.get(k, d.toString()).toBoolean() }.getOrDefault(d)
    private fun readStr(k: String, d: String) = runCatching { Prefs.get(k, d) }.getOrDefault(d)

    fun applyMode(v: String) {
        mode = v
        Prefs.put("skinMode", v)
        Prefs.put("skinDark", (v == "dark").toString())
        AppLog.i("skin", "主题模式 → ${if (v == "auto") "跟随系统" else if (v == "dark") "深色" else "浅色"}")
    }

    /** 老调用：true = 深色 */
    fun switchMode(v: Boolean) = applyMode(if (v) "dark" else "light")

    fun chooseAccent(v: String) {
        accentKey = v
        Prefs.put("skinAccent", v)
        AppLog.i("skin", "主题色 → $v")
    }

    fun chooseCustomAccent(hex: String) {
        val h = if (hex.startsWith("#")) hex else "#$hex"
        customAccent = h
        accentKey = "custom"
        Prefs.put("skinAccentCustom", h)
        Prefs.put("skinAccent", "custom")
        AppLog.i("skin", "自定义主题色 → $h")
    }

    fun choosePaper(v: String) {
        paperKey = v
        Prefs.put("skinPaper", v)
        AppLog.i("skin", "纸色 → $v")
    }

    fun applyPureBlack(v: Boolean) { pureBlack = v; Prefs.put("skinPureBlack", v.toString()); AppLog.i("skin", "纯黑深色 = $v") }
    fun applyCardAlpha(v: Float) { cardAlpha = v.coerceIn(0.55f, 1f); Prefs.put("skinCardAlpha", cardAlpha.toString()); }
    fun applyFlat(v: Boolean) { flat = v; Prefs.put("skinFlat", v.toString()); AppLog.i("skin", "扁平化界面 = $v") }
    fun applySectionCorner(v: Boolean) { sectionCorner = v; Prefs.put("skinSectionCorner", v.toString()); }
    fun applyShowDivider(v: Boolean) { showDivider = v; Prefs.put("skinDivider", v.toString()); }
    fun applyWarm(v: Boolean) { warm = v; Prefs.put("skinWarm", v.toString()); AppLog.i("skin", "护眼蒙层 = $v") }
    fun applyUiBg(day: String, night: String) {
        uiBgDay = day; uiBgNight = night
        Prefs.put("uiBgDay", day); Prefs.put("uiBgNight", night)
        AppLog.i("skin", "全站背景图 day=${if (day.isBlank()) "无" else "有"} night=${if (night.isBlank()) "无" else "有"}")
    }

    fun chooseStyle(v: String) {
        styleKey = v
        Prefs.put("skinStyle", v)
        AppLog.i("skin", "主题风格 → $v")
    }

    /** 自定义主题色解成 Color（"#RRGGBB" 存盘，解析不了退朱红） */
    val customColor: Color
        get() = runCatching {
            Color(0xFF000000L or customAccent.removePrefix("#").toLong(16))
        }.getOrDefault(Color(0xFFA63F2B))

    // 底色
    val paper: Color
        get() = when {
            dark -> if (pureBlack) Color(0xFF000000) else Color(0xFF151312)
            paperKey == "moon" -> Color(0xFFF2F3F0)
            paperKey == "sepia" -> Color(0xFFEFE3CE)
            else -> Color(0xFFF6F1E7)
        }
    val paperDeep: Color
        get() = if (dark) (if (pureBlack) Color(0xFF0B0B0B) else Color(0xFF1D1A17)) else paper.copy(alpha = 0.92f)
    val card: Color
        get() {
            val base = if (dark) (if (pureBlack) Color(0xFF0B0B0B) else Color(0xFF211E1B)) else Color(0xFFFFFDF8)
            return if (cardAlpha >= 0.999f) base else base.copy(alpha = cardAlpha)
        }

    // 字色
    val ink: Color
        get() = if (dark) Color(0xFFD4CCC1) else Color(0xFF1F1D1A)
    val inkSoft: Color
        get() = if (dark) Color(0xFFA39A8E) else Color(0xFF6B635B)
    val inkFaint: Color
        get() = if (dark) Color(0xFF7C746A) else Color(0xFF8C837A)
    val hairline: Color
        get() = if (dark) Color(0x33FFFFFF) else Color(0x1F1F1D1A)

    /** 分组/卡片圆角：扁平化或关掉分组圆角时变直角 */
    val radiusSection: Dp
        get() = if (flat || !sectionCorner) 0.dp else 16.dp

    // 主题色：走「外观」页那排色轮（AppPalettes）；老的四支（靛青/松绿/秋金）保留兼容
    val ember: Color
        get() {
            AppPalettes.firstOrNull { it.key == accentKey }?.let { p ->
                if (p.dynamic) return dynamicAccent(if (dark) p.night else p.day)
                if (p.key == "custom") return if (dark) customColor.lighten(0.22f) else customColor
                return if (dark) p.night else p.day
            }
            return when (accentKey) {
                "indigo" -> if (dark) Color(0xFF7FA2CC) else Color(0xFF2F4E75)
                "pine" -> if (dark) Color(0xFF77B18E) else Color(0xFF3E6B4F)
                "gold" -> if (dark) Color(0xFFD3AE68) else Color(0xFF9A7420)
                "custom" -> if (dark) customColor.lighten(0.22f) else customColor
                else -> if (dark) Color(0xFFC75A43) else Color(0xFFA63F2B)
            }
        }
    val emberSoft: Color get() = ember.copy(alpha = 0.08f)
    val emberLine: Color get() = ember.copy(alpha = 0.30f)
    val gold: Color get() = if (dark) Color(0xFFD3AE68) else Color(0xFFC8A25A)
    val ok: Color get() = if (dark) Color(0xFF77B18E) else Color(0xFF3E6B4F)
    val white: Color get() = card
}

/** 「纸与烬」设计变量：颜色全部转发到 Skin，切皮肤时整站跟着变 */
object Jin {
    val paper: Color get() = Skin.paper
    val paperDeep: Color get() = Skin.paperDeep
    val card: Color get() = Skin.card
    val ink: Color get() = Skin.ink
    val inkSoft: Color get() = Skin.inkSoft
    val inkFaint: Color get() = Skin.inkFaint
    val ember: Color get() = Skin.ember
    val emberSoft: Color get() = Skin.emberSoft
    val emberLine: Color get() = Skin.emberLine
    val gold: Color get() = Skin.gold
    val ok: Color get() = Skin.ok
    val hairline: Color get() = Skin.hairline
    val white: Color get() = Skin.white

    val serif = FontFamily.Serif
    val sans = FontFamily.SansSerif

    val sideWidth = 280.dp
    val measure = 700.dp
    val radiusCard = 16.dp
    val radiusPill = 999.dp
}

/**
 * 阅读纸色：五套内置纸样（素纸/青简/旧书/月白/松烟）各一副日/夜色，
 * 取值统一走 [Papers]，跟全站皮肤分开。theme 只管白天还是夜里。
 *
 * 主题（或内置纸样）自己设过「背景颜色」时优先用那个色 —— 这就是长按主题里
 * 那两颗色块的落点，各套各存，不会互相串。
 */
fun paperColor(theme: String): Color {
    val custom = Prefs.get(if (theme == "night") "bgNightColor" else "bgDayColor", "")
    return colorOfHex(custom) ?: Papers.bg(theme)
}

/** "#AARRGGBB" / "#RRGGBB" → Color；认不出就 null，调用方自己退默认 */
fun colorOfHex(hex: String): Color? {
    val s = hex.trim().removePrefix("#")
    val v = s.toLongOrNull(16) ?: return null
    return when (s.length) {
        8 -> Color(v)
        6 -> Color(0xFF000000L or v)
        else -> null
    }
}

/** Color → "#AARRGGBB"（面板里显示与写盘都用这个格式，跟参考项目一样） */
fun hexOfColor(c: Color): String {
    val a = (c.alpha * 255f).toInt().coerceIn(0, 255)
    val r = (c.red * 255f).toInt().coerceIn(0, 255)
    val g = (c.green * 255f).toInt().coerceIn(0, 255)
    val b = (c.blue * 255f).toInt().coerceIn(0, 255)
    return "#" + listOf(a, r, g, b).joinToString("") { it.toString(16).uppercase().padStart(2, '0') }
}

fun inkColor(theme: String): Color = Papers.ink(theme)

fun softInk(theme: String): Color = inkColor(theme).copy(alpha = 0.55f)

fun emberOf(theme: String): Color = if (theme == "night") Color(0xFFC75A43) else Jin.ember

/** 正文可选的颜色；夜间一律往白提亮，别让深色字糊在夜纸上 */
fun bodyInkOf(theme: String, key: String): Color {
    val base = inkColor(theme)
    if (key.isBlank() || key == "ink") return base
    val c = when (key) {
        "gray" -> Color(0xFF54504C)
        "brown" -> Color(0xFF6B4A2F)
        "green" -> Color(0xFF3E5B45)
        "blue" -> Color(0xFF2F4E75)
        else -> return base
    }
    return if (theme == "night") c.lighten(0.55f) else c
}

fun Color.lighten(amount: Float): Color {
    val a = amount.coerceIn(0f, 1f)
    return Color(
        red = red + (1f - red) * a,
        green = green + (1f - green) * a,
        blue = blue + (1f - blue) * a,
        alpha = alpha
    )
}

/** 标题颜色：默认用纸样自带的标题墨色（比正文深/亮一档，不再靠透明度压） */
fun titleInkOf(theme: String, key: String): Color =
    if (key.isBlank() || key == "ink") Papers.title(theme)
    else bodyInkOf(theme, key).copy(alpha = 0.85f)

/** 去色矩阵：amount 0 = 原色，1 = 完全灰 */
fun grayMatrix(amount: Float): ColorMatrix {
    val s = 1f - amount.coerceIn(0f, 1f)
    val r = 0.2126f * (1f - s)
    val g = 0.7152f * (1f - s)
    val b = 0.0722f * (1f - s)
    return ColorMatrix(
        floatArrayOf(
            r + s, g, b, 0f, 0f,
            r, g + s, b, 0f, 0f,
            r, g, b + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

/* ─────────────── 外观 · 主题色轮（照参考 App 的主题色） ─────────────── */

/**
 * 一支主题色：key 存盘、name 是色轮上那行字、day / night 是同一支色在两种模式下的取值。
 * dynamic = 动态取色，跟随系统壁纸（Android 12+ 读 system_accent1_500）。
 */
class AppPalette(
    val key: String,
    val name: String,
    val day: Color,
    val night: Color,
    val dynamic: Boolean = false
)

/** 色轮顺序照参考：动态取色、草野、柠檬、黑白、晴空、千禧年、隐海修会、乐队、自定义。
 *  朱红是这套皮肤原本的主色，留在第二位，不然默认配色在轮子上没有对应格子 */
val AppPalettes = listOf(
    AppPalette("dynamic", "动态取色", Color(0xFF7A5590), Color(0xFFC9A6F0), dynamic = true),
    AppPalette("ember", "朱红", Color(0xFFA63F2B), Color(0xFFC75A43)),
    AppPalette("grass", "草野", Color(0xFF2F6B57), Color(0xFF8CCFB8)),
    AppPalette("lemon", "柠檬", Color(0xFF8A7418), Color(0xFFE0CE6A)),
    AppPalette("mono", "黑白", Color(0xFF3A3A3A), Color(0xFFE6E6E6)),
    AppPalette("sky", "晴空", Color(0xFF2F5E9E), Color(0xFFA6C2F0)),
    AppPalette("millennium", "千禧年", Color(0xFF6B5B8E), Color(0xFFC9B8F0)),
    AppPalette("abyss", "隐海修会", Color(0xFF1F5E6B), Color(0xFF7FC4CE)),
    AppPalette("band", "乐队", Color(0xFFB03A5B), Color(0xFFF08CA8)),
    AppPalette("custom", "自定义", Color(0xFFA63F2B), Color(0xFFC75A43))
)

fun paletteName(key: String): String = AppPalettes.firstOrNull { it.key == key }?.name ?: "朱红"

/** 系统动态色只读一次：读资源有分量，别在每帧重绘里反复取 */
private var dynAccentCache: Int? = null

/** 动态取色：Android 12+ 取系统壁纸色，拿不到就退回 fallback */
fun dynamicAccent(fallback: Color): Color {
    val argb = dynAccentCache ?: runCatching { systemAccentColor() }.getOrDefault(0)
        .also { dynAccentCache = it }
    if (argb == 0) return fallback
    val c = Color(argb)
    return if (Skin.dark) c.lighten(0.28f) else c
}

/** 混色：t=0 是 a，t=1 是 b（色轮那半圆用它把主色调淡一档） */
fun mixColor(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k
    )
}
