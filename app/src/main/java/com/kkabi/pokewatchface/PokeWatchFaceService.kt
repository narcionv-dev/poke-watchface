package com.kkabi.pokewatchface

import android.graphics.Canvas
import android.graphics.Rect
import android.view.SurfaceHolder
import androidx.wear.watchface.CanvasComplication
import androidx.wear.watchface.CanvasComplicationFactory
import androidx.wear.watchface.ComplicationSlot
import androidx.wear.watchface.ComplicationSlotsManager
import androidx.wear.watchface.RenderParameters
import androidx.wear.watchface.WatchFace
import androidx.wear.watchface.WatchFaceService
import androidx.wear.watchface.WatchFaceType
import androidx.wear.watchface.WatchState
import androidx.wear.watchface.complications.ComplicationSlotBounds
import androidx.wear.watchface.complications.DefaultComplicationDataSourcePolicy
import androidx.wear.watchface.complications.SystemDataSources
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.style.CurrentUserStyleRepository
import java.time.ZonedDateTime

/**
 * 갤럭시워치5(Wear OS 3.5~5)용 포켓몬 워치페이스 서비스.
 *
 * 걸음수는 Wear OS 공식 컴플리케이션 슬롯(SHORT_TEXT · 시스템 걸음수 데이터소스)으로 받아
 * 크레파스 손글씨 숫자로 직접 그린다.
 */
class PokeWatchFaceService : WatchFaceService() {

    override suspend fun createWatchFace(
        surfaceHolder: SurfaceHolder,
        watchState: WatchState,
        complicationSlotsManager: ComplicationSlotsManager,
        currentUserStyleRepository: CurrentUserStyleRepository,
    ): WatchFace {
        val renderer = PokeRenderer(
            context = this,
            surfaceHolder = surfaceHolder,
            currentUserStyleRepository = currentUserStyleRepository,
            watchState = watchState,
            complicationSlotsManager = complicationSlotsManager,
        )
        return WatchFace(WatchFaceType.DIGITAL, renderer)
    }

    override fun createComplicationSlotsManager(
        currentUserStyleRepository: CurrentUserStyleRepository,
    ): ComplicationSlotsManager {
        val stepsSlot = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            id = STEP_SLOT_ID,
            canvasComplicationFactory = CanvasComplicationFactory { _: WatchState, invalidate ->
                StepsComplication(invalidate)
            },
            supportedTypes = listOf(ComplicationType.SHORT_TEXT),
            defaultDataSourcePolicy = DefaultComplicationDataSourcePolicy(
                SystemDataSources.DATA_SOURCE_STEP_COUNT,
            ),
            bounds = ComplicationSlotBounds(STEPS_BOUNDS),
        )
            .setDefaultDataSourceType(ComplicationType.SHORT_TEXT)
            .setFixedComplicationDataSource(true)
            .setScreenReaderNameResourceId(R.string.steps_slot_name)
            .build()

        return ComplicationSlotsManager(listOf(stepsSlot), currentUserStyleRepository)
    }

    /**
     * 화면에 직접 그리지는 않고, 데이터(오늘 걸음수)만 받아 두는 컴플리케이션.
     * 실제 표시는 [PokeRenderer]가 크레파스 글리프로 그린다.
     */
    private class StepsComplication(
        private val invalidate: CanvasComplication.InvalidateCallback,
    ) : CanvasComplication {
        private var current: ComplicationData = NoDataComplicationData()

        override fun getData(): ComplicationData = current

        override fun loadData(data: ComplicationData, loadDrawableAsynchronously: Boolean) {
            current = data
            invalidate.onInvalidate()
        }

        override fun render(
            canvas: Canvas,
            bounds: Rect,
            zonedDateTime: ZonedDateTime,
            renderParameters: RenderParameters,
            calendarInstanceId: Int,
        ) = Unit

        override fun drawHighlight(
            canvas: Canvas,
            bounds: Rect,
            boundsType: Int,
            zonedDateTime: ZonedDateTime,
            calendarInstanceId: Int,
        ) = Unit
    }

    companion object {
        const val STEP_SLOT_ID = 1001

        // 슬롯 영역은 걸음수 글자가 놓이는 자리 (450 기준). 실제 그리기는 렌더러가 한다.
        private val STEPS_BOUNDS = android.graphics.RectF(150f, 316f, 300f, 356f)
    }
}
