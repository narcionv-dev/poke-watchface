package com.kkabi.pokewatchface.core

/**
 * 글자 줄 배치 계산 — 글리프 원본 폭/베이스라인/em만 알면 화면 없이도 위치를 구할 수 있다.
 * (앱 렌더러와 미리보기 렌더러가 같은 결과를 쓰도록 여기에 모아 둔다.)
 */
data class GlyphMetrics(val width: Float, val baseline: Float, val em: Float)

object LineLayout {
    data class Placed(val glyph: String, val left: Float, val top: Float, val scale: Float)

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

    /** 가운데 정렬. baseline은 줄의 기준선 y. */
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
        val total = measure(ids, metrics, em, tracking)
        var x = centerX - total / 2f
        val out = ArrayList<Placed>(ids.size)
        ids.forEachIndexed { i, id ->
            if (id == "space") {
                x += em * SPACE_EM + tracking * em
                return@forEachIndexed
            }
            val m = metrics[id] ?: return@forEachIndexed
            val s = em / m.em * scaleAt(i)
            val w = m.width * s
            val top = baseline - m.baseline * s + dyAt(i)
            out += Placed(id, x, top, s)
            x += w + tracking * em
        }
        return out
    }
}
