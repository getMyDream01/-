package com.king.novels

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as C
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import android.graphics.Matrix
import kotlin.math.PI

private const val DEG1 = 0.017453292f
private const val CLOSED_A = 88f
private const val COVER_R = 0.682f
private const val THICK_R = 0.17f

/**
 * 封面翻转的定稿参数（就是 3.40.0-a7 调参面板里拖出来的那组数，面板已删）：
 * 剪切 0 → 封面只做横向压缩、不变平行四边形；页芯不露边；转动整块压暗 149；书脊折痕 70。
 */
private const val SHADE_MAX = 149f
private const val HINGE_MAX = 70f


/** 书架Demo 的色板（18 本家居书），按序号循环取 */
private val DESK_PALETTE = intArrayOf(
    0xFF22301F.toInt(), 0xFF3D4A2E.toInt(), 0xFFC6A24C.toInt(), 0xFFC9A34B.toInt(),
    0xFF2B3A63.toInt(), 0xFF6C2A2A.toInt(), 0xFF5A6A43.toInt(), 0xFF6B6357.toInt(),
    0xFF8C2B2B.toInt(), 0xFF7A2F24.toInt(), 0xFF6E4632.toInt(), 0xFFD8D2BC.toInt(),
    0xFFCFC9B2.toInt(), 0xFF8A9A85.toInt(), 0xFF4A5B3A.toInt(), 0xFFB08A3E.toInt(),
    0xFF3A4A62.toInt(), 0xFFD9C9A6.toInt()
)

/** 记着上一本打开过的书：从阅读页回来要把它合上 */
internal object DeskMemory {
    var closeId: String? = null
}

// ───────────────────────── 预渲染：背景 / 书脊 / 封面 / 暖光 / 接触阴影 ─────────────────────────

