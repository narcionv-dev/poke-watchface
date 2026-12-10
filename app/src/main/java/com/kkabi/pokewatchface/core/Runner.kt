package com.kkabi.pokewatchface.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class RunnerState { SPAWNING, RUNNING, LEAVING, DEAD }

/**
 * 무대를 뛰어다니는 포켓몬 한 마리.
 *
 * 이동(자유 곡선 주행), 서로 회피, 경계 반사, 2프레임 달리기 + 통통 튀기 + 기울기를 담당한다.
 */
class Runner(
    val species: Species,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val halfSize: Float,
    val speed: Float,
    val bobAmp: Float,
    val bobHz: Float,
    val bobPhase: Float,
    val tiltAmp: Float,
    val framePeriod: Float,
    val rnd: Random,
) {
    var state: RunnerState = RunnerState.RUNNING
    var stateTime = 0f
    var alpha = 1f
    var scale = 1f

    var frame = 0
    var frameClock = 0f
    var facing = if (vx >= 0f) 1 else -1
    var tilt = 0f

    var targetX = x
    var targetY = y
    var targetTimer = 0f
    var hop = 0f

    /** 화면에 그릴 때의 세로 흔들림까지 포함한 위치. */
    fun bounce(): Float = sin(stateTime * bobHz * 2f * PI.toFloat() + bobPhase) * bobAmp

    fun isVisible(): Boolean = state != RunnerState.DEAD && alpha > 0.01f

    fun update(dt: Float, stage: Stage, others: List<Runner>) {
        stateTime += dt
        when (state) {
            RunnerState.SPAWNING -> {
                val t = min(1f, stateTime / SPAWN_TIME)
                alpha = t
                scale = 0.55f + 0.45f * easeOutBack(t)
                if (t >= 1f) {
                    state = RunnerState.RUNNING
                    stateTime = 0f
                    scale = 1f
                }
            }

            RunnerState.LEAVING -> {
                val t = min(1f, stateTime / LEAVE_TIME)
                alpha = 1f - t
                scale = 1f - 0.35f * t
                // 점프하며 사라진다
                hop = -sin(t * PI.toFloat()) * 26f
                vx *= (1f - 1.2f * dt).coerceIn(0f, 1f)
                vy *= (1f - 1.2f * dt).coerceIn(0f, 1f)
                if (t >= 1f) state = RunnerState.DEAD
            }

            RunnerState.RUNNING -> move(dt, stage, others)
            RunnerState.DEAD -> Unit
        }
    }

    private fun move(dt: Float, stage: Stage, others: List<Runner>) {
        targetTimer -= dt
        if (targetTimer <= 0f || hypot(targetX - x, targetY - y) < halfSize * 0.8f) {
            val p = stage.pickPoint(rnd, halfSize + 4f)
            targetX = p.first
            targetY = p.second
            targetTimer = 2.2f + rnd.nextFloat() * 3.4f
        }

        // 목표 쪽으로 부드럽게 방향을 튼다. 살짝 곡선(사인) 주행을 섞어 기계적으로 보이지 않게.
        val dx = targetX - x
        val dy = targetY - y
        val dl = hypot(dx, dy).coerceAtLeast(1f)
        val curve = sin(stateTime * 1.7f + bobPhase) * 0.55f
        val dirX = dx / dl
        val dirY = dy / dl
        var desiredX = (dirX * cos(curve) - dirY * sin(curve)) * speed
        var desiredY = (dirX * sin(curve) + dirY * cos(curve)) * speed

        // 다른 포켓몬과 부드럽게 비켜 가기
        var sepX = 0f
        var sepY = 0f
        for (o in others) {
            if (o === this || !o.isVisible()) continue
            val ox = x - o.x
            val oy = y - o.y
            val od = hypot(ox, oy)
            val minD = halfSize + o.halfSize + 8f
            if (od < minD && od > 0.01f) {
                val force = (minD - od) / minD * 260f
                sepX += ox / od * force
                sepY += oy / od * force
            }
        }

        vx += ((desiredX - vx) * 2.6f + sepX) * dt
        vy += ((desiredY - vy) * 2.6f + sepY) * dt

        // 속도 상한 (회피로 튀는 것 방지)
        val sp = hypot(vx, vy)
        val maxSp = speed * 1.5f
        if (sp > maxSp) {
            vx = vx / sp * maxSp
            vy = vy / sp * maxSp
        }

        x += vx * dt
        y += vy * dt

        val fit = stage.constrain(x, y, vx, vy, halfSize + 2f)
        x = fit.x
        y = fit.y
        vx = fit.vx
        vy = fit.vy

        // 진행 방향에 따른 좌우 반전 (작은 흔들림에는 뒤집히지 않게 여유)
        if (vx > 8f) facing = 1 else if (vx < -8f) facing = -1

        // 기울기: 속도 방향 + 숨쉬는 흔들림
        val lean = (vy / speed).coerceIn(-1f, 1f) * tiltAmp
        tilt = lean + sin(stateTime * 3.1f + bobPhase) * tiltAmp * 0.35f

        // 2프레임 달리기
        frameClock += dt
        if (frameClock >= framePeriod) {
            frameClock -= framePeriod * (0.85f + rnd.nextFloat() * 0.3f)
            frame = frame xor 1
        }
    }

    companion object {
        const val SPAWN_TIME = 0.55f
        const val LEAVE_TIME = 0.9f

        fun easeOutBack(t: Float): Float {
            val c1 = 1.70158f
            val c3 = c1 + 1f
            val p = t - 1f
            return 1f + c3 * p * p * p + c1 * p * p
        }

        /** 새 포켓몬 한 마리를 무작위 성격으로 만든다. */
        fun spawn(
            species: Species,
            stage: Stage,
            halfSize: Float,
            rnd: Random,
            entering: Boolean = true,
        ): Runner {
            val p = stage.pickPoint(rnd, halfSize + 4f)
            val angle = rnd.nextFloat() * 6.2831855f
            val speed = halfSize * (2.0f + rnd.nextFloat() * 1.3f)
            val r = Runner(
                species = species,
                x = p.first,
                y = p.second,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                halfSize = halfSize,
                speed = speed,
                bobAmp = 2.4f + rnd.nextFloat() * 2.4f,
                bobHz = 1.9f + rnd.nextFloat() * 1.1f,
                bobPhase = rnd.nextFloat() * 6.2831855f,
                tiltAmp = 2.5f + rnd.nextFloat() * 2.5f,
                framePeriod = 0.10f + rnd.nextFloat() * 0.06f,
                rnd = rnd,
            )
            if (entering) {
                r.state = RunnerState.SPAWNING
                r.stateTime = 0f
                r.scale = 0.55f
                r.alpha = 0f
            }
            return r
        }
    }
}
