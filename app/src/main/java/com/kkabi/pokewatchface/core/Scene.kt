package com.kkabi.pokewatchface.core

import kotlin.math.PI
import kotlin.math.sin

/** 화면 전체 상태: 무대 위 포켓몬 무리 + 크레파스 글자 애니메이션. */
class Scene(
    val layout: Layout,
    seed: Long = 20261210L,
) {
    val herd = Herd(layout.stage, layout.herdCount(), seed, layout.spriteHalf, layout.spriteScale)
    val timeAnim = CrayonAnimator(seed.toInt())
    val dateAnim = CrayonAnimator(seed.toInt() + 31)
    val statusAnim = CrayonAnimator(seed.toInt() + 53)
    val stepsAnim = CrayonAnimator(seed.toInt() + 71)

    var time = 0f
        private set

    /** AOD에서는 포켓몬을 완전히 멈춘다 (프레임당 할당/연산 0). */
    var ambient = false
        private set

    fun setAmbient(value: Boolean) {
        ambient = value
    }

    fun update(dt: Float) {
        val d = dt.coerceIn(0f, 0.12f)
        time += d
        if (!ambient) herd.update(d)
    }

    /** 미리보기용: 지정한 시간만큼 미리 돌려 자연스러운 배치를 만든다. */
    fun warmUp(seconds: Float, step: Float = 1f / 30f) {
        var t = 0f
        while (t < seconds) {
            update(step)
            t += step
        }
    }
}

/**
 * 크레파스 글자 하나하나가 숨쉬듯 아주 미세하게 흔들리고,
 * 글자가 바뀔 때 살짝 통통 튀는 효과를 계산한다.
 */
class CrayonAnimator(private val seed: Int) {
    private var ids: List<String> = emptyList()
    private val born = HashMap<Int, Float>()

    val current: List<String> get() = ids

    fun update(newIds: List<String>, now: Float) {
        if (newIds != ids) {
            newIds.indices.forEach { i ->
                if (i >= ids.size || ids[i] != newIds[i]) born[i] = now
            }
            ids = newIds
        }
    }

    /** 1.0 기준 배율. 바뀐 직후엔 살짝 커졌다가 돌아온다. */
    fun scale(index: Int, now: Float): Float {
        var s = 1f + 0.014f * sin(now * 1.55f + index * 1.7f + seed * 0.13f)
        val b = born[index]
        if (b != null) {
            val age = now - b
            if (age in 0f..POP_TIME) {
                val t = age / POP_TIME
                s *= 1f + 0.22f * sin(t * PI.toFloat())
            }
        }
        return s
    }

    /** 위아래로 아주 살짝 떠다니는 느낌(px). */
    fun dy(index: Int, now: Float, amplitude: Float): Float =
        sin(now * 1.2f + index * 2.1f + seed * 0.07f) * amplitude +
            if ((born[index] ?: -99f).let { now - it in 0f..POP_TIME }) {
                -3f * sin(((now - born[index]!!) / POP_TIME) * PI.toFloat())
            } else 0f

    companion object {
        const val POP_TIME = 0.42f
    }
}
