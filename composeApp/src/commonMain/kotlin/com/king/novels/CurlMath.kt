package com.king.novels

import kotlin.math.PI
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 纸绕过一根圆柱弯曲的几何（移植自 Lumi Books 的 PaperCurlGeometry）：
 * 以 x = 0 为书脊、x = width 为纸的自由边，d = n·p - c > 0 的点离开纸面、
 * 绕半径 r 的圆柱弯到 α 角，再以与圆柱相切的平纸继续。正面墨在卷筒上被压扁剪切，
 * 折回来的那半张露出纸背的镜像反字。
 */
data class CurlPose(val nx: Float, val ny: Float, val c: Float, val r: Float, val alpha: Float) {
    val isFlat: Boolean get() = r <= 0f

    companion object {
        val FLAT = CurlPose(1f, 0f, 0f, 0f, PaperCurl.WRAP)
    }
}

object PaperCurl {
    /** 卷起的纸走半圈，正反两面都在弯；只有超过半圈的部分平铺在上层。 */
    val WRAP = PI.toFloat()
    private const val R_HELD = 0.26f
    private const val R_END = 0.24f
    const val SHADOW_REACH = 0.075f
    /** 纸背透出的镜像墨浓度。翻页时整张纸必须和静止页同色，所以不透任何墨。 */
    const val BACK_INK = 0f

    /** s 为越过折线的弧长，结果写进 out。 */
    inline fun bend(pose: CurlPose, s: Float, out: BendResult) {
        val r = pose.r
        val a = pose.alpha
        if (s <= 0f) {
            out.offset = s; out.z = 0f; out.theta = 0f
        } else if (s <= a * r) {
            val t = s / r
            out.offset = r * sin(t); out.z = r * (1f - cos(t)); out.theta = t
        } else {
            val rest = s - a * r
            out.offset = r * sin(a) + rest * cos(a)
            out.z = r * (1f - cos(a)) + rest * sin(a)
            out.theta = a
        }
    }

    /** 弯折后位置往回移动 travel 所需的弧长。 */
    fun arcForTravel(travel: Float, r: Float, alpha: Float): Float {
        if (travel <= 0f) return 0f
        val rollTravel = r * (alpha - sin(alpha))
        if (travel <= rollTravel) return r * thetaForDeficit(travel / r)
        return (travel + r * sin(alpha) - alpha * r * cos(alpha)) / (1f - cos(alpha))
    }

    /** 解 θ - sin θ = k，θ ∈ [0, π]。 */
    fun thetaForDeficit(k: Float): Float {
        if (k <= 0f) return 0f
        var t = min(cbrt(6f * k), PI.toFloat())
        repeat(6) {
            val slope = 1f - cos(t)
            if (slope < 1e-6f) return t
            t = (t - (t - sin(t) - k) / slope).coerceIn(0f, PI.toFloat())
        }
        return t
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun radius(u: Float, span: Float): Float =
        span * (R_HELD + (R_END - R_HELD) * smoothstep(0.45f, 0.95f, u))

    fun endRadiusFraction() = R_END

    /**
     * 纸面明暗。压暗暖色纸会让它显得更黄，一翻页整页就"变成另一种纸"，
     * 所以正反两面一律不染色：立体感只靠几何折角和外缘的投影。
     */
    fun frontShade(theta: Float): Float = 1f

    /** 纸背：就是同一张纸，不做任何压暗。 */
    fun backShade(theta: Float): Float = 1f
}

class BendResult {
    var offset = 0f
    var z = 0f
    var theta = 0f
}

/** 一次翻页按进度 u 参数化：0 是平纸，1 是整张纸连同投影一起翻出屏幕。 */
class CurlPath(val width: Float, val height: Float) {
    val span = max(1f, min(width, height))
    val shadowReach = span * PaperCurl.SHADOW_REACH
    val travel = 2f * width - (PI.toFloat() - 2f) * span * PaperCurl.endRadiusFraction() +
        2f * shadowReach + 4f

    fun radius(u: Float) = PaperCurl.radius(u, span)

    fun pose(u: Float, tilt: Float, grabY: Float, keepSpine: Boolean): CurlPose {
        if (!u.isFinite() || u * travel <= 0.5f) return CurlPose.FLAT
        var pose = solve(u, if (tilt.isFinite()) tilt else 0f, grabY)
        if (keepSpine && pose.ny != 0f && !bound(pose)) {
            val straight = solve(u, 0f, grabY)
            pose = if (straight.c < 0f) straight else {
                var lo = 0f
                var hi = tilt
                repeat(12) {
                    val mid = (lo + hi) / 2f
                    if (bound(solve(u, mid, grabY))) lo = mid else hi = mid
                }
                solve(u, lo, grabY)
            }
        }
        return pose
    }

    /** 卷筒顶点在手指那一行的屏幕 x，随 u 减小。 */
    fun rollEdgeX(u: Float, tilt: Float, grabY: Float): Float {
        if (u * travel <= 0.5f) return width
        val r = radius(u)
        val s = PaperCurl.arcForTravel(u * travel, r, PaperCurl.WRAP)
        val pose = solve(u, tilt, grabY)
        val reach = if (s < r * PI.toFloat() / 2f) r * sin(s / r) else r
        return (pose.c + reach - pose.ny * grabY) / pose.nx
    }

    fun progressForRollEdge(x: Float, tilt: Float, grabY: Float): Float {
        if (x >= width) return 0f
        var lo = 0f
        var hi = 1f
        repeat(22) {
            val mid = (lo + hi) / 2f
            if (rollEdgeX(mid, tilt, grabY) > x) lo = mid else hi = mid
        }
        return (lo + hi) / 2f
    }

    private fun bound(pose: CurlPose) = pose.c >= max(0f, pose.ny * height) - 0.5f

    private fun solve(u: Float, tilt: Float, grabY: Float): CurlPose {
        val nx = cos(tilt)
        val ny = sin(tilt)
        val r = radius(u)
        val s = PaperCurl.arcForTravel(u * travel, r, PaperCurl.WRAP)
        return CurlPose(nx, ny, nx * width + ny * grabY - s, r, PaperCurl.WRAP)
    }
}
