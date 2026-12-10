package com.kkabi.pokewatchface.core

/**
 * 컴플리케이션 슬롯 사각형.
 *
 * Wear OS의 `ComplicationSlotBounds`는 **0~1 정규화 좌표(단위 사각형)**를 요구하고,
 * 범위를 벗어난 값은 단위 사각형으로 잘라 버린다. 픽셀 좌표(예: 153~297)를 넣으면
 * (1,1,1,1)로 잘려 화면 구석의 점이 되고, 꾸미기에서 슬롯을 눌러도 아무 일도 일어나지 않는다
 * (날씨 데이터소스를 고를 수 없게 된다).
 */
object SlotBands {

    /** 450x450(갤럭시워치5) 기준 배치 */
    private val ref = Layout(450f, 450f)

    /** 글자 줄(baseline·em)이 차지하는 가로 띠를 단위 사각형으로 바꾼다. */
    fun band(
        baseline: Float,
        em: Float,
        halfWidth: Float,
        topPad: Float = 1.15f,
        bottomPad: Float = 0.45f,
    ): Box {
        val side = ref.side
        val half = side * halfWidth
        return Box(
            (ref.cx - half) / side,
            (baseline - em * topPad) / side,
            (ref.cx + half) / side,
            (baseline + em * bottomPad) / side,
        )
    }

    /** 걸음수 줄 — 꾸미기에서 걸음수 컴플리케이션을 누르는 자리 */
    val steps: Box = band(ref.stepsBaseline, ref.stepsEm, 0.28f)

    /** 날씨·배터리 줄 — 꾸미기에서 날씨 앱을 고르는 자리 (바로 아래 걸음수 줄과 겹치지 않게 낮게) */
    val weather: Box = band(ref.statusBaseline, ref.statusEm, 0.26f, bottomPad = 0.25f)
}
