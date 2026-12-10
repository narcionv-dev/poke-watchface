package com.kkabi.pokewatchface

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.text.format.DateFormat
import android.view.SurfaceHolder
import androidx.wear.watchface.ComplicationSlotsManager
import androidx.wear.watchface.DrawMode
import androidx.wear.watchface.Renderer
import androidx.wear.watchface.WatchState
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.style.CurrentUserStyleRepository
import androidx.wear.watchface.style.UserStyleSetting
import com.kkabi.pokewatchface.core.GlyphMetrics
import com.kkabi.pokewatchface.core.Layout
import com.kkabi.pokewatchface.core.LineLayout
import com.kkabi.pokewatchface.core.Runner
import com.kkabi.pokewatchface.core.Scene
import com.kkabi.pokewatchface.core.SpriteCache
import com.kkabi.pokewatchface.core.TextComposer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZonedDateTime
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 갤럭시워치5용 캔버스 렌더러.
 *
 * - 인터랙티브: 금속 베젤을 두른 검은 다이얼 위에서 1·2세대 포켓몬 12~15마리가
 *   제 구역을 맡아 뛰어다니고, 중앙에 크레파스 손글씨 시간·날짜·날씨·배터리·걸음수가 표시된다.
 * - AOD: 배경/포켓몬을 모두 숨기고, 가는 베젤 링과 12시 눈금, 시간만 낮은 휘도로 그린다.
 *
 * 메모리: 스프라이트는 [SpriteCache]로 무대에 필요한 종만 온디맨드로 읽고,
 * 무대에서 빠진 종은 즉시 해제한다. 그리기 루프에서는 Paint·Rect·리스트를 새로 만들지 않는다.
 */
