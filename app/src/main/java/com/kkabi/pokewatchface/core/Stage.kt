package com.kkabi.pokewatchface.core

import kotlin.math.hypot

/**
 * 원형 무대와 중앙 안전 영역(시간·날짜·걸음수가 있는 타원).
 *
 * 좌표는 모두 화면 픽셀. 포켓몬은 [radius] 안쪽, [safeA]x[safeB] 타원 바깥에서만 움직인다.
 */
class Stage(
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val safeA: Float,
    val safeB: Float,
) {
    /** 타원 안쪽이면 1보다 작다 (1 = 경계). */
    fun safeMetric(x: Float, y: Float, margin: Float = 0f): Float {
        val ex = (x - cx) / (safeA + margin)
        val ey = (y - cy) / (safeB + margin)
        return ex * ex + ey * ey
    }

    fun insideCircle(x: Float, y: Float, margin: Float = 0f): Boolean =
        hypot(x - cx, y - cy) <= radius - margin

    /** 무대 밖/안전 영역 안으로 들어간 상태를 되밀고, 속도를 반사시킨 결과. */
    data class Fit(val x: Float, val y: Float, val vx: Float, val vy: Float, val metric: Float)

    fun constrain(x: Float, y: Float, vx: Float, vy: Float, margin: Float): Fit {
        var nx = x
        var ny = y
        var nvx = vx
        var nvy = vy

        // 1) 원형 무대 바깥으로 나가면 원 안으로 되밀고 반사
        val dx = nx - cx
        val dy = ny - cy
        val d = hypot(dx, dy)
        val maxD = radius - margin
        if (d > maxD && d > 0.001f) {
            val ux = dx / d
            val uy = dy / d
            nx = cx + ux * maxD
            ny = cy + uy * maxD
            val dot = nvx * ux + nvy * uy
            if (dot > 0f) {
                nvx -= 2f * dot * ux
                nvy -= 2f * dot * uy
            }
        }

        // 2) 중앙 안전 영역에 닿으면 타원 경계로 밀어내고 법선 반사
        if (safeMetric(nx, ny, margin) < 1f) {
            var ex = (nx - cx) / (safeA + margin)
            var ey = (ny - cy) / (safeB + margin)
            var len = hypot(ex, ey)
            if (len < 0.001f) {
                // 정확히 한가운데면 아래쪽으로 밀어낸다
                ex = 0f
                ey = 1f
                len = 1f
            }
            ex /= len
            ey /= len
            nx = cx + ex * (safeA + margin)
            ny = cy + ey * (safeB + margin)

            val gx = ex / (safeA + margin)
            val gy = ey / (safeB + margin)
            val gl = hypot(gx, gy).coerceAtLeast(0.0001f)
            val ux = gx / gl
            val uy = gy / gl
            val dot = nvx * ux + nvy * uy
            if (dot < 0f) {
                nvx -= 2f * dot * ux
                nvy -= 2f * dot * uy
            }
        }
        return Fit(nx, ny, nvx, nvy, safeMetric(nx, ny, margin))
    }

    /** 목표 지점 후보: 안전 영역 밖, 원 안쪽. */
    fun pickPoint(rnd: kotlin.random.Random, margin: Float): Pair<Float, Float> {
        repeat(24) {
            val angle = rnd.nextFloat() * 6.2831855f
            // 타원 바깥 ~ 원 안쪽 사이의 정규화 반경
            val m = 1.06f + rnd.nextFloat() * 0.95f
            var x = cx + kotlin.math.cos(angle) * (safeA + margin) * m
            var y = cy + kotlin.math.sin(angle) * (safeB + margin) * m
            val dist = hypot(x - cx, y - cy)
            val maxD = radius - margin - 2f
            if (dist > maxD && dist > 0.001f) {
                x = cx + (x - cx) / dist * maxD
                y = cy + (y - cy) / dist * maxD
            }
            if (safeMetric(x, y, margin) > 1.02f) return x to y
        }
        return cx to cy + radius - margin - 4f
    }
}
