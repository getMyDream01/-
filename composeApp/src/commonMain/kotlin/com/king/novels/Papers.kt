package com.king.novels

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas as GfxCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.random.Random

/**
 * 内置阅读纸样：五套，各自一套日/夜双色。
 *
 * 纸面一律低噪、弱纹理（1% 上下的透明），不做图案、不做山水人物边框——
 * 目的只是让纸"有纸的质感"，绝不能抢正文。
 *
 * 这里是阅读页纸色/墨色/标题色的唯一来源：
 * [paperColor] / [inkColor] / [titleInkOf] 都从这里取，改一处全站跟着变。
 */
object Papers {

    /** 纸纹类型：宣纸纤维 / 水墨晕 / 旧纸斑点 / 纯色 / 细颗粒 */
    enum class Grain { FIBER, WASH, SPECK, NONE, FINE }

    data class P(
        val id: String,
        val name: String,
        val dayBg: Long, val dayInk: Long, val dayTitle: Long,
        val nightBg: Long, val nightInk: Long, val nightTitle: Long,
        val grain: Grain
    )

    val all: List<P> = listOf(
        // 素纸：米白纸，正文近墨褐，标题再深一档；底纹极淡宣纸纤维
        P("suzhi", "素纸",
            0xFFF7F1E3, 0xFF2B2620, 0xFF1F1A14,
            0xFF161310, 0xFFC9BFB0, 0xFFE2D8C8, Grain.FIBER),
        // 青简：淡青灰，冷调；夜是墨青；底纹极淡水墨晕
        P("qingjian", "青简",
            0xFFEEF3F0, 0xFF24302B, 0xFF18211D,
            0xFF111A17, 0xFFB9CBC3, 0xFFD6E4DD, Grain.WASH),
        // 旧书：泛黄旧纸；夜是暗棕；底纹轻微旧纸斑点
        P("jiushu", "旧书",
            0xFFF3E7D0, 0xFF3A2C1C, 0xFF2A1F13,
            0xFF1B140D, 0xFFCBB79C, 0xFFE6D3B8, Grain.SPECK),
        // 月白：冷白；夜是蓝黑；纯色不加纹理
        P("yuebai", "月白",
            0xFFF4F6F7, 0xFF20262A, 0xFF14191C,
            0xFF101418, 0xFFB8C2CC, 0xFFD8E2EC, Grain.NONE),
        // 松烟：浅灰绿；夜是炭黑；底纹极细颗粒
        P("songyan", "松烟",
            0xFFF1F2EC, 0xFF2C2E28, 0xFF1E201B,
            0xFF151613, 0xFFC4C6BD, 0xFFDEE0D6, Grain.FINE)
    )

    private const val KEY = "readPaper"

    /** 当前选中的纸样（跟 theme 的 day/night 正交：一套纸样管日夜两副色） */
    var id by mutableStateOf(runCatching { Prefs.get(KEY, "suzhi") }.getOrDefault("suzhi"))
        private set

    val cur: P get() = byId(id)

    fun byId(v: String): P = all.firstOrNull { it.id == v } ?: all[0]

    fun choose(v: String) {
        val p = all.firstOrNull { it.id == v } ?: return
        id = p.id
        Prefs.put(KEY, p.id)
        // 这套纸样自己改过底色/背景图就一起换上（各套各存，不会串）
        PaperLook.push(p.id)
        AppLog.i("paper", "阅读纸样 → ${p.name}")
    }

    /** 有别的路径直接改写了 Prefs（应用主题、恢复备份）之后，把内存状态跟盘对齐 */
    fun sync() {
        id = byId(runCatching { Prefs.get(KEY, "suzhi") }.getOrDefault("suzhi")).id
    }

    /**
     * 按阅读 theme 键取纸样。
     * 老版本还有 sepia / green 两个键，留着做兼容：sepia → 旧书，green → 青简，
     * 其余（day / night）用当前选中的那套。
     */
    fun pick(theme: String): P = when (theme) {
        "sepia" -> byId("jiushu")
        "green" -> byId("qingjian")
        else -> cur
    }

    fun isNight(theme: String): Boolean = theme == "night"

    fun bg(theme: String): Color =
        if (isNight(theme)) Color(pick(theme).nightBg) else Color(pick(theme).dayBg)

    fun ink(theme: String): Color =
        if (isNight(theme)) Color(pick(theme).nightInk) else Color(pick(theme).dayInk)

    fun title(theme: String): Color =
        if (isNight(theme)) Color(pick(theme).nightTitle) else Color(pick(theme).dayTitle)

    fun grainOf(theme: String): Grain = pick(theme).grain
}

/**
 * 纸纹绘制：全部落在 1% 上下，最浓不超过 1.2%——是"纸受了点潮/有点纤维"，
 * 不是花纹。夜间用暖白颗粒，白天用墨褐颗粒，免得在深纸上糊成一块灰。
 *
 * 用定值随机种子，同一套纸样每次画出来的纹一致，翻页时不会「沙沙地跳」。
 */
