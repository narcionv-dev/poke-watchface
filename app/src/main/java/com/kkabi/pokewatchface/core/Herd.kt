package com.kkabi.pokewatchface.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

/**
 * 무리 관리: 12~15마리를 1·2세대가 고르게 섞어 유지하고,
 * 18~25초마다 일부만 점프해 나가고 새 포켓몬이 하나씩 들어와 자연스럽게 세대를 바꾼다.
 *
 * 원형 무대 둘레를 [targetCount]개의 구역으로 똑같이 나누고, 한 마리씩 구역을 하나씩 맡는다.
 * 각자는 자기 구역 안에서만 목표를 골라 뛰어다니므로, 몇 마리로 늘려도
 * 한쪽에 몰리거나 반대쪽이 비는 일이 생기지 않는다.
 * 나간 아이의 구역은 새로 들어온 아이가 그대로 이어받는다.
 * 키 큰 포켓몬은 위아래 좁은 자리에 얹히면 머리가 화면 밖으로 나가므로
 * 구역 안에서 좌우로 조금 돌려 세운다.
 */
class Herd(
    private val stage: Stage,
    val targetCount: Int,
    seed: Long,
    private val halfSize: Float,
    /** 스프라이트 1도트가 화면에서 몇 px인지 (키 높이 계산용) */
    private val spriteUnit: Float = 0f,
) {
    val runners = mutableListOf<Runner>()
    private val rnd = Random(seed)

    /** 구역 폭과 시작 각도 — 무대 둘레를 targetCount로 똑같이 나눈다. */
    private val slotSpan = (2f * PI.toFloat()) / targetCount.coerceAtLeast(1)
    private val slotBase = rnd.nextFloat() * slotSpan

    /** 구역 번호 → 그 구역을 맡은 아이 (비어 있으면 null) */
    private val slotOwner = arrayOfNulls<Runner>(targetCount)

    /** 새로 들어올 아이가 이미 차지해 둔 구역 (아직 입장 전) */
    private val slotReserved = BooleanArray(targetCount)

    private class Pending(val species: Species, val slot: Int) {
        var delay = 0f
    }

    private val joinQueue = ArrayDeque<Pending>()

    /**
     * 무리 구성(누가 무대에 있고 누가 들어올 예정인지)이 바뀔 때마다 올라가는 번호.
     * 스프라이트 캐시가 이 번호를 보고 필요한 종만 읽고, 빠진 종의 비트맵을 해제한다.
     */
    var rosterVersion = 0
        private set

    private val liveSpecies = LinkedHashSet<String>()
    private var liveVersion = -1

    /** 지금 무대에 있거나 곧 들어올 종 — 이 종의 스프라이트만 메모리에 있으면 된다. */
    val liveSpeciesIds: Set<String>
        get() {
            if (liveVersion != rosterVersion) {
                liveSpecies.clear()
                runners.forEach { if (it.state != RunnerState.DEAD) liveSpecies += it.species.id }
                joinQueue.forEach { liveSpecies += it.species.id }
                liveVersion = rosterVersion
            }
            return liveSpecies
        }

    var cycleTimer = 6f + rnd.nextFloat() * 4f
        private set
    var cyclePeriod = 21f
        private set
    var transitions = 0
        private set

    val pendingCount: Int get() = joinQueue.size

    init {
        val plan = composition()
        val chosen = pickSpecies(plan.first, plan.second)
        // 키 큰 아이에게는 위아래가 넓은(좌우) 구역을 먼저 준다
        val slotOrder = (0 until chosen.size).sortedByDescending { maxHeadAt(it) }
        val byHeight = chosen.sortedByDescending { it.headDots }
        byHeight.forEachIndexed { k, species ->
            val index = slotOrder[k]
            val angle = slotAngleAt(index)
            val headRoom = species.headDots * spriteUnit
            val spot = stage.ringPoint(angle, 0.15f + rnd.nextFloat() * 0.7f, halfSize + 2f, headRoom)
            // 둘레를 따라 달리되, 절반은 반대로 돌아 서로 마주 보지 않게
            val heading = angle + (if (k % 2 == 0) PI.toFloat() / 2f else -PI.toFloat() / 2f) +
                (rnd.nextFloat() - 0.5f) * 0.7f
            val runner = Runner.spawn(
                species, stage, halfSize, rnd,
                entering = false,
                at = spot,
                heading = heading,
                spriteUnit = spriteUnit,
            )
            runner.assignSlot(angle, slotSpan)
            runners += runner
            slotOwner[index] = runner
        }
        rosterVersion++
    }

    private fun slotAngleAt(i: Int): Float = slotBase + i * slotSpan

    private fun maxHeadAt(i: Int): Float = stage.headCapacity(slotAngleAt(i), halfSize + 2f)

    /** 이 구역에 이 아이를 세웠을 때 머리가 넘치는 정도(px). */
    private fun overage(slot: Int, runner: Runner): Float =
        (runner.headRoom - maxHeadAt(slot)).coerceAtLeast(0f)

    /**
     * 키 큰 아이가 좁은 구역(위쪽 가장자리·아래 글자 자리)을 받으면
     * 다른 주인과 자리를 맞바꿔 머리가 넘치는 정도를 가장 많이 줄인다.
     * (자리를 바꾼 두 아이는 새 구역으로 달려 간다)
     */
    private fun ensureFits(index: Int, runner: Runner) {
        val current = overage(index, runner)
        if (current <= 0.1f) return
        var bestGain = 0f
        var bestSlot = -1
        for (i in slotOwner.indices) {
            if (i == index) continue
            val other = slotOwner[i] ?: continue
            if (other.state == RunnerState.DEAD) continue
            val now = current + overage(i, other)
            val after = overage(i, runner) + overage(index, other)
            val gain = now - after
            if (gain > bestGain + 0.1f) {
                bestGain = gain
                bestSlot = i
            }
        }
        if (bestSlot < 0) return
        val other = slotOwner[bestSlot] ?: return
        slotOwner[index] = other
        slotOwner[bestSlot] = runner
        other.assignSlot(slotAngleAt(index), slotSpan)
        runner.assignSlot(slotAngleAt(bestSlot), slotSpan)
    }

    /** (1세대 수, 2세대 수) — 한 번에 9~12마리, 양쪽 모두 최소 2마리. 5+5 / 6+5 처럼 섞는다. */
    private var planCache: Pair<Int, Int>? = null

    fun composition(): Pair<Int, Int> {
        planCache?.let { return it }
        val base = (targetCount / 2f).toInt().coerceAtLeast(2)
        val swing = if (targetCount >= 5 && rnd.nextBoolean()) 1 else 0
        val g1 = (base + swing).coerceAtMost(targetCount - 2)
        val g2 = (targetCount - g1).coerceAtLeast(2)
        return (g1 to g2).also { planCache = it }
    }

    private fun presentSpecies(): MutableSet<String> {
        val set = runners.filter { it.state != RunnerState.DEAD }.map { it.species.id }.toMutableSet()
        joinQueue.forEach { set += it.species.id }
        return set
    }

    private fun pickSpecies(n1: Int, n2: Int): List<Species> {
        val used = presentSpecies()
        var tall = 0
        val picked = mutableListOf<Species>()
        fun takePool(gen: Int, n: Int) {
            val pool = SpeciesCatalog.of(gen)
                .filter { it.id !in used && (tall >= MAX_TALL || !it.isTall) }
                .shuffled(rnd)
            pool.take(n).forEach {
                picked += it
                used += it.id
                if (it.isTall) tall++
            }
        }
        takePool(1, n1)
        takePool(2, n2)
        // 풀이 모자라면(오래 켜 둔 경우) 전체에서 채운다
        if (picked.size < n1 + n2) {
            SpeciesCatalog.all.filter { it.id !in used && (tall >= MAX_TALL || !it.isTall) }
                .shuffled(rnd)
                .take(n1 + n2 - picked.size)
                .forEach {
                    picked += it
                    used += it.id
                    if (it.isTall) tall++
                }
        }
        return picked
    }

    /** 지금 무리의 세대 균형을 보고 새로 들어올 세대를 정한다. */
    private fun nextSpeciesForBalance(): Species {
        val alive = runners.filter { it.state != RunnerState.DEAD && it.state != RunnerState.LEAVING }
        val used = presentSpecies()
        val c1 = alive.count { it.species.gen == 1 }
        val c2 = alive.count { it.species.gen == 2 }
        val wantGen = when {
            c1 < c2 -> 1
            c2 < c1 -> 2
            else -> if (rnd.nextBoolean()) 1 else 2
        }
        // 키 큰 아이는 좁은 구역에 설 자리가 없으니 무리에 몇 마리까지만
        val tallFull = runners.count { it.isVisible() && it.state != RunnerState.LEAVING && it.species.isTall } >= MAX_TALL
        val pool = SpeciesCatalog.of(wantGen).filter { it.id !in used && (!tallFull || !it.isTall) }
        if (pool.isNotEmpty()) return pool.random(rnd)
        val anyPool = SpeciesCatalog.of(wantGen)
        val otherGen = SpeciesCatalog.of(if (wantGen == 1) 2 else 1)
            .filter { it.id !in used && (!tallFull || !it.isTall) }
        return (if (otherGen.isNotEmpty()) otherGen else anyPool).random(rnd)
    }

    /** 비어 있는 구역 번호. 없으면 -1. */
    private fun freeSlot(): Int {
        for (i in slotOwner.indices) {
            if (slotReserved[i]) continue
            val owner = slotOwner[i]
            if (owner == null || owner.state == RunnerState.DEAD) return i
        }
        return -1
    }

    /** 구역을 하나 잡아 둔다 (대기열에 넣을 때 서로 같은 구역을 받지 않게). */
    private fun reserveSlot(): Int {
        val slot = freeSlot()
        if (slot >= 0) slotReserved[slot] = true
        return slot
    }

    fun update(dt: Float) {
        cycleTimer -= dt
        if (cycleTimer <= 0f) startTransition()

        // 대기 중인 새 포켓몬을 하나씩 들여보낸다 (지연만 줄여 쓴다 — 매 프레임 새 객체를 만들지 않는다)
        val head = joinQueue.firstOrNull()
        if (head != null) {
            head.delay -= dt
            if (head.delay <= 0f) {
                joinQueue.removeFirst()
                admit(head)
            }
        }

        for (r in runners) r.update(dt, stage, runners)
        if (runners.removeAll { it.state == RunnerState.DEAD }) rosterVersion++

        // 혹시 무리가 비면 즉시 채운다 (전환 중 오류 대비)
        while (runners.size + joinQueue.size < targetCount - 1) {
            joinQueue.addLast(Pending(nextSpeciesForBalance(), reserveSlot()).apply { delay = 0.3f })
            rosterVersion++
        }
    }

    /** 새 포켓몬을 맡은 구역에 들인다. */
    private fun admit(pending: Pending) {
        val headRoom = pending.species.headDots * spriteUnit
        val index = if (pending.slot in slotOwner.indices) pending.slot else reserveSlot()
        if (index >= 0) slotReserved[index] = false
        val angle = if (index >= 0) slotAngleAt(index) else 0f
        val spot = if (index >= 0) {
            stage.ringPoint(angle, 0.2f + rnd.nextFloat() * 0.6f, halfSize + 2f, headRoom)
        } else {
            stage.pickPoint(rnd, halfSize + 2f, headRoom)
        }
        val runner = Runner.spawn(
            species = pending.species,
            stage = stage,
            halfSize = halfSize,
            rnd = rnd,
            entering = true,
            at = spot,
            spriteUnit = spriteUnit,
        )
        if (index >= 0) {
            runner.assignSlot(angle, slotSpan)
            slotOwner[index] = runner
            ensureFits(index, runner)
        } else {
            runner.assignSlot(atan2(spot.second - stage.cy, spot.first - stage.cx), slotSpan)
        }
        runners += runner
        rosterVersion++
    }

    /** 일부만 먼저 점프해 나가고, 새 세대가 0.3~0.5초 간격으로 하나씩 들어온다. */
    fun startTransition() {
        val alive = runners.filter { it.state == RunnerState.RUNNING || it.state == RunnerState.SPAWNING }
        val leaveCount = (alive.size / 2).coerceAtLeast(2).coerceAtMost(5)
        val leavers = alive.shuffled(rnd).take(leaveCount)
        leavers.forEach {
            it.state = RunnerState.LEAVING
            it.stateTime = 0f
            val idx = slotOwner.indexOfFirst { owner -> owner === it }
            if (idx >= 0) slotOwner[idx] = null
        }

        var delay = 0.35f + rnd.nextFloat() * 0.3f
        repeat(leaveCount) {
            joinQueue.addLast(Pending(nextSpeciesForBalance(), reserveSlot()).apply { this.delay = delay })
            delay += 0.28f + rnd.nextFloat() * 0.3f
        }
        rosterVersion++
        transitions++
        cyclePeriod = 18f + rnd.nextFloat() * 7f
        cycleTimer = cyclePeriod
    }

    /** 화면 그리기 순서: 뒤(위)에 있는 것부터. 프레임마다 새 리스트·비교기를 만들지 않는다. */
    fun sortedInto(out: MutableList<Runner>): MutableList<Runner> {
        out.clear()
        for (r in runners) if (r.isVisible()) out += r
        out.sortWith(BY_Y)
        return out
    }

    /** 화면 그리기 순서: 뒤(위)에 있는 것부터. */
    fun sortedForDrawing(): List<Runner> = runners.filter { it.isVisible() }.sortedBy { it.y }

    /** 테스트/검증용 요약. */
    fun summary(): String = runners.joinToString(", ") { "${it.species.id}(${it.species.gen})" } +
        if (joinQueue.isEmpty()) "" else " +대기${joinQueue.size}"

    /** 테스트/검증용: 살아 있는 개체 사이의 가장 가까운 거리. */
    fun closestPairDistance(): Float {
        val list = runners.filter { it.isVisible() }
        var minD = Float.MAX_VALUE
        for (i in list.indices) {
            for (j in i + 1 until list.size) {
                val d = hypot(list[i].x - list[j].x, list[i].y - list[j].y)
                if (d < minD) minD = d
            }
        }
        return if (minD == Float.MAX_VALUE) 0f else minD
    }

    /** 테스트/검증용: 무대를 8칸으로 나눴을 때 개체가 있는 칸 수. */
    fun occupiedSectors(): Int {
        val hit = BooleanArray(8)
        runners.filter { it.isVisible() }.forEach { r ->
            var deg = Math.toDegrees(
                atan2((r.y - stage.cy).toDouble(), (r.x - stage.cx).toDouble()),
            )
            if (deg < 0) deg += 360.0
            hit[((deg / 45.0).toInt()).coerceIn(0, 7)] = true
        }
        return hit.count { it }
    }

    companion object {
        /** 머리가 유난히 큰 포켓몬은 무대 위아래 좁은 구역에 설 자리가 없어 한 번에 몇 마리까지만 쓴다. */
        const val MAX_TALL = 3

        /** y 값이 작은(뒤쪽) 포켓몬부터 그린다 — 정렬할 때마다 비교기를 새로 만들지 않는다. */
        private val BY_Y = Comparator<Runner> { a, b -> a.y.compareTo(b.y) }

        private val Species.isTall: Boolean get() = headDots >= 30
    }
}
