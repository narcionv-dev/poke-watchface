package com.kkabi.pokewatchface.core

import kotlin.math.PI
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
 *
 * 개체 수가 9~12마리로 늘어도 서로 겹쳐 뭉치지 않도록
 *  - 무리에서 나눠 받은 제 구역([slotAngle]) 안에서만 목표를 고르고
 *  - 가까워지면 부드럽게 밀어내며(척력)
 *  - 무대 가장자리는 부딪히기 전에 미리 방향을 튼다.
 */
class Runner(
    val species: Species,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val halfSize: Float,
    /** 발바닥에서 머리까지의 높이(px) — 무대 위쪽에서 머리가 잘리지 않게 자리를 고를 때 쓴다. */
    val headRoom: Float,
    val speed: Float,
    val bobAmp: Float,
    val bobHz: Float,
    val bobPhase: Float,
    val tiltAmp: Float,
    val framePeriod: Float,
    val rnd: Random,
    /** 같은 순간에 태어났을 때 서로 구분하는 번호 — 충돌 반발을 한 번만 적용하는 데 쓴다. */
    val seq: Int = 0,
) {
    /** 스프라이트 키를 미리 만들어 둔다 (렌더 루프에서 문자열을 새로 만들지 않게). */
    val spriteKeys: Array<String> = arrayOf("${species.id}_0", "${species.id}_1")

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

    /** 충돌로 톡 튀어오르는 중인 시간. 0보다 크면 홉이 그려진다. */
    var hopTimer = 0f
        private set

    /** 홉이 끝난 뒤 잠깐 쉬는 시간 — 연달아 뛰지 않게 */
    private var hopCooldown = 0f

    /** 부딫힌 횟수 (검증용) */
    var collisions = 0
        private set

    /** 무대 둘레에서 이 아이가 맡은 구역(라디안). 이웃과 겹치지 않게 골고루 나눠 갖는다. */
    var slotAngle = 0f
    var slotSpan = 6.2831855f

    fun assignSlot(angle: Float, span: Float) {
        slotAngle = angle
        slotSpan = span
        targetX = x
        targetY = y
        targetTimer = 0f
    }

    /** 화면에 그릴 때의 세로 흔들림까지 포함한 위치. */
    fun bounce(): Float = sin(stateTime * bobHz * 2f * PI.toFloat() + bobPhase) * bobAmp

    /** 부딫힘 반응: 잠깐 뛰어오르게 한다 (이미 뛰고 있거나 최근에 뛰었으면 무시). */
    fun startHop() {
        if (hopTimer <= 0f && hopCooldown <= 0f && state == RunnerState.RUNNING) {
            hopTimer = HOP_TIME
            hopCooldown = HOP_TIME + HOP_REST
            collisions++
        }
    }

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
                    chooseTarget(stage, others)
                    targetTimer = 2.2f + rnd.nextFloat() * 3.4f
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

            RunnerState.RUNNING -> {
                move(dt, stage, others)
                if (hopCooldown > 0f) hopCooldown -= dt
                if (hopTimer > 0f) {
                    hopTimer -= dt
                    if (hopTimer <= 0f) {
                        hopTimer = 0f
                        hop = 0f
                    } else {
                        // 0 → 1 로 가는 동안 포물선으로 떴다 내려온다
                        hop = -sin((1f - hopTimer / HOP_TIME) * PI.toFloat()) * HOP_HEIGHT
                    }
                }
            }
            RunnerState.DEAD -> Unit
        }
    }

    private fun move(dt: Float, stage: Stage, others: List<Runner>) {
        targetTimer -= dt
        if (targetTimer <= 0f || hypot(targetX - x, targetY - y) < halfSize * 0.8f) {
            chooseTarget(stage, others)
            targetTimer = 2.2f + rnd.nextFloat() * 3.4f
        }

        // 목표 쪽으로 부드럽게 방향을 튼다. 살짝 곡선(사인) 주행을 섞어 기계적으로 보이지 않게.
        val dx = targetX - x
        val dy = targetY - y
        val dl = hypot(dx, dy).coerceAtLeast(1f)
        val curve = sin(stateTime * 1.7f + bobPhase) * 0.55f
        val dirX = dx / dl
        val dirY = dy / dl
        // 개체마다 아주 느리게 속도가 오르내린다 (같이 달리는 느낌을 깨 준다)
        val surge = 1f + 0.16f * sin(stateTime * 0.55f + bobPhase * 1.7f)
        val sp = speed * surge
        var desiredX = (dirX * cos(curve) - dirY * sin(curve)) * sp
        var desiredY = (dirX * sin(curve) + dirY * cos(curve)) * sp

        // 다른 포켓몬과 확실히 비켜 가기 (겹치면 옆으로도 살짝 흘려 보낸다)
        var sepX = 0f
        var sepY = 0f
        val myAngle = kotlin.math.atan2(y - stage.cy, x - stage.cx)
        for (o in others) {
            if (o === this || !o.isVisible()) continue
            val ox = x - o.x
            val oy = y - o.y
            val od = hypot(ox, oy)
            val minD = separationDistance(o)
            if (od < minD) {
                if (od > 0.01f) {
                    val nx = ox / od
                    val ny = oy / od
                    // 톡 부딫히면 서로 반대 방향으로 튕기며 살짝 뛴다 (한 쌍당 한 번만 적용)
                    if (od < minD * COLLIDE_RATIO && seq < o.seq) {
                        collide(o, nx, ny)
                    }
                    val k = (minD - od) / minD
                    val force = k * k * 700f
                    sepX += nx * force
                    sepY += ny * force
                    // 정면으로 마주 보면 서로 밀기만 해 제자리에 서므로 살짝 돌려 준다
                    sepX += -ny * force * 0.35f
                    sepY += nx * force * 0.35f
                } else {
                    // 완전히 겹친 경우: 결정적으로 갈라놓는다
                    sepX += cos(bobPhase) * 420f
                    sepY += sin(bobPhase) * 420f
                }
            }
        }

        // 회피력이 목표 추적을 완전히 덮어 버리면 모두 제자리에 엉킨다 — 세기를 제한한다
        val sepMag = hypot(sepX, sepY)
        val sepCap = speed * 1.5f
        if (sepMag > sepCap) {
            sepX = sepX / sepMag * sepCap
            sepY = sepY / sepMag * sepCap
        }

        vx += ((desiredX - vx) * 3.2f + sepX) * dt
        vy += ((desiredY - vy) * 3.2f + sepY) * dt

        // 무대 가장자리에서는 부딪히기 전에 미리 방향을 틀어 준다 (부드러운 바운스)
        val rimD = stage.distanceFromCenter(x, y)
        val rimEdge = stage.outerLimit(myAngle, halfSize, headRoom)
        if (rimD > 0.01f && rimD > rimEdge - halfSize * 0.9f) {
            val k = ((rimD - (rimEdge - halfSize * 0.9f)) / (halfSize * 0.9f)).coerceIn(0f, 1f)
            val inward = 90f * k
            vx += -(x - stage.cx) / rimD * inward * dt
            vy += -(y - stage.cy) / rimD * inward * dt
        }

        // 속도 상한 (회피로 튀는 것 방지)
        val spd = hypot(vx, vy)
        val maxSp = speed * 1.6f
        if (spd > maxSp) {
            vx = vx / spd * maxSp
            vy = vy / spd * maxSp
        }

        x += vx * dt
        y += vy * dt

        val fit = stage.constrain(x, y, vx, vy, halfSize + 3f, headRoom)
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

    /** 두 개체가 이만큼 가까워지면 서로 밀어낸다. */
    fun separationDistance(other: Runner): Float =
        (halfSize + other.halfSize) * 0.80f + 10f

    /**
     * 부딫힘 리액션 — 법선 방향 상대 속도를 반발 계수만큼 되돌리고
     * 두 아이 모두 잠깐 점프(홉)하게 한다. 마주 보며 다가올 때만 튄다.
     */
    private fun collide(other: Runner, nx: Float, ny: Float) {
        val rel = (vx - other.vx) * nx + (vy - other.vy) * ny
        if (rel >= -COLLIDE_MIN_SPEED) return
        val j = -(1f + COLLISION_BOUNCE) * rel / 2f
        vx += j * nx
        vy += j * ny
        other.vx -= j * nx
        other.vy -= j * ny
        // 겹친 만큼 살짝 떼어 놓는다
        val push = halfSize * 0.10f
        x += nx * push
        y += ny * push
        other.x -= nx * push
        other.y -= ny * push
        startHop()
        other.startHop()
    }

    /**
     * 다음 목표점: 내 구역([slotAngle] ± [slotSpan]/2) 안에서 고른다.
     * 구역을 나눠 가졌기 때문에 9~12마리도 한쪽에 몰리지 않고 둘레에 골고루 흩어진다.
     */
    private fun chooseTarget(stage: Stage, others: List<Runner>) {
        var bestX = targetX
        var bestY = targetY
        var bestScore = -1e9f
        repeat(7) {
            val a = slotAngle + (rnd.nextFloat() - 0.5f) * slotSpan * 0.9f
            val t = 0.08f + rnd.nextFloat() * 0.84f
            val p = stage.ringPoint(a, t, halfSize + 2f, headRoom)
            var nearest = Float.MAX_VALUE
            for (o in others) {
                if (o === this || !o.isVisible()) continue
                val d = hypot(o.x - p.first, o.y - p.second)
                if (d < nearest) nearest = d
            }
            val travel = hypot(p.first - x, p.second - y)
            // 구역 안에서도 이웃과 조금 떨어지고, 너무 코앞은 피한다
            val score = nearest.coerceAtMost(400f) * 0.6f + min(travel, 300f) * 0.6f +
                rnd.nextFloat() * 40f
            if (score > bestScore) {
                bestScore = score
                bestX = p.first
                bestY = p.second
            }
        }
        targetX = bestX
        targetY = bestY
    }

    companion object {
        const val SPAWN_TIME = 0.55f
        const val LEAVE_TIME = 0.9f

        /** 충돌 반발 계수 — 크면 더 많이 튕긴다. */
        const val COLLISION_BOUNCE = 0.85f

        /** 이만큼 다가왔을 때를 '부딫힘'으로 본다 (분리 거리 대비). */
        const val COLLIDE_RATIO = 0.72f

        /** 마주 오는 속도가 이보다 느리면 그냥 비켜 가게 둔다 (px/s). */
        const val COLLIDE_MIN_SPEED = 6f

        /** 튀어오르는 시간과 높이 (px), 그리고 홉 사이 쉬는 시간 */
        const val HOP_TIME = 0.34f
        const val HOP_HEIGHT = 9f
        const val HOP_REST = 0.75f

        /** 같은 순간에 만든 개체를 구분하는 번호 */
        private var sequence = 0

        fun easeOutBack(t: Float): Float {
            val c1 = 1.70158f
            val c3 = c1 + 1f
            val p = t - 1f
            return 1f + c3 * p * p * p + c1 * p * p
        }

        /**
         * 새 포켓몬 한 마리를 무작위 성격으로 만든다.
         *
         * [at]을 주면 그 자리에서, [heading]을 주면 그 방향으로 출발한다.
         * 처음 무리를 만들 때는 무대 둘레에 골고루 나눠 세우는 데 쓴다.
         */
        fun spawn(
            species: Species,
            stage: Stage,
            halfSize: Float,
            rnd: Random,
            entering: Boolean = true,
            at: Pair<Float, Float>? = null,
            heading: Float? = null,
            spriteUnit: Float = 0f,
        ): Runner {
            val headRoom = species.headDots * spriteUnit
            val p = at ?: stage.pickPoint(rnd, halfSize + 5f, headRoom)
            val angle = heading ?: (rnd.nextFloat() * 6.2831855f)
            val speed = halfSize * (1.9f + rnd.nextFloat() * 1.15f)
            val r = Runner(
                species = species,
                x = p.first,
                y = p.second,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                halfSize = halfSize,
                headRoom = headRoom,
                speed = speed,
                bobAmp = 2.4f + rnd.nextFloat() * 2.4f,
                bobHz = 1.9f + rnd.nextFloat() * 1.1f,
                bobPhase = rnd.nextFloat() * 6.2831855f,
                tiltAmp = 2.5f + rnd.nextFloat() * 2.5f,
                framePeriod = 0.10f + rnd.nextFloat() * 0.06f,
                rnd = rnd,
                seq = sequence++,
            )
            if (entering) {
                r.state = RunnerState.SPAWNING
                r.stateTime = 0f
                r.scale = 0.55f
                r.alpha = 0f
            } else {
                r.targetX = p.first
                r.targetY = p.second
                r.targetTimer = 0.4f + rnd.nextFloat() * 1.6f
            }
            return r
        }
    }
}
