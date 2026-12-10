package com.kkabi.pokewatchface.core

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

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

    /** 그 방향으로 안전 타원 경계(마진 포함)까지의 거리. */
    fun innerDistance(angle: Float, margin: Float): Float {
        val ca = cos(angle)
        val sa = sin(angle)
        val a = safeA + margin
        val b = safeB + margin
        return 1f / sqrt((ca * ca) / (a * a) + (sa * sa) / (b * b))
    }

    /**
     * 이 방향에서 개체가 들어갈 수 있는 바깥 한계 반경.
     * [headRoom]은 발바닥에서 머리까지의 높이(px) — 위쪽으로 길게 솟은 포켓몬이
     * 화면 원 밖으로 머리를 내밀지 않게 반경을 줄인다.
     */
    fun outerLimit(angle: Float, margin: Float, headRoom: Float): Float {
        val rm = radius - margin
        val flat = rm - 2f
        if (headRoom <= 0.1f) return flat
        // 머리는 화면 가장자리 9px 앞까지만 허용 (몸통 여유와 별개)
        val headRm = radius - 9f
        val sa = sin(angle)
        val ca = cos(angle)
        val disc = headRm * headRm - headRoom * headRoom * ca * ca
        if (disc <= 0f) return 0f
        val byHead = headRoom * sa + sqrt(disc)
        return minOf(flat, byHead)
    }

    /**
     * 무대 띠(안전 타원 바깥 ~ 원 경계 안쪽) 안의 점.
     *
     * @param angle   중심에서 본 방향(라디안)
     * @param radialT 0 = 안쪽 경계 바로 밖, 1 = 바깥 경계 바로 안
     * @param margin  개체 반지름 등 여유
     * @param headRoom 발바닥 위로 솟은 높이(px)
     */
    fun ringPoint(angle: Float, radialT: Float, margin: Float, headRoom: Float = 0f): Pair<Float, Float> {
        val near = innerDistance(angle, margin) * 1.02f
        val far = outerLimit(angle, margin, headRoom).coerceAtLeast(near + 1f)
        val t = near + (far - near) * radialT.coerceIn(0f, 1f)
        return (cx + cos(angle) * t) to (cy + sin(angle) * t)
    }

    /**
     * 이 방향에 세울 수 있는 최대 머리 높이(px).
     * 머리끝이 (1) 화면 원 밖으로 나가지 않고 (2) 가운데 글자 영역을 덮지 않는 높이.
     * 위쪽은 원 가장자리에 걸리고, 아래쪽은 머리가 글자 쪽으로 올라오면 안 된다.
     */
    fun headCapacity(angle: Float, margin: Float): Float {
        val near = innerDistance(angle, margin) * 1.02f
        val fx = cx + cos(angle) * near
        val fy = cy + sin(angle) * near

        fun headFits(h: Float): Boolean {
            val hx = fx
            val hy = fy - h
            val insideCircle = hypot(hx - cx, hy - cy) <= radius - 9f
            val outsideText = safeMetric(hx, hy, 5f) >= 1f
            return insideCircle && outsideText
        }

        if (!headFits(0f)) return 0f
        var lo = 0f
        var hi = 220f
        repeat(16) {
            val mid = (lo + hi) / 2f
            if (headFits(mid)) lo = mid else hi = mid
        }
        return lo
    }

    /** 원형 무대 중심에서의 거리. */
    fun distanceFromCenter(x: Float, y: Float): Float = hypot(x - cx, y - cy)

    /** 무대 밖/안전 영역 안으로 들어간 상태를 되밀고, 속도를 반사시킨 결과. */
    data class Fit(val x: Float, val y: Float, val vx: Float, val vy: Float, val metric: Float)

    fun constrain(x: Float, y: Float, vx: Float, vy: Float, margin: Float, headRoom: Float = 0f): Fit {
        var nx = x
        var ny = y
        var nvx = vx
        var nvy = vy

        // 1) 원형 무대 바깥으로 나가면 원 안으로 되밀고 반사
        val dx = nx - cx
        val dy = ny - cy
        val d = hypot(dx, dy)
        val maxD = if (headRoom > 0.1f) {
            outerLimit(kotlin.math.atan2(dy, dx), margin, headRoom)
        } else {
            radius - margin
        }
        if (d > maxD && d > 0.001f) {
            val ux = dx / d
            val uy = dy / d
            nx = cx + ux * maxD
            ny = cy + uy * maxD
            val dot = nvx * ux + nvy * uy
            if (dot > 0f) {
                // 살짝만 튕기고 나머지는 벽을 따라 미끄러진다 (부드러운 바운스)
                nvx -= 1.35f * dot * ux
                nvy -= 1.35f * dot * uy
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
                nvx -= 1.35f * dot * ux
                nvy -= 1.35f * dot * uy
            }
        }
        return Fit(nx, ny, nvx, nvy, safeMetric(nx, ny, margin))
    }

    /** 목표 지점 후보: 안전 영역 밖, 원 안쪽. */
    fun pickPoint(rnd: kotlin.random.Random, margin: Float, headRoom: Float = 0f): Pair<Float, Float> {
        val a = safeA + margin
        val b = safeB + margin
        repeat(24) {
            val angle = rnd.nextFloat() * 6.2831855f
            val ca = cos(angle)
            val sa = sin(angle)
            // 그 방향으로 안전 타원 경계까지의 거리
            val toEllipse = 1f / sqrt((ca * ca) / (a * a) + (sa * sa) / (b * b))
            val near = toEllipse * 1.04f
            val maxD = outerLimit(angle, margin, headRoom)
            if (maxD <= near) return@repeat
            val t = near + rnd.nextFloat() * (maxD - near)
            val x = cx + ca * t
            val y = cy + sa * t
            if (safeMetric(x, y, margin) > 1.02f) return x to y
        }
        // 마지막 수단: 아래쪽 띠의 가운데
        val bottom = 1f / sqrt(1f / (b * b))
        val mid = (bottom * 1.04f + (radius - margin - 2f)) / 2f
        return cx to cy + mid.coerceAtMost(radius - margin - 2f)
    }
}