class PokeRenderer(
    context: Context,
    surfaceHolder: SurfaceHolder,
    private val currentUserStyleRepository: CurrentUserStyleRepository,
    watchState: WatchState,
    private val complicationSlotsManager: ComplicationSlotsManager,
) : Renderer.CanvasRenderer2<PokeRenderer.SharedAssets>(
    surfaceHolder,
    currentUserStyleRepository,
    watchState,
    0,
    33L, // ~30fps
    true,
) {
    private val appContext = context.applicationContext
    private val is24Hour = DateFormat.is24HourFormat(appContext)
    private val battery = BatteryReader(appContext)

    private var scene: Scene? = null
    private var drawnScene: Scene? = null
    private var sceneSize = 0
    private var layout: Layout? = null
    private var background: Bitmap? = null
    private var lastNanos = 0L

    private val glyphPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    /** 알록달록 모드에서 글자 알파 모양만 남기고 색을 입히는 페인트 */
    private val tintPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    // 포켓몬 몸 위로 글자가 지나갈 때도 읽히도록, 글자 뒤에 아주 얇은 어두운 테를 깐다
    private val glyphShadowPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.rgb(3, 5, 10), PorterDuff.Mode.SRC_IN)
    }
    private val glyphDst = RectF()
    private val glyphShadowDst = RectF()
    private val shadowRect = RectF()
    // 도트 스프라이트는 보간하지 않는다 — 픽셀을 섞으면 뭉개진다.
    private val spritePaint = Paint()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    /** AOD 다이얼용 페인트 — 매번 새로 만들지 않는다. */
    private val ambientPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // 프레임마다 새로 만들지 않고 값만 갈아끼우는 배치 버퍼
    private val timePlaced = ArrayList<LineLayout.Placed>(8)
    private val datePlaced = ArrayList<LineLayout.Placed>(14)
    private val statusPlaced = ArrayList<LineLayout.Placed>(12)
    private val stepsPlaced = ArrayList<LineLayout.Placed>(14)
    private val drawOrder = ArrayList<Runner>(24)

    // 줄 구성은 바뀔 때만 새로 만든다 (매 프레임 문자열/리스트 생성 없음)
    private var timeIds: List<String> = emptyList()
    private var timeKey = Int.MIN_VALUE
    private var dateIds: List<String> = emptyList()
    private var dateKey = Int.MIN_VALUE
    private var stepsIds: List<String> = emptyList()
    private var stepsKey = Int.MIN_VALUE
    private var statusIds: List<String> = emptyList()
    private var statusKey = Int.MIN_VALUE
    private var statusWeatherSplit = 0

    // 컴플리케이션·배터리 값은 1초에 한 번만 읽는다
    private var sampledSecond = Long.MIN_VALUE
    private var stepsValue = DEFAULT_STEPS
    private var weatherTemp: Int? = null
    private var batteryPercent: Int? = null

    class SharedAssets(
        val glyphs: Map<String, Bitmap>,
        val metrics: Map<String, GlyphMetrics>,
        /** 무대에 필요한 스프라이트만 들고 있는 LRU 캐시 */
        val sprites: SpriteCache<Bitmap>,
    ) : Renderer.SharedAssets {
        override fun onDestroy() {
            glyphs.values.forEach { it.recycle() }
            sprites.releaseAll()
        }
    }

    override suspend fun createSharedAssets(): SharedAssets = withContext(Dispatchers.IO) {
        val glyphs = mutableMapOf<String, Bitmap>()
        val metrics = mutableMapOf<String, GlyphMetrics>()
        appContext.assets.list("glyphs")?.forEach { file ->
            val name = file.removeSuffix(".png")
            appContext.assets.open("glyphs/$file").use {
                glyphs[name] = BitmapFactory.decodeStream(it)
            }
        }
        appContext.assets.open("glyphs.json").bufferedReader().use { reader ->
            val root = JSONObject(reader.readText()).getJSONObject("glyphs")
            root.keys().forEach { key ->
                val o = root.getJSONObject(key)
                metrics[key] = GlyphMetrics(
                    width = o.getDouble("w").toFloat(),
                    baseline = o.getDouble("baseline").toFloat(),
                    em = o.getDouble("em").toFloat(),
                )
            }
        }
        // 스프라이트는 여기서 전부 읽지 않는다 — 무대에 오를 때 하나씩 읽는다.
        val sprites = SpriteCache<Bitmap>(
            maxEntries = SPRITE_CACHE_ENTRIES,
            loader = { key -> loadSprite(key) },
            releaser = { it.recycle() },
        )
        SharedAssets(glyphs, metrics, sprites)
    }

    /** "pikachu_0" → assets/sprites/pikachu_0.png (없으면 null) */
    private fun loadSprite(key: String): Bitmap? = try {
        appContext.assets.open("sprites/$key.png").use { BitmapFactory.decodeStream(it) }
    } catch (t: Throwable) {
        null
    }

    override fun render(
        canvas: Canvas,
        bounds: Rect,
        zonedDateTime: ZonedDateTime,
        sharedAssets: SharedAssets,
    ) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return

        val layout = layoutFor(w, h)
        val scene = sceneFor(layout, w)
        val ambient = renderParameters.drawMode == DrawMode.AMBIENT

        val nowNanos = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else ((nowNanos - lastNanos) / 1_000_000_000.0).toFloat()
        lastNanos = nowNanos

        sampleOncePerSecond(zonedDateTime)
        if (scene !== drawnScene) {
            // 무대를 새로 만들었으면(화면 크기 변경·서비스 재시작) 캐시를 한 번 더 훑는다
            drawnScene = scene
            sharedAssets.sprites.forgetRetain()
        }
        // 무리 구성이 바뀐 프레임에만 스프라이트 캐시를 정리한다
        sharedAssets.sprites.retainIfChanged(scene.herd.rosterVersion, scene.herd.liveSpeciesIds)
        // 지난 프레임에 상한을 넘겨 밀려난 비트맵은 그리기 전에 해제한다 (렌더 중 recycle 금지)
        sharedAssets.sprites.releaseEvicted()

        canvas.save()
        canvas.translate(-bounds.left.toFloat(), -bounds.top.toFloat())

        if (ambient) {
            scene.setAmbient(true)
            canvas.drawColor(Color.BLACK)
            drawAmbientDial(canvas, layout)
            drawTime(canvas, layout, sharedAssets, zonedDateTime, scene, ambient = true)
        } else {
            scene.setAmbient(false)
            scene.update(dt)
            val bg = backgroundFor(w, h, layout)
            canvas.drawBitmap(bg, 0f, 0f, null)
            drawPokemon(canvas, layout, sharedAssets, scene)
            drawDate(canvas, layout, sharedAssets, zonedDateTime, scene)
            drawStatus(canvas, layout, sharedAssets, scene)
            drawSteps(canvas, layout, sharedAssets, zonedDateTime, scene)
            drawTime(canvas, layout, sharedAssets, zonedDateTime, scene, ambient = false)
        }
        canvas.restore()
    }

    override fun renderHighlightLayer(
        canvas: Canvas,
        bounds: Rect,
        zonedDateTime: ZonedDateTime,
        sharedAssets: SharedAssets,
    ) = Unit

    override fun onDestroy() {
        scene = null
        background?.recycle()
        background = null
    }

    private fun layoutFor(w: Float, h: Float): Layout {
        val cached = layout
        if (cached != null && cached.w == w && cached.h == h) return cached
        val fresh = Layout(w, h)
        layout = fresh
        scene = null
        background?.recycle()
        background = null
        return fresh
    }

    private fun sceneFor(layout: Layout, size: Float): Scene {
        val key = (size * 10).toInt()
        val current = scene
        if (current == null || sceneSize != key) {
            val s = Scene(layout)
            // 앱을 켤 때 이미 무리가 뛰고 있는 것처럼 보이게 미리 돌린다
            if (current == null) s.warmUp(4.5f)
            scene = s
            sceneSize = key
            lastNanos = 0L
            return s
        }
        return current
    }

    /** 걸음수·날씨·배터리 값을 1초에 한 번만 읽어 둔다. */
    private fun sampleOncePerSecond(zdt: ZonedDateTime) {
        val second = zdt.toEpochSecond()
        if (second == sampledSecond) return
        sampledSecond = second
        stepsValue = stepsFromComplication(zdt)
        weatherTemp = weatherFromComplication(zdt)
        batteryPercent = battery.percent()
    }

    // ------------------------------------------------------------ 배경 (OLED 다이얼)
    private fun backgroundFor(w: Float, h: Float, layout: Layout): Bitmap {
        val cached = background
        if (cached != null && cached.width == w.toInt() && cached.height == h.toInt()) return cached

        val bmp = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(4, 6, 11))

        // 1) 중심에서 은은하게 번지는 딥 네이비 — OLED에서 검정에 가깝게, 그래도 깊이가 있게
        p.shader = RadialGradient(
            layout.cx, layout.cy, layout.stageRadius * 1.10f,
            intArrayOf(0xFF121C31.toInt(), 0xFF0A0F1B.toInt(), 0xFF05080F.toInt(), 0xFF03050A.toInt()),
            floatArrayOf(0f, 0.52f, 0.86f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(layout.cx, layout.cy, layout.side * 0.5f, p)
        p.shader = null

        // 2) 아주 옅은 별가루 — 크레파스 그림의 종이 느낌만 남기고 줄인다
        val rnd = Random(20261210)
        repeat(24) {
            val ang = rnd.nextFloat() * 6.2831855f
            val rad = layout.stageRadius * (0.34f + 0.62f * kotlin.math.sqrt(rnd.nextFloat()))
            val x = layout.cx + cos(ang) * rad
            val y = layout.cy + sin(ang) * rad
            p.color = Color.argb(7 + rnd.nextInt(14), 255, 246, 214)
            canvas.drawCircle(x, y, layout.side * (0.0032f + rnd.nextFloat() * 0.0038f), p)
        }

        // 3) 금속 베젤 링 + 인덱스 눈금
        drawDialRings(canvas, layout, p, ambient = false)
        drawIndexTicks(canvas, layout, p, ambient = false)

        background = bmp
        return bmp
    }

    /** AOD: 배경 없이 가는 베젤 링과 12시 눈금만 아주 낮은 휘도로 (번인 방지). */
    private fun drawAmbientDial(canvas: Canvas, layout: Layout) {
        drawDialRings(canvas, layout, ambientPaint, ambient = true)
        drawIndexTicks(canvas, layout, ambientPaint, ambient = true)
    }

    /** 금·은이 번갈아 도는 가는 베젤 링. 휘도를 낮춰 과하지 않게. */
    private fun drawDialRings(canvas: Canvas, layout: Layout, p: Paint, ambient: Boolean) {
        val r = layout.stageRadius + layout.side * 0.006f

        // 바깥 테 — 가장 밝은 선
        p.style = Paint.Style.STROKE
        p.shader = SweepGradient(
            layout.cx, layout.cy, if (ambient) METAL_AMBIENT else METAL_FULL, METAL_POSITIONS,
        )
        p.strokeWidth = layout.side * (if (ambient) 0.0022f else 0.0042f)
        p.strokeCap = Paint.Cap.BUTT
        canvas.drawCircle(layout.cx, layout.cy, r, p)

        // 안쪽 헤어라인 — 조금 어둡게, 링이 두 겹으로 보이게
        p.shader = SweepGradient(
            layout.cx, layout.cy, if (ambient) METAL_AMBIENT_DIM else METAL_INNER, METAL_POSITIONS,
        )
        p.strokeWidth = layout.side * 0.0014f
        canvas.drawCircle(layout.cx, layout.cy, r - layout.side * 0.013f, p)
        p.shader = null
    }

    /** 60칸 인덱스 눈금 — 12·3·6·9시만 조금 길고 밝다. */
    private fun drawIndexTicks(canvas: Canvas, layout: Layout, p: Paint, ambient: Boolean) {
        p.style = Paint.Style.STROKE
        p.shader = null
        p.strokeCap = Paint.Cap.ROUND
        val rOuter = layout.stageRadius + layout.side * 0.0015f
        val minorLen = layout.side * 0.0085f
        val majorLen = layout.side * 0.019f
        for (i in 0 until 60) {
            val major = i % 5 == 0
            if (ambient && !major) continue
            val a = Math.toRadians(i * 6.0 - 90.0).toFloat()
            val len = if (major) majorLen else minorLen
            val x0 = layout.cx + cos(a) * rOuter
            val y0 = layout.cy + sin(a) * rOuter
            val x1 = layout.cx + cos(a) * (rOuter - len)
            val y1 = layout.cy + sin(a) * (rOuter - len)
            p.color = when {
                ambient -> Color.argb(46, 226, 203, 152)
                major -> Color.argb(168, 232, 210, 160)
                else -> Color.argb(66, 198, 178, 132)
            }
            p.strokeWidth = if (major) layout.side * 0.0030f else layout.side * 0.0017f
            canvas.drawLine(x0, y0, x1, y1, p)
        }
    }

    // ------------------------------------------------------------ 포켓몬
    private fun drawPokemon(canvas: Canvas, layout: Layout, assets: SharedAssets, scene: Scene) {
        for (r in scene.herd.sortedInto(drawOrder)) {
            // 무대에 오른 종만 캐시에서 읽어 온다 (처음 한 번만 파일 I/O)
            val bmp = assets.sprites.get(r.spriteKeys[r.frame]) ?: continue
            val sc = layout.spriteScale * r.scale
            val bob = r.bounce()
            val feetY = r.y + bob + r.hop

            // 발밑 그림자
            shadowPaint.color = Color.argb((70 * r.alpha).toInt().coerceIn(0, 255), 4, 6, 12)
            shadowRect.set(
                r.x - bmp.width * sc * 0.30f,
                feetY - layout.side * 0.012f,
                r.x + bmp.width * sc * 0.30f,
                feetY + layout.side * 0.022f,
            )
            canvas.drawOval(shadowRect, shadowPaint)

            canvas.save()
            canvas.translate(r.x, feetY)
            canvas.rotate(r.tilt)
            canvas.scale(r.facing * sc, sc)
            spritePaint.alpha = (r.alpha * 255).toInt().coerceIn(0, 255)
            // 스프라이트 아래쪽 SPRITE_GROUND/SPRITE_SIZE 지점이 발바닥
            canvas.drawBitmap(
                bmp,
                -bmp.width / 2f,
                -bmp.height * (Layout.SPRITE_GROUND / Layout.SPRITE_SIZE),
                spritePaint,
            )
            canvas.restore()
        }
    }

    // ------------------------------------------------------------ 글자
    private fun drawTime(
        canvas: Canvas,
        layout: Layout,
        assets: SharedAssets,
        zdt: ZonedDateTime,
        scene: Scene,
        ambient: Boolean,
    ) {
        // 시간 단위로 손글씨 모양을 정해 두고, 바뀐 숫자만 새로 그린 것처럼 튀게 한다
        val variantSeed = zdt.dayOfYear * 37 + zdt.hour
        val key = (zdt.dayOfYear shl 16) or (zdt.hour * 60 + zdt.minute)
        if (key != timeKey) {
            timeKey = key
            timeIds = TextComposer.timeGlyphs(zdt.hour, zdt.minute, is24Hour, variantSeed)
        }
        scene.timeAnim.update(timeIds, scene.time)
        LineLayout.placeAnimated(
            ids = timeIds,
            metrics = assets.metrics,
            em = layout.timeEm,
            tracking = layout.timeTracking,
            centerX = layout.cx,
            baseline = layout.timeBaseline,
            anim = scene.timeAnim,
            now = scene.time,
            dyAmp = layout.side * 0.002f,
            out = timePlaced,
        )
        if (ambient) {
            // AOD는 번인 방지를 위해 기존처럼 저휘도 단색
            drawGlyphs(canvas, timePlaced, assets, AMBIENT_ALPHA, null)
        } else if (isMulticolorTime()) {
            drawGlyphs(canvas, timePlaced, assets, 255, timePalette, tintShift = zdt.hour)
        } else {
            drawGlyphs(canvas, timePlaced, assets, 255, null)
        }
    }

    private fun drawDate(
        canvas: Canvas,
        layout: Layout,
        assets: SharedAssets,
        zdt: ZonedDateTime,
        scene: Scene,
    ) {
        val key = zdt.monthValue * 100 + zdt.dayOfMonth
        if (key != dateKey) {
            dateKey = key
            dateIds = TextComposer.dateGlyphs(
                zdt.monthValue, zdt.dayOfMonth, zdt.dayOfWeek.value - 1, zdt.dayOfYear * 17,
            )
        }
        scene.dateAnim.update(dateIds, scene.time)
        LineLayout.placeAnimated(
            ids = dateIds,
            metrics = assets.metrics,
            em = layout.dateEm,
            tracking = layout.dateTracking,
            centerX = layout.cx,
            baseline = layout.dateBaseline,
            anim = scene.dateAnim,
            now = scene.time,
            dyAmp = layout.side * 0.0012f,
            out = datePlaced,
        )
        drawGlyphs(canvas, datePlaced, assets, (255 * 0.92f).toInt(), null)
    }

    /** 날씨(온도)와 배터리 잔량을 한 줄로 그린다. 둘 다 없으면 아무것도 그리지 않는다. */
    private fun drawStatus(canvas: Canvas, layout: Layout, assets: SharedAssets, scene: Scene) {
        val weather = weatherTemp
        val batteryValue = batteryPercent
        val key = (weather ?: -1000) * 1000 + (batteryValue ?: -1)
        if (key != statusKey) {
            statusKey = key
            statusIds = TextComposer.statusGlyphs(weather, batteryValue, 41 + (weather ?: 0) * 7)
            // 앞에서부터 날씨 글자 수만큼이 날씨 구간 (음수 부호 + 숫자 + 도)
            statusWeatherSplit = if (weather == null) 0 else weather.toString().length + 1
        }
        if (statusIds.isEmpty()) return

        scene.statusAnim.update(statusIds, scene.time)
        LineLayout.placeAnimated(
            ids = statusIds,
            metrics = assets.metrics,
            em = layout.statusEm,
            tracking = layout.statusTracking,
            centerX = layout.cx,
            baseline = layout.statusBaseline,
            anim = scene.statusAnim,
            now = scene.time,
            dyAmp = layout.side * 0.0010f,
            out = statusPlaced,
        )
        // 날씨는 온도에 따라 색이 달라지고, 배터리는 20% 이하일 때만 코랄색으로 알린다
        if (statusWeatherSplit > 0) {
            val filter = weatherFilter(weather ?: 0)
            drawGlyphs(canvas, statusPlaced, assets, (255 * 0.94f).toInt(), arrayOf(filter), 0, statusWeatherSplit)
        }
        if (statusWeatherSplit < statusPlaced.size) {
            val filter = if ((batteryValue ?: 100) <= LOW_BATTERY) FILTER_CORAL else FILTER_CREAM
            drawGlyphs(
                canvas, statusPlaced, assets, (255 * 0.92f).toInt(), arrayOf(filter),
                statusWeatherSplit, statusPlaced.size,
            )
        }
    }

    private fun drawSteps(
        canvas: Canvas,
        layout: Layout,
        assets: SharedAssets,
        zdt: ZonedDateTime,
        scene: Scene,
    ) {
        val key = stepsValue * 512 + zdt.dayOfYear
        if (key != stepsKey) {
            stepsKey = key
            stepsIds = TextComposer.stepsGlyphs(stepsValue, 11 + zdt.dayOfYear)
        }
        scene.stepsAnim.update(stepsIds, scene.time)
        LineLayout.placeAnimated(
            ids = stepsIds,
            metrics = assets.metrics,
            em = layout.stepsEm,
            tracking = layout.stepsTracking,
            centerX = layout.cx,
            baseline = layout.stepsBaseline,
            anim = scene.stepsAnim,
            now = scene.time,
            dyAmp = layout.side * 0.0012f,
            out = stepsPlaced,
        )
        drawGlyphs(canvas, stepsPlaced, assets, (255 * 0.94f).toInt(), null)
    }

    /**
     * 글자 그리기 — 뒤에 어두운 테를 깔고, [tints]가 있으면 글자마다 색을 입힌다.
     * [from], [to]로 한 줄 안의 구간만 다른 색으로 그릴 수 있다.
     */
    private fun drawGlyphs(
        canvas: Canvas,
        placed: List<LineLayout.Placed>,
        assets: SharedAssets,
        alpha: Int,
        tints: Array<PorterDuffColorFilter>?,
        from: Int = 0,
        to: Int = placed.size,
        tintShift: Int = 0,
    ) {
        val shadowAlpha = (alpha * SHADOW_ALPHA).toInt().coerceIn(0, 255)
        glyphShadowPaint.alpha = shadowAlpha
        val o = SHADOW_OFFSET
        for (i in from until to) {
            val g = placed[i]
            val bmp = assets.glyphs[g.glyph] ?: continue
            val w = bmp.width * g.scale
            val h = bmp.height * g.scale
            glyphShadowDst.set(g.left - o, g.top, g.left - o + w, g.top + h)
            canvas.drawBitmap(bmp, null, glyphShadowDst, glyphShadowPaint)
            glyphShadowDst.set(g.left + o, g.top, g.left + o + w, g.top + h)
            canvas.drawBitmap(bmp, null, glyphShadowDst, glyphShadowPaint)
            glyphShadowDst.set(g.left, g.top - o, g.left + w, g.top - o + h)
            canvas.drawBitmap(bmp, null, glyphShadowDst, glyphShadowPaint)
            glyphShadowDst.set(g.left, g.top + o, g.left + w, g.top + o + h)
            canvas.drawBitmap(bmp, null, glyphShadowDst, glyphShadowPaint)
        }

        val paint = if (tints == null) glyphPaint else tintPaint
        paint.alpha = alpha
        glyphDst.set(0f, 0f, 0f, 0f)
        for (i in from until to) {
            val g = placed[i]
            val bmp = assets.glyphs[g.glyph] ?: continue
            val w = bmp.width * g.scale
            val h = bmp.height * g.scale
            glyphDst.set(g.left, g.top, g.left + w, g.top + h)
            if (tints != null) {
                paint.colorFilter = tints[(i - from + tintShift) % tints.size]
            }
            canvas.drawBitmap(bmp, null, glyphDst, paint)
        }
        if (tints != null) paint.colorFilter = null
    }

    /** 걸음수 컴플리케이션에서 오늘 걸음수를 읽는다. 없으면 기본값. */
    private fun stepsFromComplication(zdt: ZonedDateTime): Int {
        val text = shortTextOf(PokeWatchFaceService.STEP_SLOT_ID, zdt)
        return TextComposer.parseSteps(text) ?: DEFAULT_STEPS
    }

    /** 날씨 컴플리케이션에서 온도를 읽는다. 연동하지 않았거나 숫자가 없으면 null. */
    private fun weatherFromComplication(zdt: ZonedDateTime): Int? {
        val text = shortTextOf(PokeWatchFaceService.WEATHER_SLOT_ID, zdt) ?: return null
        return TextComposer.parseTemperature(text)
    }

    private fun shortTextOf(slotId: Int, zdt: ZonedDateTime): CharSequence? {
        val slot = complicationSlotsManager.complicationSlots[slotId] ?: return null
        val data = slot.renderer.getData() as? ShortTextComplicationData ?: return null
        return try {
            data.text.getTextAt(appContext.resources, zdt.toInstant())
        } catch (t: Throwable) {
            null
        }
    }

    /** 꾸미기에서 고른 '시간 숫자 색상'이 알록달록인지. */
    private fun isMulticolorTime(): Boolean {
        val option = currentUserStyleRepository.userStyle.value[TIME_COLOR_SETTING_ID]
        // 옵션 id는 ByteArray라서 내용으로 비교한다 (매 프레임 할당 없음)
        return option != null && !option.id.value.contentEquals(WHITE_ID_BYTES)
    }

    companion object {
        const val DEFAULT_STEPS = 4520
        const val AMBIENT_ALPHA = 120

        /** 날씨·배터리 줄에서 이 잔량 이하이면 코랄색으로 알린다 */
        private const val LOW_BATTERY = 20

        /** 스프라이트 캐시 상한 — 15마리 × 2프레임 + 교대 대기분까지 넉넉히 */
        private const val SPRITE_CACHE_ENTRIES = 72

        /** 글자 뒤 어두운 테 — 포켓몬 위에서도 크레파스 글자가 또렷하게 */
        private const val SHADOW_ALPHA = 0.62f
        private const val SHADOW_OFFSET = 1.2f

        /** 베젤 금속색 — 12시 방향 금, 3시 은, 6시 금, 9시 은 … 으로 도는 느낌. */
        private val METAL_BASE = intArrayOf(
            0xFFF7ECCC.toInt(), 0xFFBFCBD9.toInt(), 0xFFE2C68D.toInt(),
            0xFFA7B4C6.toInt(), 0xFFF7ECCC.toInt(),
        )
        private val METAL_POSITIONS = floatArrayOf(0f, 0.22f, 0.50f, 0.74f, 1f)

        /** AOD 링 밝기 — drawDialRings와 같은 값이라 색 배열을 미리 만들어 둔다. */
        private const val AMBIENT_LIGHT = 0.20f
        private val METAL_FULL = metalColorsAt(METAL_BASE, 1f)
        private val METAL_INNER = metalColorsAt(METAL_BASE, 0.38f)
        private val METAL_AMBIENT = metalColorsAt(METAL_BASE, AMBIENT_LIGHT)
        private val METAL_AMBIENT_DIM = metalColorsAt(METAL_BASE, AMBIENT_LIGHT * 0.38f)

        private fun metalColorsAt(base: IntArray, light: Float): IntArray = IntArray(base.size) { i ->
            val c = base[i]
            Color.argb(
                (Color.alpha(c) * light).toInt().coerceIn(0, 255),
                Color.red(c), Color.green(c), Color.blue(c),
            )
        }

        private val TIME_COLOR_SETTING_ID =
            UserStyleSetting.Id(PokeWatchFaceService.TIME_COLOR_SETTING_ID_STR)

        /** '화이트' 옵션 id (ByteArray) — 꾸미기 선택을 비교할 때 쓴다 */
        private val WHITE_ID_BYTES = PokeWatchFaceService.TIME_COLOR_WHITE.toByteArray()

        /** 시간 숫자 알록달록 팔레트 — OLED 검정 위에서 선명하고 서로 조화로운 크레파스 색. */
        private val TIME_PALETTE = intArrayOf(
            0xFFFF8A65.toInt(), // 코랄
            0xFF6FD3FF.toInt(), // 하늘
            0xFFFFD75E.toInt(), // 노랑
            0xFF7FE8B6.toInt(), // 민트
            0xFFB69CFF.toInt(), // 연보라
        )
        private val timePalette: Array<PorterDuffColorFilter> =
            Array(TIME_PALETTE.size) { PorterDuffColorFilter(TIME_PALETTE[it], PorterDuff.Mode.SRC_IN) }

        private val FILTER_CREAM = PorterDuffColorFilter(0xFFFFF6E0.toInt(), PorterDuff.Mode.SRC_IN)
        private val FILTER_CORAL = PorterDuffColorFilter(0xFFFF8A65.toInt(), PorterDuff.Mode.SRC_IN)
        private val FILTER_SKY = PorterDuffColorFilter(0xFF6FD3FF.toInt(), PorterDuff.Mode.SRC_IN)
        private val FILTER_MINT = PorterDuffColorFilter(0xFF7FE8B6.toInt(), PorterDuff.Mode.SRC_IN)
        private val FILTER_YELLOW = PorterDuffColorFilter(0xFFFFD75E.toInt(), PorterDuff.Mode.SRC_IN)

        /** 온도에 따라 날씨 글자 색을 고른다 — 추우면 하늘, 선선하면 민트, 따뜻하면 코랄. */
        private fun weatherFilter(temp: Int): PorterDuffColorFilter = when {
            temp <= 0 -> FILTER_SKY
            temp <= 10 -> FILTER_MINT
            temp <= 20 -> FILTER_YELLOW
            else -> FILTER_CORAL
        }

        /** y 값이 작은(뒤쪽) 포켓몬부터 그린다 — 프레임마다 비교기를 새로 만들지 않는다. */
        private val Y_ORDER = Comparator<Runner> { a, b -> a.y.compareTo(b.y) }
    }
}
