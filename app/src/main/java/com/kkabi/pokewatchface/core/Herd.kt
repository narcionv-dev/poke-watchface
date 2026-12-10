package com.kkabi.pokewatchface.core

import kotlin.math.abs
import kotlin.random.Random

/**
 * 무리 관리: 6~8마리를 1·2세대가 고르게 섞어 유지하고,
 * 18~25초마다 일부만 점프해 나가고 새 포켓몬이 하나씩 들어와 자연스럽게 세대를 바꾼다.
 */
class Herd(
    private val stage: Stage,
    val targetCount: Int,
    seed: Long,
    private val halfSize: Float,
) {
    val runners = mutableListOf<Runner>()
    private val rnd = Random(seed)
    private val joinQueue = ArrayDeque<Pair<Float, Species>>()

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
        chosen.forEach { runners += Runner.spawn(it, stage, halfSize, rnd, entering = false) }
    }

    /** (1세대 수, 2세대 수) — 한 번에 6~8마리, 양쪽 모두 최소 2마리. 3+4 / 4+3 으로 섞는다. */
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
        joinQueue.forEach { set += it.second.id }
        return set
    }

    private fun pickSpecies(n1: Int, n2: Int): List<Species> {
        val used = presentSpecies()
        val picked = mutableListOf<Species>()
        fun takePool(gen: Int, n: Int) {
            val pool = SpeciesCatalog.of(gen).filter { it.id !in used }.shuffled(rnd)
            pool.take(n).forEach {
                picked += it
                used += it.id
            }
        }
        takePool(1, n1)
        takePool(2, n2)
        // 풀이 모자라면(오래 켜 둔 경우) 전체에서 채운다
        if (picked.size < n1 + n2) {
            SpeciesCatalog.all.filter { it.id !in used }.shuffled(rnd)
                .take(n1 + n2 - picked.size)
                .forEach { picked += it; used += it.id }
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
        val pool = SpeciesCatalog.of(wantGen).filter { it.id !in used }
        if (pool.isNotEmpty()) return pool.random(rnd)
        val anyPool = SpeciesCatalog.of(wantGen)
        val otherGen = SpeciesCatalog.of(if (wantGen == 1) 2 else 1).filter { it.id !in used }
        return (if (otherGen.isNotEmpty()) otherGen else anyPool).random(rnd)
    }

    fun update(dt: Float) {
        cycleTimer -= dt
        if (cycleTimer <= 0f) startTransition()

        // 대기 중인 새 포켓몬을 하나씩 들여보낸다
        val head = joinQueue.firstOrNull()
        if (head != null) {
            val (delay, species) = head
            val next = delay - dt
            if (next <= 0f) {
                joinQueue.removeFirst()
                runners += Runner.spawn(species, stage, halfSize, rnd, entering = true)
            } else {
                joinQueue.removeFirst()
                joinQueue.addFirst(next to species)
            }
        }

        for (r in runners) r.update(dt, stage, runners)
        runners.removeAll { it.state == RunnerState.DEAD }

        // 혹시 무리가 비면 즉시 채운다 (전환 중 오류 대비)
        while (runners.size + joinQueue.size < targetCount - 1) {
            joinQueue.addLast(0.3f to nextSpeciesForBalance())
        }
    }

    /** 일부만 먼저 점프해 나가고, 새 세대가 0.3~0.5초 간격으로 하나씩 들어온다. */
    fun startTransition() {
        val alive = runners.filter { it.state == RunnerState.RUNNING || it.state == RunnerState.SPAWNING }
        val leaveCount = (alive.size / 2).coerceAtLeast(2).coerceAtMost(4)
        val leavers = alive.shuffled(rnd).take(leaveCount)
        leavers.forEach {
            it.state = RunnerState.LEAVING
            it.stateTime = 0f
        }

        var delay = 0.35f + rnd.nextFloat() * 0.3f
        repeat(leaveCount) {
            joinQueue.addLast(delay to nextSpeciesForBalance())
            delay += 0.28f + rnd.nextFloat() * 0.3f
        }
        transitions++
        cyclePeriod = 18f + rnd.nextFloat() * 7f
        cycleTimer = cyclePeriod
    }

    /** 화면 그리기 순서: 뒤(위)에 있는 것부터. */
    fun sortedForDrawing(): List<Runner> = runners.filter { it.isVisible() }.sortedBy { it.y }

    /** 테스트/검증용 요약. */
    fun summary(): String = runners.joinToString(", ") { "${it.species.id}(${it.species.gen})" } +
        if (joinQueue.isEmpty()) "" else " +대기${joinQueue.size}"
}
