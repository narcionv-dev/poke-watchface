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
    val dateEm = side * 0.078f
    val dateBaseline = cy - side * 0.170f
    val dateTracking = 0.01f

    /** 걸음수 */
    val stepsEm = side * 0.062f
    val stepsBaseline = cy + side * 0.234f
    val stepsTracking = 0.02f

    /** 스프라이트(64px 원본) 배율 — 화면의 14% 정도로 또렷하게 */
    val spriteScale = side / 450f * 1.12f

    /** 스프라이트 충돌 반지름 (원본 픽셀 기준) */
    val spriteHalf = 27f * spriteScale

    fun herdCount(): Int = when {
        side <= 400f -> 6
        side <= 460f -> 7
        else -> 8
    }
}