fun DrawScope.drawPaperGrain(p: Papers.P, night: Boolean) {
    if (p.grain == Papers.Grain.NONE) return
    val w = size.width
    val h = size.height
    if (w < 8f || h < 8f) return
    val rnd = Random(0x5A17 + p.id.hashCode() + if (night) 97 else 31)
    val tint = if (night) Color(0xFFE6DCCB) else Color(0xFF2B2620)

    when (p.grain) {
        Papers.Grain.FIBER -> {
            // 宣纸纤维：短横丝 + 少量竖丝，只压 0.4%–1.0%
            val count = ((w * h) / 2600f).toInt().coerceIn(320, 900)
            repeat(count) {
                val x = rnd.nextFloat() * w
                val y = rnd.nextFloat() * h
                val len = 5f + rnd.nextFloat() * 38f
                val a = 0.004f + rnd.nextFloat() * 0.006f
                drawLine(
                    color = tint.copy(alpha = a),
                    start = Offset(x, y),
                    end = Offset(x + len, y + (rnd.nextFloat() - 0.5f) * 1.2f),
                    strokeWidth = 0.6f + rnd.nextFloat() * 0.6f
                )
            }
            repeat(count / 14) {
                val x = rnd.nextFloat() * w
                val y = rnd.nextFloat() * h
                val len = 4f + rnd.nextFloat() * 20f
                drawLine(
                    color = tint.copy(alpha = 0.004f + rnd.nextFloat() * 0.004f),
                    start = Offset(x, y),
                    end = Offset(x, y + len),
                    strokeWidth = 0.6f
                )
            }
        }

        Papers.Grain.WASH -> {
            // 水墨晕：几团很大的径向淡影，边缘化开，最浓 1.2%
            val blobs = 7
            repeat(blobs) {
                val cx = rnd.nextFloat() * w
                val cy = rnd.nextFloat() * h
                val r = (w.coerceAtLeast(h)) * (0.10f + rnd.nextFloat() * 0.22f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tint.copy(alpha = 0.010f), tint.copy(alpha = 0f)),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }
        }

        Papers.Grain.SPECK -> {
            // 旧纸斑点：细密小点 + 少量深一点的氧化斑，0.4%–1.2%
            val dots = ((w * h) / 9000f).toInt().coerceIn(200, 700)
            repeat(dots) {
                val r = 0.5f + rnd.nextFloat() * 1.6f
                drawCircle(
                    color = tint.copy(alpha = 0.004f + rnd.nextFloat() * 0.008f),
                    radius = r,
                    center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
                )
            }
            repeat(26) {
                val r = 2f + rnd.nextFloat() * 5f
                drawCircle(
                    color = tint.copy(alpha = 0.005f + rnd.nextFloat() * 0.006f),
                    radius = r,
                    center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
                )
            }
        }

        Papers.Grain.FINE -> {
            // 细颗粒：一像素级的沙点，最淡的一档，只让纯色不"塑料"
            val dots = ((w * h) / 420f).toInt().coerceIn(600, 3600)
            repeat(dots) {
                drawCircle(
                    color = tint.copy(alpha = 0.003f + rnd.nextFloat() * 0.004f),
                    radius = 0.4f + rnd.nextFloat() * 0.6f,
                    center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
                )
            }
        }

        Papers.Grain.NONE -> Unit
    }
}

/** 纸纹位图缓存：卷轴模式整页铺一次，不必每帧重画几千个点 */
private val grainCache = HashMap<String, ImageBitmap>()

private fun grainBitmap(
    p: Papers.P, night: Boolean, w: Int, h: Int,
    density: Density, dir: LayoutDirection
): ImageBitmap? {    if (w < 8 || h < 8) return null
    val key = "${p.id}:${if (night) "n" else "d"}:${w}x$h"
    grainCache[key]?.let { return it }
    val bmp = ImageBitmap(w, h)
    CanvasDrawScope().draw(density, dir, GfxCanvas(bmp), Size(w.toFloat(), h.toFloat())) {
        drawPaperGrain(p, night)
    }
    if (grainCache.size > 4) grainCache.clear()
    grainCache[key] = bmp
    return bmp
}

/**
 * 阅读页底纹层：铺在纸色之上、正文字之下。
 * 只画当前纸样那一档纹，换纸样或换日/夜会跟着换。
 */
@Composable
fun PaperGrain(theme: String, modifier: Modifier = Modifier) {
    val p = Papers.pick(theme)
    if (p.grain == Papers.Grain.NONE) return
    val night = Papers.isNight(theme)
    val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
    Canvas(modifier) {
        val w = size.width.toInt()
        val h = size.height.toInt()
        val bmp = grainBitmap(p, night, w, h, this, dir) ?: return@Canvas
        drawImage(bmp, dstOffset = androidx.compose.ui.unit.IntOffset(0, 0))
    }
}