private object DeskArt {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private val serif: Typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)

    fun backdrop(w: Int, h: Int, density: Float, horizonF: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(2), h.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val horizon = h * horizonF
        val boardH = h * 0.020f

        paint.shader = LinearGradient(
            0f, 0f, 0f, horizon,
            intArrayOf(0xFFB7A084.toInt(), 0xFFD8C6AA.toInt(), 0xFFE6D9C1.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), horizon, paint)
        paint.shader = null

        paint.shader = LinearGradient(
            0f, horizon, 0f, horizon + boardH,
            intArrayOf(0xFF8C7253.toInt(), 0xFF6F5941.toInt(), 0xFF4E3F2E.toInt()),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, horizon, w.toFloat(), horizon + boardH, paint)
        paint.shader = null
        paint.color = 0x66FFF0D2
        c.drawRect(0f, horizon, w.toFloat(), horizon + 1.2f * density, paint)
        paint.color = Color.argb(120, 0, 0, 0)
        c.drawRect(0f, horizon + boardH - 1.2f * density, w.toFloat(), horizon + boardH, paint)

        paint.shader = LinearGradient(
            0f, horizon + boardH, 0f, h.toFloat(),
            intArrayOf(0xFF9C8B74.toInt(), 0xFF7C6B56.toInt(), 0xFF5E5041.toInt()),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, horizon + boardH, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        val rnd = Random(7)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        val dotScale = density.coerceAtMost(2f)
        for (i in 0 until 320) {
            val x = rnd.nextFloat() * w
            val y = horizon + boardH + rnd.nextFloat() * (h - horizon - boardH)
            val r = (0.8f + rnd.nextFloat() * 2.0f) * dotScale
            val a = 4 + rnd.nextInt(10)
            dot.color = if (rnd.nextInt(4) == 0) Color.argb(a / 2, 245, 232, 208)
            else Color.argb(a + 6, 26, 19, 12)
            c.drawCircle(x, y, r, dot)
        }

        paint.shader = LinearGradient(
            0f, horizon - h * 0.05f, 0f, horizon + h * 0.02f,
            intArrayOf(Color.argb(0, 0, 0, 0), Color.argb(90, 40, 30, 18)),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, horizon - h * 0.05f, w.toFloat(), horizon + h * 0.02f, paint)
        paint.shader = null

        val shaft = Path()
        shaft.moveTo(w * 0.46f, 0f)
        shaft.lineTo(w * 0.78f, 0f)
        shaft.lineTo(w * 0.96f, horizon)
        shaft.lineTo(w * 0.58f, horizon)
        shaft.close()
        paint.shader = LinearGradient(
            w * 0.46f, 0f, w * 0.86f, horizon,
            intArrayOf(Color.argb(0, 255, 248, 226), Color.argb(46, 255, 248, 226), Color.argb(0, 255, 248, 226)),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        c.drawPath(shaft, paint)
        paint.shader = null

        paint.shader = RadialGradient(
            w * 0.5f, h * 0.52f, maxOf(w, h) * 0.78f,
            intArrayOf(Color.argb(0, 0, 0, 0), Color.argb(0, 0, 0, 0), Color.argb(120, 12, 8, 4)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        return bmp
    }

    /**
     * 用户自己传的那张背景：按 cover 裁到屏幕尺寸，再压一层很淡的暖色和暗角，
     * 免得照片太花、书脊压不住。裁不准（文件没了/解不开）就返回 null，退回默认那张。
     */
    fun photo(w: Int, h: Int, path: String, shelfY: Float, density: Float): Bitmap? = runCatching {
        if (path.isBlank() || w <= 0 || h <= 0) return null
        val src = android.graphics.BitmapFactory.decodeFile(path) ?: return null
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sw = src.width.toFloat()
        val sh = src.height.toFloat()
        val scale = maxOf(w / sw, h / sh)
        val dw = sw * scale
        val dh = sh * scale
        val left = (w - dw) * 0.5f
        val top = (h - dh) * 0.5f
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), p)
        // 暖色一层 + 上暗下更暗：书和隔板仍是画面的主角
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(Color.argb(40, 60, 40, 20), Color.argb(26, 40, 26, 12), Color.argb(96, 16, 10, 6)),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        // 隔板必须画在照片上：换了背景以后书底下那块木托还得在，不然整排书像浮在照片前。
        // 位置和默认那张同一套算法（书底 baseline 就是板面），厚薄也一致
        val boardTop = shelfY.coerceIn(h * 0.30f, h * 0.94f)
        val boardH = h * 0.020f
        p.shader = LinearGradient(
            0f, boardTop, 0f, boardTop + boardH,
            intArrayOf(0xFF8C7253.toInt(), 0xFF6F5941.toInt(), 0xFF4E3F2E.toInt()),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, boardTop, w.toFloat(), boardTop + boardH, p)
        p.shader = null
        p.color = 0x66FFF0D2
        c.drawRect(0f, boardTop, w.toFloat(), boardTop + 1.2f * density, p)
        p.color = Color.argb(130, 0, 0, 0)
        c.drawRect(0f, boardTop + boardH - 1.2f * density, w.toFloat(), boardTop + boardH, p)
        p.shader = LinearGradient(
            0f, boardTop + boardH, 0f, h.toFloat(),
            intArrayOf(Color.argb(120, 12, 8, 4), Color.argb(0, 12, 8, 4)),
            floatArrayOf(0f, 0.62f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, boardTop + boardH, w.toFloat(), h.toFloat(), p)
        p.shader = null
        src.recycle()
        bmp
    }.getOrNull()

    fun glow(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size.coerceAtLeast(2), size.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            size / 2f, size / 2f, size / 2f,
            intArrayOf(Color.argb(90, 255, 226, 170), Color.argb(26, 255, 226, 170), Color.argb(0, 255, 226, 170)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(size / 2f, size / 2f, size / 2f, p)
        return bmp
    }

    fun shadow(): Bitmap {
        val w = 256
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            w / 2f, h / 2f, h * 0.62f,
            intArrayOf(Color.argb(150, 16, 10, 5), Color.argb(70, 16, 10, 5), Color.argb(0, 16, 10, 5)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawOval(RectF(0f, h * 0.16f, w.toFloat(), h * 0.84f), p)
        return bmp
    }

    fun spine(title: String, argb: Int, w: Int, h: Int, density: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(2), h.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = bmp.width.toFloat()
        val hf = bmp.height.toFloat()
        val base = darken(argb, 0.12f)
        c.drawColor(base)

        paint.shader = LinearGradient(
            0f, 0f, wf, 0f,
            intArrayOf(
                darken(base, 0.40f), lighten(base, 0.08f), lighten(base, 0.17f),
                darken(base, 0.16f), darken(base, 0.44f)
            ),
            floatArrayOf(0f, 0.20f, 0.52f, 0.84f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, paint)
        paint.shader = null

        paint.shader = LinearGradient(
            0f, 0f, 0f, hf,
            intArrayOf(Color.argb(34, 255, 242, 214), Color.argb(0, 0, 0, 0), Color.argb(120, 0, 0, 0)),
            floatArrayOf(0f, 0.32f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, paint)
        paint.shader = null

        val rnd = Random(title.hashCode() * 31 + 7)
        val grain = Paint(Paint.ANTI_ALIAS_FLAG)
        grain.strokeWidth = 1f * density
        for (k in 0 until 120) {
            grain.color = if (rnd.nextFloat() > 0.5f) Color.argb(8, 255, 248, 232) else Color.argb(10, 0, 0, 0)
            c.drawPoint(rnd.nextFloat() * wf, rnd.nextFloat() * hf, grain)
        }

        for (pos in floatArrayOf(0.112f, 0.295f, 0.872f)) {
            val y = hf * pos
            paint.color = Color.argb(64, 0, 0, 0)
            c.drawRect(0f, y, wf, y + 1.7f * density, paint)
            paint.color = Color.argb(42, 255, 244, 214)
            c.drawRect(0f, y - 1.3f * density, wf, y, paint)
        }

        paint.typeface = serif
        paint.textAlign = Paint.Align.CENTER
        paint.color = gold(238)
        val chars = title.take(12)
        val cols = if (chars.length > 5) 2 else 1
        val perCol = (chars.length + cols - 1) / cols
        val tSize = if (cols == 2) min(wf * 0.36f, hf * 0.047f) else min(wf * 0.56f, hf * 0.047f)
        paint.textSize = tSize
        val step = tSize * 1.16f
        val blockH = step * perCol
        val startY = hf * 0.485f - blockH / 2f
        for (idx in chars.indices) {
            val col = idx / perCol
            val row = idx % perCol
            val cx = if (cols == 1) wf * 0.5f else wf * (0.5f + 0.25f * (0.5f - col))
            c.drawText(chars[idx].toString(), cx, startY + step * row + tSize * 0.82f, paint)
        }
        paint.typeface = null

        val bandH = hf * 0.021f
        paint.shader = LinearGradient(
            0f, 0f, 0f, bandH * 1.25f,
            intArrayOf(Color.argb(255, 247, 239, 221), Color.argb(224, 233, 224, 203), Color.argb(0, 233, 224, 203)),
            floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, bandH * 1.25f, paint)
        paint.shader = null
        paint.color = Color.argb(100, 104, 88, 64)
        c.drawRect(0f, bandH * 1.25f, wf, bandH * 1.25f + 1.2f * density, paint)

        val ez = hf * 0.945f
        stroke.color = gold(120)
        stroke.strokeWidth = 1.1f * density
        c.drawCircle(wf * 0.5f, ez, min(wf * 0.22f, hf * 0.012f), stroke)
        return bmp
    }

    fun cover(title: String, argb: Int, w: Int, h: Int, density: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(2), h.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = bmp.width.toFloat()
        val hf = bmp.height.toFloat()
        c.drawColor(argb)
        paint.shader = LinearGradient(
            0f, 0f, wf * 0.35f, hf,
            intArrayOf(lighten(argb, 0.14f), argb, darken(argb, 0.22f)),
            floatArrayOf(0f, 0.46f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, paint)
        paint.shader = null

        val rnd = Random(title.hashCode())
        val grain = Paint(Paint.ANTI_ALIAS_FLAG)
        grain.strokeWidth = 1f * density
        for (k in 0 until 220) {
            grain.color = if (rnd.nextFloat() > 0.55f) Color.argb(7, 255, 250, 236) else Color.argb(9, 0, 0, 0)
            c.drawPoint(rnd.nextFloat() * wf, rnd.nextFloat() * hf, grain)
        }

        paint.shader = LinearGradient(
            0f, 0f, wf * 0.06f, 0f,
            intArrayOf(Color.argb(120, 0, 0, 0), Color.argb(0, 0, 0, 0)),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf * 0.06f, hf, paint)
        paint.shader = null

        val insetX = wf * 0.078f
        val insetY = hf * 0.048f
        stroke.color = gold(148)
        stroke.strokeWidth = 1.3f * density
        rect.set(insetX, insetY, wf - insetX, hf - insetY)
        c.drawRect(rect, stroke)
        stroke.color = gold(74)
        stroke.strokeWidth = 0.9f * density
        rect.inset(4f * density, 4f * density)
        c.drawRect(rect, stroke)

        paint.typeface = serif
        paint.textAlign = Paint.Align.CENTER
        paint.color = gold(238)
        var tSize = min(wf * 0.135f, hf * 0.072f)
        paint.textSize = tSize
        paint.letterSpacing = 0.06f
        val maxTextW = wf * 0.70f
        val tw = paint.measureText(title)
        if (tw > maxTextW) {
            tSize = tSize * maxTextW / tw
            paint.textSize = tSize
        }
        c.drawText(title, wf * 0.5f, hf * 0.165f, paint)
        paint.letterSpacing = 0f

        stroke.color = gold(96)
        stroke.strokeWidth = 1f * density
        val ly = hf * 0.205f
        c.drawLine(wf * 0.28f, ly, wf * 0.72f, ly, stroke)
        val ly2 = hf * 0.845f
        c.drawLine(wf * 0.30f, ly2, wf * 0.70f, ly2, stroke)

        val r = min(wf * 0.165f, hf * 0.105f)
        if (r > 3f * density) {
            stroke.color = gold(132)
            stroke.strokeWidth = 1.2f * density
            c.drawCircle(wf * 0.5f, hf * 0.575f, r, stroke)
            stroke.color = gold(88)
            c.drawCircle(wf * 0.5f, hf * 0.575f, r * 0.56f, stroke)
            stroke.strokeWidth = 1f * density
            for (k in 0 until 12) {
                val a = (k * Math.PI / 6).toFloat()
                c.drawLine(
                    wf * 0.5f + cos(a) * r * 0.64f, hf * 0.575f + sin(a) * r * 0.64f,
                    wf * 0.5f + cos(a) * r * 0.94f, hf * 0.575f + sin(a) * r * 0.94f, stroke
                )
            }
        }

        paint.textSize = hf * 0.026f
        paint.color = gold(140)
        c.drawText("·  ·  ·", wf * 0.5f, hf * 0.90f, paint)
        paint.typeface = null

        val cband = hf * 0.016f
        paint.shader = LinearGradient(
            0f, 0f, 0f, cband * 1.3f,
            intArrayOf(Color.argb(238, 246, 238, 219), Color.argb(180, 230, 221, 200), Color.argb(0, 230, 221, 200)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, cband * 1.3f, paint)
        paint.shader = null

        paint.shader = LinearGradient(
            0f, hf - hf * 0.12f, 0f, hf,
            intArrayOf(Color.argb(0, 0, 0, 0), Color.argb(90, 0, 0, 0)),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, hf - hf * 0.12f, wf, hf, paint)
        paint.shader = null
        return bmp
    }

    private fun lighten(color: Int, f: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * f).toInt()
        val g = (Color.green(color) + (255 - Color.green(color)) * f).toInt()
        val b = (Color.blue(color) + (255 - Color.blue(color)) * f).toInt()
        return Color.rgb(r, g, b)
    }

    private fun darken(color: Int, f: Float): Int {
        val r = (Color.red(color) * (1 - f)).toInt()
        val g = (Color.green(color) * (1 - f)).toInt()
        val b = (Color.blue(color) * (1 - f)).toInt()
        return Color.rgb(r, g, b)
    }

    private fun gold(alpha: Int): Int = Color.argb(alpha, 212, 176, 112)
}

// ───────────────────────── 模型：一排立着的书，靠近中间就翻开 ─────────────────────────

private class DeskBook(
    val id: String,
    val title: String,
    val chapters: Int,
    @Volatile var argb: Int,
    @Volatile var spineBmp: Bitmap? = null,
    @Volatile var coverBmp: Bitmap? = null,
    @Volatile var realBmp: Bitmap? = null,
    var h: Float = 0f,
    var w: Float = 0f,
    var t: Float = 0f,
    var x: Float = 0f,
    var center: Float = 0f
)

private class DeskModel {

    /** 整条书架列表：只整体替换、绝不当场增删（后台烘图线程会同时遍历它） */
    @Volatile var items: List<DeskBook> = emptyList()
    var bookH = 0f
    var thick = 0f
    var gap = 0f
    var marginX = 0f
    var baseline = 0f
    var width = 0
    var height = 0
    var density = 1f
    var backdrop: Bitmap? = null
    /** 现在这张背景是拿哪张图烘的：用户在主题里换了图就靠它触发重烘 */
    var backdropPath = ""
    var glow: Bitmap? = null
    var shadowBmp: Bitmap? = null
    var centerShift = 0f

    var px = FloatArray(0)
    var fp = FloatArray(0)
    var cosA = FloatArray(0)
    var sinA = FloatArray(0)
    var vis = FloatArray(0)
    var kx = FloatArray(0)
    var focusIdx = -1
    var focusK = 0f

    fun measure(w: Int, h: Int, d: Float, novels: List<NovelInfo>) {
        width = w
        height = h
        density = d
        val portrait = h > w
        bookH = if (portrait) min(w * 0.86f, h * 0.44f) else h * 0.60f
        thick = bookH * THICK_R
        gap = bookH * 0.012f
        baseline = if (portrait) h * 0.745f else h * 0.83f
        marginX = bookH * COVER_R * 0.62f
        centerShift = (bookH * COVER_R - thick) * 0.5f

        val old = HashMap<String, DeskBook>()
        for (b in items) old[b.id] = b
        val list = ArrayList<DeskBook>(novels.size)
        val rnd = Random(20261228)
        var cur = marginX
        novels.forEachIndexed { i, nv ->
            val b = DeskBook(
                nv.id, cleanTitle(nv.title), nv.chapterCount,
                DESK_PALETTE[abs(nv.id.hashCode()) % DESK_PALETTE.size],
                h = bookH * (0.982f + rnd.nextFloat() * 0.018f)
            )
            b.t = thick
            b.w = b.h * COVER_R
            b.x = cur
            b.center = cur + thick * 0.5f
            cur += thick + gap
            old[b.id]?.let { o ->
                b.spineBmp = o.spineBmp
                b.coverBmp = o.coverBmp
                b.realBmp = o.realBmp
            }
            list.add(b)
        }
        px = FloatArray(list.size)
        fp = FloatArray(list.size)
        cosA = FloatArray(list.size)
        sinA = FloatArray(list.size)
        vis = FloatArray(list.size)
        kx = FloatArray(list.size)
        focusIdx = -1
        focusK = 0f
        // 最后一步才把新列表发布出去：读的一方要么看到旧的整套，要么看到新的整套
        items = list
    }

    /** 在后台线程烘书脊与封面图：只认传进来的这一份快照，不再去读 items */
    fun buildArt(list: List<DeskBook>, w: Int, h: Int, base: Float) {
        if (w <= 0 || h <= 0) return
        val bgPath = Prefs.get("deskBg", "")
        if (backdrop == null || backdrop?.width != w || backdropPath != bgPath) {
            // 用户传了自己的图就用它；没传、或者文件没了，退回默认那张奶油墙
            backdrop = DeskArt.photo(w, h, bgPath, base, density) ?: DeskArt.backdrop(w, h, density, (base / h).coerceIn(0.5f, 0.92f))
            backdropPath = bgPath
            glow = DeskArt.glow((bookH * 2.0f).toInt().coerceAtLeast(8))
            shadowBmp = DeskArt.shadow()
        }
        for (b in list) {
            if (b.spineBmp == null) b.spineBmp = DeskArt.spine(b.title, b.argb, b.t.toInt(), b.h.toInt(), density)
            if (b.coverBmp == null) b.coverBmp = DeskArt.cover(b.title, b.argb, b.w.toInt(), b.h.toInt(), density)
        }
    }

    /** 真封面到了就挂上（没有就用烘出来的那张） */
    fun refreshCovers() {
        for (b in items) {
            if (b.realBmp == null) b.realBmp = Covers.bitmap(b.id)?.asAndroidBitmap()
        }
    }

    /**
     * 有真封面的书，书脊/书口直接用这张封面的平均色重烘，颜色跟封面一致。
     * 跑在 IO 线程上，只改单本书的字段。
     */
    fun recolorFromCover(): Boolean {
        var changed = false
        for (b in items) {
            val real = b.realBmp ?: continue
            val c = coverAvg(real) ?: continue
            if (c == b.argb) continue
            b.argb = c
            b.spineBmp = DeskArt.spine(b.title, c, b.t.toInt(), b.h.toInt(), density)
            changed = true
        }
        return changed
    }

    fun advance(dt: Float, off: Float, forcedIdx: Int): Boolean {
        if (items.isEmpty() || dt <= 0f) return false
        val reach = (thick + gap) * 0.92f
        val center = off + width / 2f
        var moving = false
        for (i in items.indices) {
            val d = abs(items[i].center - center)
            val raw = ((reach - d) / reach).coerceIn(0f, 1f)
            var target = raw * raw * (3f - 2f * raw)
            if (i == forcedIdx) target = 1f
            val cur = kx[i]
            if (abs(target - cur) > 0.0015f) {
                val tau = if (target > cur) 0.09f else 0.22f
                var next = cur + (target - cur) * (1f - exp(-dt / tau))
                if (abs(target - next) < 0.004f) next = target
                kx[i] = next
                moving = true
            }
        }
        return moving
    }

    fun prepare(off: Float) {
        focusIdx = -1
        focusK = 0f
        for (i in items.indices) {
            val k = kx[i]
            if (k > focusK) {
                focusK = k
                focusIdx = i
            }
            val v = ((k - 0.02f) / 0.07f).coerceIn(0f, 1f)
            val ang = (1f - k) * CLOSED_A * DEG1
            val cs = cos(ang)
            val sn = sin(ang)
            cosA[i] = cs
            sinA[i] = sn
            vis[i] = v
            fp[i] = items[i].t * sn + items[i].w * cs * v
        }
        var push = 0f
        for (i in items.indices) {
            px[i] = items[i].x - off - centerShift + push
            push += fp[i] - items[i].t
        }
    }

    fun indexNearestCenter(scroll: Float): Int {
        if (items.isEmpty()) return -1
        val center = scroll + width / 2f
        var best = 0
        var bestD = Float.MAX_VALUE
        for (i in items.indices) {
            val d = abs(items[i].center - center)
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    fun targetFor(index: Int): Float =
        if (index in items.indices) items[index].center - width / 2f else 0f

        fun minOffset(): Float = if (items.isEmpty()) 0f else items.first().center - width / 2f
    fun maxOffset(): Float = if (items.isEmpty()) 0f else items.last().center - width / 2f
}

/** 一张封面的平均色（掐掉四周 8% 的描边，只取中间），书脊/书口用它 */
private fun coverAvg(src: Bitmap): Int? = runCatching {
    val x0 = (src.width * 0.08f).toInt()
    val x1 = (src.width * 0.92f).toInt()
    val y0 = (src.height * 0.08f).toInt()
    val y1 = (src.height * 0.92f).toInt()
    val sx = ((x1 - x0) / 14).coerceAtLeast(1)
    val sy = ((y1 - y0) / 18).coerceAtLeast(1)
    var r = 0.0
    var g = 0.0
    var b0 = 0.0
    var n = 0
    var y = y0
    while (y < y1) {
        var x = x0
        while (x < x1) {
            val px = src.getPixel(x, y)
            if (((px ushr 24) and 0xFF) > 128) {
                r += (px shr 16) and 0xFF
                g += (px shr 8) and 0xFF
                b0 += px and 0xFF
                n++
            }
            x += sx
        }
        y += sy
    }
    if (n == 0) null
    else Color.rgb((r / n).toInt().coerceIn(0, 255), (g / n).toInt().coerceIn(0, 255), (b0 / n).toInt().coerceIn(0, 255))
}.getOrNull()

private fun rubberBand(v: Float, min: Float, max: Float): Float {
    val span = (max - min).coerceAtLeast(1f)
    return when {
        v < min -> min - (1f - 1f / ((min - v) / span * 1.9f + 1f)) * span * 0.30f
        v > max -> max + (1f - 1f / ((v - max) / span * 1.9f + 1f)) * span * 0.30f
        else -> v
    }
}

private suspend fun decayScroll(start: Float, v0: Float, min: Float, max: Float, set: (Float) -> Unit) {
    var v = v0
    var pos = start
    var last = 0L
    while (abs(v) > 40f) {
        withFrameNanos { now ->
            if (last != 0L) {
                val dt = (now - last) / 1_000_000_000f
                pos += v * dt
                pos = rubberBand(pos, min, max)
                v *= exp(-dt / 0.22f)
                set(pos)
            }
            last = now
        }
    }
}

// ───────────────────────── 界面 ─────────────────────────

@Composable
actual fun ShelfDeskHost(
    novels: List<NovelInfo>,
    onOpen: (String, Int) -> Unit,
    onImport: () -> Unit,
    onClassic: () -> Unit,
    modifier: Modifier
) {
    val density = LocalDensity.current.density
    val model = remember { DeskModel() }
    var scroll by remember { mutableFloatStateOf(0f) }
    val paper = remember { Animatable(0f) }
    val grow = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    var growIdx by remember { mutableIntStateOf(-1) }
    var viewSize by remember { mutableStateOf(0 to 0) }
    var ready by remember { mutableStateOf(false) }
    var tick by remember { mutableFloatStateOf(0f) }
    // 台灯：亮起来 = 两只抽屉滑出来，再点一次收回。桌面上不再留任何悬浮按钮
    var pending by remember { mutableStateOf<String?>(null) }
    // 右上角那张摆件贴图就是原来那颗「更多」按钮：点它 → 全屏模糊 + 两行文字按钮
    var menuOpen by remember { mutableStateOf(false) }
    val entryKind = DeskEntryArt.kind()
    // 这张图进桌面就按屏幕像素烘成 30 帧，之后每帧只换一张位图，不再算变换
    val entryW = (viewSize.first * 0.30f).toInt()
    val entryFrames = remember(entryKind, viewSize.first) {
        if (entryW <= 0) emptyList()
        else DeskEntryArt.frames(entryKind, entryW, (entryW * DeskEntryArt.ASPECT).toInt())
    }
    // 点中的那本在第几位 + 点下的时刻：打开阅读只认这一本，不再看「全场最开的那本」
    var pendingIdx by remember { mutableIntStateOf(-1) }
    var pendingAt by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val coverCount = Covers.map.size

    // 装机后看日志就能确认跑的是哪一版
        LaunchedEffect(Unit) { AppLog.i("desk", "书架封面:A47") }

    // 进桌面就把状态栏和底部手势条收起来，整面墙铺满；离开这里再按用户在设置里的偏好还原
    DisposableEffect(Unit) {
        setSystemBars(true, true)
        onDispose { syncSystemBars() }
    }


    fun snapTo(index: Int) {
        if (index < 0) return
        settleJob?.cancel()
        settleJob = scope.launch {
            // 点书要跟手：弹簧调硬一点，200ms 上下就落位（原来是 MediumLow，差不多要 0.7s）
            animate(
                initialValue = scroll,
                targetValue = model.targetFor(index).coerceIn(model.minOffset(), model.maxOffset()),
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)
            ) { value, _ -> scroll = value }
        }
    }

    // 尺寸变了、书单变了就重新量、重烘（烘图在后台线程，只吃一份快照）
    val idsKey = novels.map { it.id }.joinToString("|")
    LaunchedEffect(viewSize, idsKey) {
        val (w, h) = viewSize
        if (w == 0 || h == 0) return@LaunchedEffect
        val closeId0 = DeskMemory.closeId
        model.measure(w, h, density, novels)   // 主线程重建整张列表
        // 把书排的上下沿报给横滑容器：换屏手势只认书排之外的两条空白带
        ShelfDeskBand.topF = ((model.baseline - model.bookH) / h).coerceIn(0.02f, 0.96f)
        ShelfDeskBand.bottomF = (model.baseline / h).coerceIn(0.02f, 0.99f)
        val snap = model.items                 // 快照：之后就算列表又被换掉也不影响这一趟
        val base = model.baseline
        val closeIdx = if (closeId0 != null) snap.indexOfFirst { it.id == closeId0 } else -1
        // 冷进桌面落在哪：没有任何阅读记录就沿用原来的「排中间那本」；
        // 读过书就把最后读的那本搬到中间来，让它先立起来（updatedAt 最新的那本）
        val lastIdx = if (closeIdx < 0) {
            var bi = -1
            var bt = 0L
            for (i in snap.indices) {
                val t = Library.progress(snap[i].id)?.updatedAt ?: 0L
                if (t > bt) { bt = t; bi = i }
            }
            bi
        } else -1
        val idx = if (closeIdx >= 0) closeIdx else lastIdx
        scroll = model.targetFor(if (idx >= 0) idx else (novels.size / 2))
        if (idx >= 0 && idx < model.kx.size) {
            model.kx[idx] = 1f
        }
        if (closeIdx < 0 && lastIdx >= 0) {
            AppLog.i("desk", "桌面落在最近在读《${snap[lastIdx].title}》")
        }
        // 先把这一排书立起来（缺的位图由绘制端当场补），烘图慢也不会让桌面空着
        ready = true
        // 兜底：没有正在进行的放大，就不允许有残留的纸层
        if (paper.value > 0.001f && grow.value < 0.005f) paper.snapTo(0f)
        tick += 1f
        if (closeIdx >= 0) {
            // 从阅读页回来：把那本合回去。
            // 这里绝不能再拿纸盖一遍：从阅读页切回来时系统栏 inset 会变，viewSize 一变这个
            // effect 就被取消，停在一半的纸层（0xFFF6F1E7）没人负责收回，整屏发白 —— a8 的白屏就是这么来的。
            DeskMemory.closeId = null
            model.kx[closeIdx] = 1f
            // 回来是「已经在线」的状态：淡入直接给满，不再重播；
            // 否则整排书乘 reveal=0，纸上修好了也还是一片空桌。
            if (reveal.value < 0.99f) reveal.snapTo(1f)
            if (paper.value > 0.001f) paper.snapTo(0f)
            if (grow.value > 0.001f) grow.snapTo(0f)
        } else if (reveal.value < 0.99f) {
            // 只在第一次进场铺一遍错峰淡入；后面书单刷新不再重播，免得看着像掉了又回来
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        runCatching { withContext(Dispatchers.Default) { model.buildArt(snap, w, h, base) } }
            .onFailure {
                // 来回切页面时这一趟会被取消，属于正常收尾，不当失败记。
                // Compose 自己抛的 LeftCompositionCancellationException 未必挂在
                // kotlinx 的 CancellationException 上（之前日志里就一直被当成"烘图失败"刷屏），
                // 所以再按类名兜一层：凡是带 Cancellation 的都算正常收尾。
                val cancelling = it is kotlinx.coroutines.CancellationException ||
                    it.javaClass.simpleName.contains("Cancellation")
                if (!cancelling) {
                    AppLog.i("desk", "烘图失败 ${it.javaClass.simpleName}: ${it.message}")
                }
            }
        model.refreshCovers()
        tick += 1f
    }

    // 封面按需拉一次（拟物桌面不走经典书架，没人替它解封面）
    LaunchedEffect(idsKey) {
        for (nv in novels) launch(Dispatchers.IO) { Covers.ensure(nv.id) }
    }

    // 主题里换了背景图：把烘好的那张丢掉重做（书脊/封面不用重烘）
    LaunchedEffect(DeskBg.version) {
        val (bw, bh) = viewSize
        if (bw == 0 || bh == 0) return@LaunchedEffect
        model.backdrop = null
        tick += 1f
        runCatching {
            withContext(Dispatchers.Default) { model.buildArt(model.items, bw, bh, model.baseline) }
        }
        tick += 1f
    }

    // 封面解码好了就挂一遍，并把有真封面的那几本书脊/书口换成这张封面的颜色
    LaunchedEffect(coverCount, ready) {
        if (!ready) return@LaunchedEffect
        model.refreshCovers()
        tick += 1f
        runCatching {
            withContext(Dispatchers.IO) { model.recolorFromCover() }
        }.onSuccess { if (it) tick += 1f }
    }

    // 每帧只在“张开度还在动”时推进（静止完全不耗帧）
    LaunchedEffect(Unit) {
        var last = 0L
        var lastAnim = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f
                else ((now - last) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                last = now
                if (!ready) return@withFrameNanos
                // 菜单开着时整屏在糊：书排别动，省得每帧重算模糊
                if (menuOpen) return@withFrameNanos
                // 点中的那本：一路把它顶到「展开」，直到它自己展开到位才进阅读
                val forced = if (pendingIdx >= 0) pendingIdx else -1
                if (model.advance(dt, scroll, forced)) {
                    tick += 1f
                } else if (now - lastAnim >= 33_000_000L) {
                    // 书排静下来时也得让右上角那只接着摆：约 30 帧/秒重画一次就够
                    lastAnim = now
                    tick += 1f
                }
                if (pendingIdx >= 0) {
                    val wantId = pending
                    val idx = pendingIdx
                    val item = model.items.getOrNull(idx)
                    if (wantId == null || item == null || item.id != wantId) {
                        // 书单被重测掉了，这一趟作废，不能一直拖着不放
                        pending = null
                        pendingIdx = -1
                    } else {
                        val k = model.kx.getOrNull(idx) ?: 0f
                        val nearCenter = abs(scroll - model.targetFor(idx)) < 60f
                        val timedOut = android.os.SystemClock.uptimeMillis() - pendingAt > 700L
                        // 只认「点的那一本」自己张开到位。以前拿 model.focusK（全场最大张开度）判断，
                        // 桌上本来就有一本开着时 focusK 恒为 1，于是点谁都会立刻把「旧的那本」打开，
                        // 点过的书反而再也不响应 —— 这就是「点过一次就没反应」的真凶。
                        if ((k > 0.85f && nearCenter) || timedOut) {
                            if (k <= 0.85f) model.kx[idx] = 1f
                            pending = null
                            pendingIdx = -1
                            scope.launch {
                                settleJob?.cancel()
                                growIdx = idx
                                grow.snapTo(0f)
                                grow.animateTo(1f, tween(330, easing = FastOutSlowInEasing))
                                paper.animateTo(1f, tween(230, delayMillis = 110))
                                DeskMemory.closeId = wantId
                                AppLog.i("desk", "打开 ${item.title} → 阅读")
                                onOpen(wantId, Library.progress(wantId)?.chapter ?: 0)
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            // 兜底底色：烘出来的背景在后台线程异步画，到位之前先铺与背景墙一致的暖木纸色，
            // 不能再漏这层近黑；与 backdrop 上沿 0xFFB7A084 同系，避免冷启动先见一块黑
            .background(C(0xFFC9B49A))
            .onSizeChanged { viewSize = it.width to it.height }
            .pointerInput(novels) {
                val slop = 10f * density
                awaitEachGesture {
                    // requireUnconsumed=true：按下点在「更多」按钮上时，那一下归按钮，不落到书架上
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    settleJob?.cancel()
                    var lastX = down.position.x
                    var moved = 0f
                    // 书排上横滑只滚书；上墙/下桌那种空白带不再接换屏手势（换屏只认右上那盏灯）
                    val t0 = down.uptimeMillis
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        val dx = ch.position.x - lastX
                        lastX = ch.position.x
                        moved += abs(dx)
                        tracker.addPosition(ch.uptimeMillis, ch.position)
                        if (moved > slop) {
                            pending = null
                            pendingIdx = -1
                            scroll = rubberBand(scroll - dx, model.minOffset(), model.maxOffset())
                            ch.consume()
                        }
                    }
                    val elapsed = android.os.SystemClock.uptimeMillis() - t0
                    if (!ready) return@awaitEachGesture
                    if (moved <= slop && elapsed < 420) {
                        // 先看是不是点在右上角那张摆件上：它顶替了原来的「更多」按钮
                        if (entryHit(down.position.x, down.position.y, entryGeo(viewSize.first.toFloat()))) {
                            menuOpen = !menuOpen
                            AppLog.i("desk", if (menuOpen) "点灯笼 → 展开菜单" else "点灯笼 → 收起菜单")
                            return@awaitEachGesture
                        }
                        if (menuOpen) {
                            // 菜单开着时点别处只收菜单，不落到书上
                            menuOpen = false
                            return@awaitEachGesture
                        }
                        // 点在书上才算（书脊/封面矩形里 + 落在书的高度上）。
                        // 细书脊在屏幕最左/最右处最容易点空，左右各放 16dp 宽容，取最近的一本
                        //
                        // 注意：model.px 是 prepare(scroll) 算出来的**屏幕坐标**（已经减过 scroll），
                        // 这里绝不能再 scroll + x —— 以前就是这么写的，等于把滚动量减了两次：
                        // 书架一滑远（scroll 几十上百 px），点左边那本就会按偏右上百 px 的位置去命中，
                        // 于是点儒道弹出的是最右边那本。直接拿屏幕 x 比屏幕 px 才对。
                        model.prepare(scroll)   // 用当下 scroll 现算一次，避免拿到上一帧还在动画的 px
                        val tapX = down.position.x
                        val dy = down.position.y
                        val tol = 16f * density
                        val vTol = 12f * density
                        var hit = -1
                        var bestD = Float.MAX_VALUE
                        for (i in model.items.indices) {
                            val it = model.items[i]
                            val w = model.fp[i].coerceAtLeast(it.t)
                            val top = model.baseline - it.h
                            if (dy < top - vTol || dy > model.baseline + vTol) continue
                            val x0 = model.px[i]
                            val x1 = x0 + w
                            if (x1 < -tol || x0 > model.width + tol) continue   // 整本都在屏外就别抢点击
                            val d = when {
                                tapX < x0 -> x0 - tapX
                                tapX > x1 -> tapX - x1
                                else -> 0f
                            }
                            if (d <= tol && d <= bestD) { bestD = d; hit = i }
                        }
                        val book = model.items.getOrNull(hit)
                        if (book == null) {
                            AppLog.i("desk", "点空 x=${tapX.toInt()} scroll=${scroll.toInt()} 书数=${model.items.size}")
                            return@awaitEachGesture
                        }
                        val wHit = model.fp[hit].coerceAtLeast(book.t)
                        AppLog.i(
                            "desk",
                            "点书 ${book.title} idx=$hit k=${model.kx.getOrNull(hit) ?: -1f} " +
                                "rect=${model.px[hit].toInt()}..${(model.px[hit] + wHit).toInt()} " +
                                "tap=${tapX.toInt()} d=${bestD.toInt()}"
                        )
                        pending = book.id
                        pendingIdx = hit
                        pendingAt = android.os.SystemClock.uptimeMillis()
                        // 手指一落就先把它推开一点：等滑动落定才动的空窗太长，看着像点不动
                        model.kx[hit] = maxOf(model.kx[hit], 0.45f)
                        tick += 1f
                        snapTo(hit)
                    } else {
                        val vx = -tracker.calculateVelocity().x
                        settleJob = scope.launch {
                            decayScroll(scroll, vx, model.minOffset(), model.maxOffset()) { v -> scroll = v }
                            animate(
                                initialValue = scroll,
                                targetValue = model.targetFor(model.indexNearestCenter(scroll)),
                                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
                            ) { value, _ -> scroll = value }
                        }
                    }
                }
            }
    ) {
        // 菜单开着就把整面书架糊掉：全屏高斯模糊，字浮在雾上
        Canvas(
            Modifier
                .fillMaxSize()
                .then(if (menuOpen) Modifier.blur(18.dp, BlurredEdgeTreatment.Rectangle) else Modifier)
        ) {
            tick
            // 不再拿 ready 把整排书压成 0：重建期间照旧画着旧的，新的一到就换，不会白一下
            val rv = reveal.value
            val pw = paper.value
            val gv = grow.value
            val vw = size.width
            val vh = size.height
            drawIntoCanvas { cv ->
                val nc = cv.nativeCanvas
                val fg = Paint().apply { isAntiAlias = true; isFilterBitmap = true }
                val dst = RectF()
                model.backdrop?.let { bd ->
                    dst.set(0f, 0f, vw, vh)
                    nc.drawBitmap(bd, null, dst, fg)
                }
                if (model.items.isNotEmpty()) drawDeskBooks(nc, model, scroll, rv, vw, vh, fg, dst)
                // 右上角：吊着的小秋千摆件（点它就是原来的「更多」）
                drawDeskEntry(nc, entryGeo(vw), entryFrames, fg, dst)
                // 打开：封面从架上放大到屏幕，再让纸盖上来
                if (gv > 0f && growIdx in model.items.indices) {
                    drawOpenCover(nc, model, growIdx, gv, vw, vh, fg, dst)
                }
                // 这层纸只服务于「点开书 → 放大 → 进阅读」这一趟；只要没有正在进行的放大（gv≈0），
                // 就算 paper 因为被取消停在 1 也绝不铺满屏，避免整屏发白看不出书架。
                if (pw > 0.01f && gv > 0.005f) {
                    fg.alpha = (255 * pw).toInt().coerceIn(0, 255)
                    fg.color = 0xFFF6F1E7.toInt()
                    nc.drawRect(0f, 0f, vw, vh, fg)
                    fg.alpha = 255
                }
            }
        }
        if (menuOpen) {
            DeskMenu(
                onDismiss = { menuOpen = false },
                onAdd = { menuOpen = false; onImport() },
                onClassic = { menuOpen = false; onClassic() }
            )
        }
    }
}

// ───────────────────────── 右上角摆件：内置贴图 + 30 帧摆动动画 ─────────────────────────
//
// 十种家养小动物（六种鸟 + 四种小兽）加一张绿植，全是内置的透明 PNG，不给用户自己传。
// 单张图太死：进桌面时把这张图按 30 帧烘成一个小动画（绕顶部绳结轻摆 + 上下微起伏），
// 循环播放，看着就是一只真挂在那儿晃的小东西。烘的是运行时位图，包里只存一张原图。

private object DeskEntryArt {
    /** 全部内置摆件：key 与中文名，顺序就是选择器里的顺序 */
    val KINDS: List<Pair<String, String>> = listOf(
        "parrot" to "金刚鹦鹉",
        "budgie" to "虎皮鹦鹉",
        "cockatiel" to "玄凤鹦鹉",
        "lovebird" to "桃脸牡丹",
        "white" to "白文鸟",
        "canary" to "金丝雀",
        "hamster" to "三线仓鼠",
        "goldham" to "金丝熊",
        "glider" to "蜜袋鼯",
        "chinchilla" to "龙猫",
        "plant" to "绿植秋千"
    )

    const val FRAMES = 30          // 一个循环 30 帧
    const val LOOP_MS = 1600L      // 一轮 1.6 秒
    const val ASPECT = 960f / 720f // 所有贴图都是 720×960
    const val SHIFT = 0.085f       // 整块上提贴图高度的比例，把绳子的「截面」顶出屏幕

    private val srcCache = HashMap<String, Bitmap?>()
    private val frameCache = HashMap<String, List<Bitmap>>()

    fun kind(): String {
        val k = Prefs.get("deskEntry", "parrot")
        return if (KINDS.any { it.first == k }) k else "parrot"
    }

    fun label(kind: String): String = KINDS.firstOrNull { it.first == kind }?.second ?: "金刚鹦鹉"

    fun idOf(kind: String): Int = when (kind) {
        "budgie" -> R.drawable.desk_entry_budgie
        "cockatiel" -> R.drawable.desk_entry_cockatiel
        "lovebird" -> R.drawable.desk_entry_lovebird
        "white" -> R.drawable.desk_entry_white
        "canary" -> R.drawable.desk_entry_canary
        "hamster" -> R.drawable.desk_entry_hamster
        "goldham" -> R.drawable.desk_entry_goldham
        "glider" -> R.drawable.desk_entry_glider
        "chinchilla" -> R.drawable.desk_entry_chinchilla
        "plant" -> R.drawable.desk_entry_plant
        else -> R.drawable.desk_entry_parrot
    }

    fun load(kind: String): Bitmap? = srcCache.getOrPut(kind) {
        runCatching {
            val res = AndroidApp.activity?.resources ?: return@runCatching null
            android.graphics.BitmapFactory.decodeResource(res, idOf(kind))
        }.getOrNull()
    }

    /** 按屏幕上的实际像素尺寸烘 30 帧；换摆件或换屏幕尺寸才重烘 */
    fun frames(kind: String, w: Int, h: Int): List<Bitmap> {
        if (w <= 0 || h <= 0) return emptyList()
        return frameCache.getOrPut("$kind:${w}x$h") { bake(load(kind), w, h) }
    }

    private fun bake(src: Bitmap?, w: Int, h: Int): List<Bitmap> {
        if (src == null) return emptyList()
        val out = ArrayList<Bitmap>(FRAMES)
        val m = Matrix()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val sx = w / src.width.toFloat()
        val sy = h / src.height.toFloat()
        for (i in 0 until FRAMES) {
            val p = i / FRAMES.toFloat()
            // 像真挂在绳上的摆件：绕顶部绳结慢慢荡，±2.6°，再叠一点点上下起伏
            val ang = 2.6f * sin(p * 2.0 * PI).toFloat()
            val bob = 1.2f * sin(p * 4.0 * PI).toFloat()
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            m.reset()
            m.setScale(sx, sy)
            m.postTranslate(0f, bob)
            m.postRotate(ang, w / 2f, 0f)
            c.drawBitmap(src, m, paint)
            out.add(bmp)
        }
        return out
    }
}

private class DeskEntryGeo(val left: Float, val top: Float, val right: Float, val bottom: Float)

private fun entryGeo(vw: Float): DeskEntryGeo {
    val w = vw * 0.30f
    val h = w * DeskEntryArt.ASPECT
    val right = vw - vw * 0.02f          // 右缘留 2% 空隙
    // 整块往上提 SHIFT：贴图顶边是「绳子被切断」的那一刀，摆在最上沿时一摆动就露出来，
    // 把这一刀顶到屏幕外，看着才像绳子从屏幕顶上垂下来
    val top = -h * DeskEntryArt.SHIFT
    return DeskEntryGeo(left = right - w, top = top, right = right, bottom = top + h)
}

private fun entryHit(x: Float, y: Float, g: DeskEntryGeo): Boolean =
    x >= g.left && x <= g.right && y >= g.top && y <= g.bottom

private fun drawDeskEntry(nc: Canvas, g: DeskEntryGeo, frames: List<Bitmap>, p: Paint, dst: RectF) {
    if (frames.isEmpty()) return
    // 按系统时钟挑帧：30 帧一轮，循环播放
    val t = android.os.SystemClock.uptimeMillis() % DeskEntryArt.LOOP_MS
    val idx = (t * DeskEntryArt.FRAMES / DeskEntryArt.LOOP_MS).toInt().coerceIn(0, frames.size - 1)
    dst.set(g.left, g.top, g.right, g.bottom)
    p.alpha = 255
    nc.drawBitmap(frames[idx], null, dst, p)
}

private fun drawDeskBooks(
    nc: Canvas,
    model: DeskModel,
    off: Float,
    rv: Float,
    vw: Float,
    vh: Float,
    p: Paint,
    dst: RectF
) {
    model.prepare(off)
    // 万一后台烘图那一趟没落到这本书上（被新一轮测量顶掉、或者单本烘失败了），
    // 这里当场补一张，绝不因为缺一张位图就让整本书消失
    for (b in model.items) {
        if (b.spineBmp == null) {
            b.spineBmp = runCatching { DeskArt.spine(b.title, b.argb, b.t.toInt(), b.h.toInt(), model.density) }.getOrNull()
        }
        if (b.coverBmp == null && b.realBmp == null) {
            b.coverBmp = runCatching { DeskArt.cover(b.title, b.argb, b.w.toInt(), b.h.toInt(), model.density) }.getOrNull()
        }
        if (b.spineBmp == null) AppLog.i("desk", "缺图 ${b.title} (h=${b.h.toInt()})")
    }
    val fIdx = model.focusIdx
    val fK = model.focusK
    val bmpGlow = model.glow
    if (bmpGlow != null && fIdx >= 0 && fK > 0.02f) {
        val sideF = model.bookH * 1.9f
        val cx = model.px[fIdx] + model.fp[fIdx] * 0.5f
        p.alpha = (150 * fK * rv).toInt().coerceIn(0, 255)
        nc.save()
        nc.translate(cx - sideF / 2f, model.baseline - sideF * 0.92f)
        nc.scale(sideF / bmpGlow.width, sideF / bmpGlow.height)
        nc.drawBitmap(bmpGlow, 0f, 0f, p)
        nc.restore()
    }
    p.alpha = 255

    val shadowBmp = model.shadowBmp
    if (shadowBmp != null) {
        for (i in model.items.indices) {
            val x = model.px[i]
            val w = model.fp[i] * 1.55f
            val cx = x + model.fp[i] * 0.5f
            if (cx + w < 0f || cx - w > vw) continue
            val hh = model.bookH * 0.075f
            dst.set(cx - w / 2f, model.baseline - hh, cx + w / 2f, model.baseline + hh)
            p.alpha = (235 * rv).toInt().coerceIn(0, 255)
            nc.drawBitmap(shadowBmp, null, dst, p)
        }
        p.alpha = 255
    }

    for (i in model.items.indices) {
        val item = model.items[i]
        val x = model.px[i]
        val footprint = model.fp[i]
        if (x > vw || x + footprint < 0f) continue
        val top = model.baseline - item.h
        val cs = model.cosA[i]
        val sn = model.sinA[i]
        p.alpha = (255 * rv).toInt().coerceIn(0, 255)

        val sw = item.t * sn
        if (sw > 0.8f) {
            dst.set(x, top, x + sw, model.baseline)
            val spineBmp = item.spineBmp
            if (spineBmp != null) nc.drawBitmap(spineBmp, null, dst, p)
            else {
                // 最后一层兜底：连位图都没烘出来，那就先铺一条书脊色，绝不空着
                p.color = Color.argb(
                    (255 * rv).toInt().coerceIn(0, 255),
                    Color.red(item.argb), Color.green(item.argb), Color.blue(item.argb)
                )
                nc.drawRect(dst, p)
                p.color = 0xFF000000.toInt()
            }
        }

        val vv = model.vis[i]
        if (vv > 0.02f) {
            val coverX = x + item.t * sn
            val cw = item.w * cs
            drawCoverFace(nc, item, coverX, top, cw, model.baseline, cs, sn, vv * rv, p, dst)
        }
    }
    p.alpha = 255
    p.color = 0xFF000000.toInt()
}

/**
 * 一本书的封面：自带真封面的按透视四边形贴上去；程序烘出来的封面是照正面平摊画的，
 * 保持原框直贴，不挤压、不裁剪、不补纸口。
 */
private fun drawCoverFace(
    nc: Canvas,
    item: DeskBook,
    left: Float,
    top: Float,
    cw: Float,
    bottom: Float,
    cs: Float,
    sn: Float,
    a: Float,
    p: Paint,
    dst: RectF
) {
    if (cw <= 0.6f) return
    val src = item.realBmp ?: item.coverBmp ?: return
    dst.set(left, top, left + cw, bottom)
    // 定稿画法（照调参面板拖出来的值写死）：封面就是一张干净的图，只做横向压缩
    // （cw = w·cos 转角），不剪切、不裁切、不补纸边、不压暗底部；立体感只靠下面两层随 sin 走的叠加。
    p.alpha = (255 * a).toInt().coerceIn(0, 255)
    nc.drawBitmap(src, null, dst, p)
    // 转动途中整块压暗：跟 sin² 衰减，完全张开（sn=0）自然为 0，不留固定底噪
    val shade = (sn * sn * SHADE_MAX).toInt()
    if (shade > 4) {
        p.color = Color.argb((shade * a).toInt().coerceIn(0, 255), 24, 15, 8)
        nc.drawRect(dst, p)
    }
    // 书脊侧折痕：同样只跟转动走，全开为 0
    val hingeA = HINGE_MAX * sn
    if (hingeA > 1f) {
        val hingeW = (cw * 0.07f).coerceAtLeast(0.5f)
        p.color = Color.argb((hingeA * a).toInt().coerceIn(0, 255), 20, 12, 6)
        nc.drawRect(left, top, left + hingeW, bottom, p)
    }
    p.alpha = 255
    p.color = 0xFF000000.toInt()
}

/** 书封的四角：左边贴着书脊立轴（满高不动），右边整体按纵深平移 shiftY —— 得到平行四边形 */
private val quadPath = Path()
private val pagePath = Path()
private val quadPts = FloatArray(8)
private val cropPts = FloatArray(8)
private val warpM = android.graphics.Matrix()
private val cropRect = android.graphics.Rect()

private fun coverQuad(dst: RectF, taper: Float, shiftY: Float) {
    val tl = dst.left + taper * 0.5f
    val tr = dst.right - taper * 0.5f
    quadPts[0] = tl; quadPts[1] = dst.top
    quadPts[2] = tr; quadPts[3] = dst.top + shiftY
    quadPts[4] = dst.right; quadPts[5] = dst.bottom + shiftY
    quadPts[6] = dst.left; quadPts[7] = dst.bottom
    quadPath.reset()
    quadPath.moveTo(quadPts[0], quadPts[1])
    quadPath.lineTo(quadPts[2], quadPts[3])
    quadPath.lineTo(quadPts[4], quadPts[5])
    quadPath.lineTo(quadPts[6], quadPts[7])
    quadPath.close()
}

/** 真封面：整张图直接映射进平行四边形（横向压缩 = 透视缩短），不裁切，别让图看着被啃掉 */
private fun coverWarp(src: Bitmap): Boolean {
    val dw = quadPts[4] - quadPts[6]
    val dh = quadPts[5] - quadPts[1]
    if (dw <= 0f || dh <= 0f) return false
    cropPts[0] = 0f; cropPts[1] = 0f
    cropPts[2] = src.width.toFloat(); cropPts[3] = 0f
    cropPts[4] = src.width.toFloat(); cropPts[5] = src.height.toFloat()
    cropPts[6] = 0f; cropPts[7] = src.height.toFloat()
    warpM.reset()
    return warpM.setPolyToPoly(cropPts, 0, quadPts, 0, 4)
}

/** 打开的那一刻：把这本书的封面从架上放大到屏幕中间偏上 */
private fun drawOpenCover(
    nc: Canvas,
    model: DeskModel,
    idx: Int,
    k: Float,
    vw: Float,
    vh: Float,
    p: Paint,
    dst: RectF
) {
    val item = model.items.getOrNull(idx) ?: return
    val cs = model.cosA[idx]
    val sn = model.sinA[idx]
    val top = model.baseline - item.h
    val fromX = model.px[idx] + item.t * sn
    val fromW = item.w * cs
    val ease = FastOutSlowInEasing.transform(k)
    val toW = vw * 0.88f
    val toH = toW / COVER_R
    val toX = (vw - toW) / 2f
    val toY = (vh - toH) / 2f - vh * 0.02f
    val x = fromX + (toX - fromX) * ease
    val y = top + (toY - top) * ease
    val w = fromW + (toW - fromW) * ease
    val h = item.h + (toH - item.h) * ease
    dst.set(x, y, x + w, y + h)
    val real = model.items[idx].realBmp
    if (real != null) {
        coverQuad(dst, 0f, 0f)
        if (coverWarp(real)) {
            p.alpha = 255
            nc.save()
            nc.clipPath(quadPath)
            nc.drawBitmap(real, warpM, p)
            nc.restore()
        }
    } else {
        model.items[idx].coverBmp?.let { nc.drawBitmap(it, null, dst, p) }
    }
}

@Composable
private fun DeskMenu(onDismiss: () -> Unit, onAdd: () -> Unit, onClassic: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        // 底下那层只负责接「点空白收起」，顺手把整屏压暗一点，字更清
        Box(
            Modifier
                .fillMaxSize()
                .background(C(0x3D1A1206))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null, onClick = onDismiss
                )
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DeskTextAction("导入书架", onAdd)
            Spacer(Modifier.height(34.dp))
            DeskTextAction("回到经典书架", onClassic)
        }
    }
}

/** 一行纯文字按钮：没有底、没有框；手指按下（或键盘选中）时，文字外面套一圈白描边 */
@Composable
private fun DeskTextAction(label: String, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val hot = pressed || focused
    Box(
        Modifier
            .focusable()
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 30.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (hot) {
            // 描边那层：同一个字、同一字号，只走 stroke
            Text(
                label,
                style = TextStyle(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.5.sp,
                    color = C(0xFFFFFFFF),
                    drawStyle = Stroke(width = 3.4f)
                )
            )
        }
        Text(
            label,
            style = TextStyle(
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.5.sp,
                color = C(0xFFF7F0E2)
            )
        )
    }
}
