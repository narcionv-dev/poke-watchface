package com.kkabi.pokewatchface.core

import kotlin.math.min

/**
 * 워치페이스 화면 배치. 450x450(갤럭시워치5)을 기준으로 화면 크기에 비례해 늘어난다.
 *
 *  ┌ 원형 무대 ┐
 *      12.10 (목)      ← 날짜·요일 (크레파스)
 *        12:35         ← 큰 시간 (크레파스)
 *       👣 4,520       ← 오늘 걸음수 (크레파스)
 */
class Layout(val w: Float, val h: Float) {
    val side = min(w, h)
    val cx = w / 2f
    val cy = h / 2f

    /** 포켓몬이 뛰는 원형 무대 */
    val stageRadius = side * 0.474f

    /** 중앙 안전 영역(시간·날짜·걸음수) 절반 크기 */
    val safeA = side * 0.280f
    val safeB = side * 0.258f

    val stage = Stage(cx, cy, stageRadius, safeA, safeB)

    /** 시간(큰 숫자) */
    val timeEm = side * 0.182f
    val timeBaseline = cy + side * 0.054f
    val timeTracking = -0.035f

    /** 날짜·요일 */
    val dateEm = side * 0.083f
    val dateBaseline = cy - side * 0.170f
    val dateTracking = 0.02f

    /** 걸음수 */
    val stepsEm = side * 0.062f
    val stepsBaseline = cy + side * 0.234f
    val stepsTracking = 0.02f

    /** 스프라이트 배율 — 48도트 캔버스를 화면에서 또렷하게 */
    val spriteScale = side / 450f * 2.0f

    /** 스프라이트 충돌 반지름 (원본 픽셀 기준) */
    val spriteHalf = 19f * spriteScale

    companion object {
        /** 스프라이트 PNG 한 변(도트) */
        const val SPRITE_SIZE = 48f

        /** 발바닥이 놓이는 지면 줄 — 이 줄의 아래쪽 끝이 땅 */
        const val SPRITE_GROUND = 46f
    }

    fun herdCount(): Int = when {
        side <= 384f -> 9
        side <= 424f -> 10
        side <= 456f -> 11
        else -> 12
    }
}
