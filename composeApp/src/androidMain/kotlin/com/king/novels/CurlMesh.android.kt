package com.king.novels

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private class MeshCache {
    var cols = 0
    var rows = 0
    var front = FloatArray(0)
    var back = FloatArray(0)
    var frontColors = IntArray(0)
    var backColors = IntArray(0)
    var dot: Bitmap? = null
    var dotColor = 0

    fun ensure(c: Int, r: Int): Boolean {
        val need = c != cols || r != rows
        if (need) {
            cols = c
            rows = r
            val count = (c + 1) * (r + 1)
            front = FloatArray(count * 2)
            back = FloatArray(count * 2)
            frontColors = IntArray(count)
            backColors = IntArray(count)
        }
        return need
    }

    fun paperDot(argb: Int): Bitmap {
        val existing = dot
        if (existing != null && !existing.isRecycled && dotColor == argb) return existing
        existing?.recycle()
        dotColor = argb
        return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(argb)
        }.also { dot = it }
    }
}

private val mesh = MeshCache()
private val bend = BendResult()
private val pagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
private val inkPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
private val shadowPaint = Paint()
private val rectF = RectF()

/** paper 色的明暗：按 shade 把纸色整体压暗，而不是换成灰色。 */
private fun paperShade(argb: Int, shade: Float): Int {
    val s = shade.coerceIn(0f, 1f)
    val a = (argb ushr 24) and 0xFF
    val r = (((argb shr 16) and 0xFF) * s).roundToInt().coerceIn(0, 255)
    val g = (((argb shr 8) and 0xFF) * s).roundToInt().coerceIn(0, 255)
    val b = ((argb and 0xFF) * s).roundToInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

actual fun drawCurlMesh(
    canvas: androidx.compose.ui.graphics.Canvas,
    sheet: ImageBitmap,
    under: ImageBitmap,
    pose: CurlPose,
    width: Float,
    height: Float,
    mirror: Boolean,
    paperArgb: Int
) {
    val nc = canvas.nativeCanvas
    val sheetBmp = sheet.asAndroidBitmap()
    val underBmp = under.asAndroidBitmap()
    rectF.set(0f, 0f, width, height)
    nc.drawBitmap(underBmp, null, rectF, pagePaint)
    if (pose.isFlat) {
        nc.drawBitmap(sheetBmp, null, rectF, pagePaint)
        return
    }
    // 往回翻整个画布左右翻一次，纸就从左边卷回来（贴的是镜像过的整页，字才正）
    if (mirror) {
        nc.save()
        nc.scale(-1f, 1f, width / 2f, 0f)
    }
    drawUnderShadow(nc, pose, width, height)
    val back = buildMesh(pose, width, height, paperArgb)
    val dot = mesh.paperDot(paperArgb)
    nc.drawBitmapMesh(dot, mesh.cols, mesh.rows, mesh.front, 0, mesh.frontColors, 0, null)
    nc.drawBitmapMesh(sheetBmp, mesh.cols, mesh.rows, mesh.front, 0, mesh.frontColors, 0, pagePaint)
    if (back) {
        nc.drawBitmapMesh(dot, mesh.cols, mesh.rows, mesh.back, 0, mesh.backColors, 0, null)
        // 纸背不透墨（BACK_INK = 0）：翻页时卷起的纸和纸面同色，不再压暗变黄
        if (PaperCurl.BACK_INK > 0.001f) {
            inkPaint.alpha = (PaperCurl.BACK_INK * 255f).roundToInt()
            nc.drawBitmapMesh(sheetBmp, mesh.cols, mesh.rows, mesh.back, 0, mesh.backColors, 0, inkPaint)
        }
    }
    if (mirror) nc.restore()
}

/** 掀起的纸投在下页上的阴影：贴边一层窄晕 + 外侧一层漫射，两层分开画才有层次。 */
private fun drawUnderShadow(nc: Canvas, pose: CurlPose, width: Float, height: Float) {
    val start = pose.c + pose.r
    val unit = min(width, height)
    val nearLen = (unit * 0.05f).coerceAtLeast(6f)
    val farLen = (unit * PaperCurl.SHADOW_REACH * 0.92f).coerceAtLeast(nearLen * 1.5f)
    fun sx(offset: Float) = pose.nx * offset
    fun sy(offset: Float) = pose.ny * offset
    rectF.set(0f, 0f, width, height)

    // 远处漫射：很浅，负责把纸从下一页上"抬起来"
    shadowPaint.shader = LinearGradient(
        sx(start), sy(start), sx(start + farLen), sy(start + farLen),
        intArrayOf(0x0C000000, 0x06000000, 0x02000000, 0),
        floatArrayOf(0f, 0.42f, 0.72f, 1f), Shader.TileMode.CLAMP
    )
    nc.drawRect(rectF, shadowPaint)

    // 贴边窄晕：纸边和底页之间的硬接触，短、稍深
    shadowPaint.shader = LinearGradient(
        sx(start - 1f), sy(start - 1f), sx(start + nearLen), sy(start + nearLen),
        intArrayOf(0x12000000, 0x08000000, 0),
        floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP
    )
    nc.drawRect(rectF, shadowPaint)
    shadowPaint.shader = null
}

private fun buildMesh(pose: CurlPose, width: Float, height: Float, paperArgb: Int): Boolean {
    // 顶点数决定每帧四次 drawBitmapMesh 的开销；36x~88 在手机上看不出折，帧率稳得多
    val cols = 36
    val rowCount = (cols * height / width).roundToInt().coerceIn(40, 96)
    mesh.ensure(cols, rowCount)
    val half = (PI / 2.0).toFloat()
    // drawBitmapMesh 的顶点色是「乘」在位图像素上的，而位图底色本身就是纸色：
    // 顶点色必须用白色做基准（乘 1 不变），否则卷起的纸会被乘成更暗更黄的一档，
    // 一翻页纸面就和下面的纸不是一个颜色。
    val base = 0xFFFFFFFF.toInt()
    val apexFront = paperShade(base, 1f)
    val apexBack = paperShade(base, PaperCurl.backShade(half))
    var hasBack = false
    var v = 0
    for (j in 0..rowCount) {
        val sy = j * height / rowCount
        for (i in 0..cols) {
            val sx = i * width / cols
            val qn = pose.nx * sx + pose.ny * sy
            val qt = -pose.ny * sx + pose.nx * sy
            PaperCurl.bend(pose, qn - pose.c, bend)
            val backFacing = bend.theta > half
            val frontOffset = if (backFacing) pose.r else bend.offset
            val backOffset = if (backFacing) bend.offset else pose.r
            place(mesh.front, v, pose, frontOffset, qt)
            place(mesh.back, v, pose, backOffset, qt)
            mesh.frontColors[v] =
                if (backFacing) apexFront else paperShade(base, PaperCurl.frontShade(bend.theta))
            mesh.backColors[v] =
                if (backFacing) paperShade(base, PaperCurl.backShade(bend.theta)) else apexBack
            if (backFacing) hasBack = true
            v++
        }
    }
    return hasBack
}

private fun place(out: FloatArray, vertex: Int, pose: CurlPose, offset: Float, qt: Float) {
    val n = pose.c + offset
    out[vertex * 2] = pose.nx * n - pose.ny * qt
    out[vertex * 2 + 1] = pose.ny * n + pose.nx * qt
}
