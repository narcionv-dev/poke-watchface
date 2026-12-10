package com.kkabi.pokewatchface.core

/**
 * 글자 줄 배치 계산 — 글리프 원본 폭/베이스라인/em만 알면 화면 없이도 위치를 구할 수 있다.
 * (앱 렌더러와 미리보기 렌더러가 같은 결과를 쓰도록 여기에 모아 둔다.)
 */
data class GlyphMetrics(val width: Float, val baseline: Float, val em: Float)

object LineLayout {
    /** 배치된 글자 하나. 렌더 루프에서 매 프레임 새로 만들지 않고 값만 바꿔 쓴다. */
    data class Placed(var glyph: String, var left: Float, var top: Float, var scale: Float)

    /** 빈칸은 글자 하나 크기의 약 1/3. */
    const val SPACE_EM = 0.34f

    fun measure(ids: List<String>, metrics: Map<String, GlyphMetrics>, em: Float, tracking: Float): Float {
        var total = 0f
        ids.forEachIndexed { i, id ->
            if (id == "space") {
                total += em * SPACE_EM
            } else {
                val m = metrics[id] ?: return@forEachIndexed
                total += m.width * (em / m.em)
            }
            if (i > 0) total += tracking * em
        }
        return total
    }

    /** 가운데 정렬. baseline은 줄의 기준선 y. (테스트·미리보기용 — 새 리스트를 만든다) */
    fun place(
        ids: List<String>,
        metrics: Map<String, GlyphMetrics>,
        em: Float,
        tracking: Float,
        centerX: Float,
        baseline: Float,
        scaleAt: (Int) -> Float = { 1f },
        dyAt: (Int) -> Float = { 0f },
    ): List<Placed> {
        val out = ArrayList<Placed>(ids.size)
        placeInto(ids, metrics, em, tracking, centerX, baseline, out, scaleAt, dyAt)
        return out
    }

    /**
     * [place]와 결과는 같지만 [out]을 비우고 다시 채워 넣어 매 프레임 객체를 만들지 않는다.
     * 애니메이션은 [anim]을 직접 받아 클로저 할당도 없다.
     */
    fun placeAnimated(
        ids: List<String>,
        metrics: Map<String, GlyphMetrics>,
        em: Float,
        tracking: Float,
        centerX: Float,
        baseline: Float,
        anim: CrayonAnimator,
        now: Float,
        dyAmp: Float,
        out: MutableList<Placed>,
    ) {
        val total = measure(ids, metrics, em, tracking)
        var x = centerX - total / 2f
        var n = 0
        ids.forEachIndexed { i, id ->
            if (id == "space") {
                x += em * SPACE_EM + tracking * em
                return@forEachIndexed
            }
            val m = metrics[id] ?: return@forEachIndexed
            val s = em / m.em * anim.scale(i, now)
            val w = m.width * s
            val top = baseline - m.baseline * s + anim.dy(i, now, dyAmp)
            if (n < out.size) {
                val p = out[n]
                p.glyph = id
                p.left = x
                p.top = top
                p.scale = s
            } else {
                out += Placed(id, x, top, s)
            }
            n++
            x += w + tracking * em
        }
        while (out.size > n) out.removeAt(out.size - 1)
    }

    private fun placeInto(
        ids: List<String>,
        metrics: Map<String, GlyphMetrics>,
        em: Float,
        tracking: Float,
        centerX: Float,
        baseline: Float,
        out: MutableList<Placed>,
        scaleAt: (Int) -> Float,
        dyAt: (Int) -> Float,
    ) {
        val total = measure(ids, metrics, em, tracking)
        var x = centerX - total / 2f
        var n = 0
        ids.forEachIndexed { i, id ->
            if (id == "space") {
                x += em * SPACE_EM + tracking * em
                return@forEachIndexed
            }
            val m = metrics[id] ?: return@forEachIndexed
            val s = em / m.em * scaleAt(i)
            val w = m.width * s
            val top = baseline - m.baseline * s + dyAt(i)
            if (n < out.size) {
                val p = out[n]
                p.glyph = id
                p.left = x
                p.top = top
                p.scale = s
            } else {
                out += Placed(id, x, top, s)
            }
            n++
            x += w + tracking * em
        }
        while (out.size > n) out.removeAt(out.size - 1)
    }
}
