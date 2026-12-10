package com.kkabi.pokewatchface.core

import kotlin.math.min

/** 화면 위의 사각형 (안드로이드 RectF 대신 쓰는 순수 코틀린 값). */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * 워치페이스 화면 배치. 450x450(갤럭시워치5)을 기준으로 화면 크기에 비례해 늘어난다.
 *
 *  ┌ 원형 무대 ┐
 *      12.10 (목)      ← 날짜·요일 (크레파스)
 *        12:35         ← 큰 시간 (크레파스)
 *       ☀ 8°  85%      ← 날씨(컴플리케이션) · 배터리 (작은 크레파스)
 *       👣 4,520       ← 오늘 걸음수 (크레파스)
 *       포켓몬 12~15마리가 저마다 구역을 맡아 둘레를 달린다
 */
class Layout(val w: Float, val h: Float) {    val side = min(w, h)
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

    /** 날씨 · 배터리 한 줄 (시간과 걸음수 사이) */
    val statusEm = side * 0.050f
    val statusBaseline = cy + side * 0.148f
    val statusTracking = 0.02f

    /** 날씨와 배터리 사이 빈칸 (em 배수) */
    val statusGapEm = 0.42f

    /** 걸음수 */
    val stepsEm = side * 0.062f
    val stepsBaseline = cy + side * 0.238f
    val stepsTracking = 0.02f

    /** 스프라이트 배율 — 48도트 캔버스를 화면에서 또렷하게 (12~15마리가 둘레를 나눠 갖도록 조금 줄였다) */
    val spriteScale = side / 450f * 1.7f

    /** 스프라이트 충돌 반지름 (원본 픽셀 기준) */
    val spriteHalf = 19f * spriteScale

    /**
     * 컴플리케이션 슬롯(날씨)이 차지하는 자리 — 실제 표시는 렌더러가 그린다.
     * 꾸미기 화면에서 슬롯을 눌렀을 때 손가락이 닿는 위치이기도 하다.
     */
    val weatherBox = Box(
        cx - side * 0.16f, statusBaseline - statusEm * 1.35f,
        cx + side * 0.16f, statusBaseline + statusEm * 0.30f,
    )

    companion object {
        /** 스프라이트 PNG 한 변(도트) */
        const val SPRITE_SIZE = 48f

        /** 발바닥이 놓이는 지면 줄 — 이 줄의 아래쪽 끝이 땅 */
        const val SPRITE_GROUND = 46f
    }

    /**
     * 한 번에 뛰어다니는 마릿수.
     * 40mm(396) 12마리 · 44mm(450) 14마리 · 47mm 이상(466~) 15마리.
     * 구역을 똑같이 나눠 맡으므로 마릿수가 늘어도 한쪽에 몰리지 않는다.
     */
    fun herdCount(): Int = when {
        side <= 384f -> 12
        side <= 424f -> 12
        side <= 456f -> 14
        else -> 15
    }
}
