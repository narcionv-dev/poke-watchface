package com.kkabi.pokewatchface

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.os.BatteryManager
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
import androidx.wear.watchface.style.UserStyleSchema
import androidx.wear.watchface.style.UserStyleSetting
import androidx.wear.watchface.style.WatchFaceLayer
import com.kkabi.pokewatchface.core.Box
import com.kkabi.pokewatchface.core.SlotBands
import java.time.ZonedDateTime

/**
 * 갤럭시워치5(Wear OS 3.5~5)용 포켓몬 워치페이스 서비스.
 *
 * 걸음수와 날씨는 Wear OS 공식 컴플리케이션 슬롯(SHORT_TEXT)으로 받아
 * 크레파스 손글씨로 직접 그린다. 꾸미기(워치 화면 꾹 누르기)에서
 * 시간 숫자 색(알록달록 / 화이트)을 고르고 날씨 컴플리케이션을 연결할 수 있다.
 */
class PokeWatchFaceService : WatchFaceService() {

    override fun createUserStyleSchema(): UserStyleSchema = UserStyleSchema(
        listOf(timeColorSetting()),
    )

    /** 시간 숫자 색상 — 알록달록(크레파스) / 화이트(단색) */
    private fun timeColorSetting(): UserStyleSetting.ListUserStyleSetting {
        val options = listOf(
            UserStyleSetting.ListUserStyleSetting.ListOption(
                UserStyleSetting.Option.Id(TIME_COLOR_MULTICOLOR),
                resources,
                R.string.time_color_multicolor,
                R.string.time_color_multicolor,
                null,
            ),
            UserStyleSetting.ListUserStyleSetting.ListOption(
                UserStyleSetting.Option.Id(TIME_COLOR_WHITE),
                resources,
                R.string.time_color_white,
                R.string.time_color_white,
                null,
            ),
        )
        return UserStyleSetting.ListUserStyleSetting(
            UserStyleSetting.Id(TIME_COLOR_SETTING_ID_STR),
            resources,
            R.string.time_color_name,
            R.string.time_color_description,
            null,
            options,
            setOf(WatchFaceLayer.BASE),
            options[0],
        )
    }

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
        // 걸음수: 시스템 걸음수 데이터소스로 고정
        val stepsSlot = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            id = STEP_SLOT_ID,
            canvasComplicationFactory = CanvasComplicationFactory { _: WatchState, invalidate ->
                SilentComplication(invalidate)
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

        // 날씨: 사용자가 꾸미기에서 삼성 날씨 / Wear OS 날씨 앱을 직접 고른다.
        // (기본값을 특정 앱으로 고정하지 않아 미연동이어도 오류 없이 조용히 비어 있다)
        val weatherSlot = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            id = WEATHER_SLOT_ID,
            canvasComplicationFactory = CanvasComplicationFactory { _: WatchState, invalidate ->
                SilentComplication(invalidate)
            },
            supportedTypes = listOf(ComplicationType.SHORT_TEXT),
            defaultDataSourcePolicy = DefaultComplicationDataSourcePolicy(),
            bounds = ComplicationSlotBounds(WEATHER_BOUNDS),
        )
            .setDefaultDataSourceType(ComplicationType.SHORT_TEXT)
            .setFixedComplicationDataSource(false)
            .setScreenReaderNameResourceId(R.string.weather_slot_name)
            .build()

        return ComplicationSlotsManager(listOf(stepsSlot, weatherSlot), currentUserStyleRepository)
    }

    /**
     * 화면에 직접 그리지는 않고, 데이터(걸음수·날씨)만 받아 두는 컴플리케이션.
     * 실제 표시는 [PokeRenderer]가 크레파스 글리프로 그린다.
     */
    private class SilentComplication(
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
        const val WEATHER_SLOT_ID = 1002

        const val TIME_COLOR_SETTING_ID_STR = "time_color"
        const val TIME_COLOR_MULTICOLOR = "multicolor"
        const val TIME_COLOR_WHITE = "white"

        // 컴플리케이션 슬롯 사각형은 픽셀이 아니라 0~1 정규화 좌표(단위 사각형)다.
        // 이 사각형은 꾸미기에서 손가락이 닿는 자리이고, 실제 그리기는 렌더러가 한다.
        private val STEPS_BOUNDS = SlotBands.steps.toRectF()
        private val WEATHER_BOUNDS = SlotBands.weather.toRectF()
    }
}

private fun Box.toRectF(): RectF = RectF(left, top, right, bottom)

/**
 * 워치 배터리 잔량(%). BroadcastReceiver를 등록하지 않고 BatteryManager 속성과
 * sticky intent만 읽으므로 해제할 리스너가 없다(누수 0).
 */
class BatteryReader(private val context: Context) {
    private val manager: BatteryManager? =
        context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private var lastReadMillis = Long.MIN_VALUE
    private var cached: Int? = null

    fun percent(nowMillis: Long = System.currentTimeMillis()): Int? {
        if (nowMillis - lastReadMillis < REFRESH_MS) return cached
        lastReadMillis = nowMillis
        cached = read()
        return cached
    }

    private fun read(): Int? {
        manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.let {
            if (it in 0..100) return it
        }
        // 속성을 지원하지 않는 기기: sticky intent를 등록 없이 한 번 읽는다
        val intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) return (level * 100 / scale).coerceIn(0, 100)
        return null
    }

    private companion object {
        const val REFRESH_MS = 30_000L
    }
}
