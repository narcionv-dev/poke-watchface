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
import com.kkabi.pokewatchface.core.GlyphMetrics
import com.kkabi.pokewatchface.core.Layout
import com.kkabi.pokewatchface.core.LineLayout
import com.kkabi.pokewatchface.core.Scene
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
 * - 인터랙티브: 금속 베젤을 두른 검은 다이얼 위에서 1·2세대 포켓몬 9~12마리가
 *   제 구역을 맡아 뛰어다니고, 중앙에 크레파스 손글씨 시간·날짜·걸음수가 표시된다.
 * - AOD: 배경/포켓몬을 모두 숨기고, 가는 베젤 링과 12시 눈금, 시간만 낮은 휘도로 그린다.
 */
class PokeRenderer(
    context: Context,
    surfaceHolder: SurfaceHolder,
    currentUserStyleRepository: CurrentUserStyleRepository,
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

    private var scene: Scene? = null
    private var sceneSize = 0
    private var background: Bitmap? = null
    private var lastNanos = 0L

    private val glyphPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    // 포켓몬 몸 위로 글자가 지나갈 때도 읽히도록, 글자 뒤에 아주 얇은 어두운 테를 깐다
    private val glyphShadowPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.rgb(3, 5, 10), PorterDuff.Mode.SRC_IN)
    }
    private val glyphDst = RectF()
    private val glyphShadowDst = RectF()
    // 도트 스프라이트는 보간하지 않는다 — 픽셀을 섞으면 뭉개진다.
    private val spritePaint = Paint()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

    class SharedAssets(
        val sprites: Map<String, Bitmap>,
        val glyphs: Map<String, Bitmap>,
        val metrics: Map<String, GlyphMetrics>,
    ) : Renderer.SharedAssets {
        override fun onDestroy() {
            sprites.values.forEach { it.recycle() }
            glyphs.values.forEach { it.recycle() }
        }
    }

    override suspend fun createSharedAssets(): SharedAssets = withContext(Dispatchers.IO) {
        val sprites = mutableMapOf<String, Bitmap>()
        appContext.assets.list("sprites")?.forEach { file ->
            val name = file.removeSuffix(".png")
            appContext.assets.open("sprites/$file").use {
                sprites[name] = BitmapFactory.decodeStream(it)
            }
        }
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
        SharedAssets(sprites, glyphs, metrics)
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

        val layout = Layout(w, h)
        val scene = sceneFor(layout, w)
        val ambient = renderParameters.drawMode == DrawMode.AMBIENT

        val nowNanos = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else ((nowNanos - lastNanos) / 1_000_000_000.0).toFloat()
        lastNanos = nowNanos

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
            drawTime(canvas, layout, sharedAssets, zonedDateTime, scene, ambient = false)
            drawSteps(canvas, layout, sharedAssets, zonedDateTime, scene)
        }
        canvas.restore()
    }

    override fun renderHighlightLayer(
        canvas: Canvas,
        bounds: Rect,
        zonedDateTime: ZonedDateTime,
        sharedAssets: SharedAssets,
    ) = Unit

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
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        drawDialRings(canvas, layout, p, ambient = true)
        drawIndexTicks(canvas, layout, p, ambient = true)
    }

    /** 금·은이 번갈아 도는 가는 베젤 링. 휘도를 낮춰 과하지 않게. */
    private fun drawDialRings(canvas: Canvas, layout: Layout, p: Paint, ambient: Boolean) {
        val r = layout.stageRadius + layout.side * 0.006f
        val light = if (ambient) 0.20f else 1f

        // 바깥 테 — 가장 밝은 선
        p.style = Paint.Style.STROKE
        p.shader = SweepGradient(layout.cx, layout.cy, metalColors(light), METAL_POSITIONS)
        p.strokeWidth = layout.side * (if (ambient) 0.0022f else 0.0042f)
        p.strokeCap = Paint.Cap.BUTT
        canvas.drawCircle(layout.cx, layout.cy, r, p)

        // 안쪽 헤어라인 — 조금 어둡게, 링이 두 겹으로 보이게
        p.shader = SweepGradient(layout.cx, layout.cy, metalColors(light * 0.38f), METAL_POSITIONS)
        p.strokeWidth = layout.side * 0.0014f
        canvas.drawCircle(layout.cx, layout.cy, r - layout.side * 0.013f, p)
        p.shader = null
    }

    /** 60칸 인덳스 눈금 — 12·3·6·9시만 조금 길고 밝다. */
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

    /** 금은 메탈 색을 [light]만큼 밝기만 조절해 돌려 쓴다. */
    private fun metalColors(light: Float): IntArray = IntArray(METAL_BASE.size) { i ->
        val c = METAL_BASE[i]
        Color.argb(
            (Color.alpha(c) * light).toInt().coerceIn(0, 255),
            Color.red(c), Color.green(c), Color.blue(c),
        )
    }


    // ------------------------------------------------------------ 포켓몬
    private fun drawPokemon(canvas: Canvas, layout: Layout, assets: SharedAssets, scene: Scene) {
        for (r in scene.herd.sortedForDrawing()) {
            val bmp = assets.sprites["${r.species.id}_${r.frame}"] ?: continue
            val sc = layout.spriteScale * r.scale
            val bob = r.bounce()
            val feetY = r.y + bob + r.hop

            // 발밑 그림자
            shadowPaint.color = Color.argb((70 * r.alpha).toInt().coerceIn(0, 255), 4, 6, 12)
            canvas.drawOval(
                RectF(
                    r.x - bmp.width * sc * 0.30f,
                    feetY - layout.side * 0.012f,
                    r.x + bmp.width * sc * 0.30f,
                    feetY + layout.side * 0.022f,
                ),
                shadowPaint,
            )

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
        val ids = TextComposer.timeGlyphs(zdt.hour, zdt.minute, is24Hour, variantSeed)
        scene.timeAnim.update(ids, scene.time)
        val placed = LineLayout.place(
            ids = ids,
            metrics = assets.metrics,
            em = layout.timeEm,
            tracking = layout.timeTracking,
            centerX = layout.cx,
            baseline = layout.timeBaseline,
            scaleAt = { i -> scene.timeAnim.scale(i, scene.time) },
            dyAt = { i -> scene.timeAnim.dy(i, scene.time, layout.side * 0.002f) },
        )
        glyphPaint.alpha = if (ambient) AMBIENT_ALPHA else 255
        drawGlyphs(canvas, placed, assets)
    }

    private fun drawDate(
        canvas: Canvas,
        layout: Layout,
        assets: SharedAssets,
        zdt: ZonedDateTime,
        scene: Scene,
    ) {
        val day = zdt.dayOfMonth
        val ids = TextComposer.dateGlyphs(zdt.monthValue, day, zdt.dayOfWeek.value - 1, zdt.dayOfYear * 17)
        scene.dateAnim.update(ids, scene.time)
        val placed = LineLayout.place(
            ids = ids,
            metrics = assets.metrics,
            em = layout.dateEm,
            tracking = layout.dateTracking,
            centerX = layout.cx,
            baseline = layout.dateBaseline,
            scaleAt = { i -> scene.dateAnim.scale(i, scene.time) },
            dyAt = { i -> scene.dateAnim.dy(i, scene.time, layout.side * 0.0012f) },
        )
        glyphPaint.alpha = (255 * 0.92f).toInt()
        drawGlyphs(canvas, placed, assets)
    }

    private fun drawSteps(
        canvas: Canvas,
        layout: Layout,
        assets: SharedAssets,
        zdt: ZonedDateTime,
        scene: Scene,
    ) {
        val steps = stepsValue(zdt)
        val ids = TextComposer.stepsGlyphs(steps, 11 + zdt.dayOfYear)
        scene.stepsAnim.update(ids, scene.time)
        val placed = LineLayout.place(
            ids = ids,
            metrics = assets.metrics,
            em = layout.stepsEm,
            tracking = layout.stepsTracking,
            centerX = layout.cx,
            baseline = layout.stepsBaseline,
            scaleAt = { i -> scene.stepsAnim.scale(i, scene.time) },
            dyAt = { i -> scene.stepsAnim.dy(i, scene.time, layout.side * 0.0012f) },
        )
        glyphPaint.alpha = (255 * 0.94f).toInt()
        drawGlyphs(canvas, placed, assets)
    }

    private fun drawGlyphs(canvas: Canvas, placed: List<LineLayout.Placed>, assets: SharedAssets) {
        val shadowAlpha = (glyphPaint.alpha * SHADOW_ALPHA).toInt().coerceIn(0, 255)
        for (g in placed) {
            val bmp = assets.glyphs[g.glyph] ?: continue
            val w = bmp.width * g.scale
            val h = bmp.height * g.scale
            glyphShadowPaint.alpha = shadowAlpha
            val o = SHADOW_OFFSET
            for (i in 0 until 4) {
                val dx = if (i == 0) -o else if (i == 1) o else 0f
                val dy = if (i == 2) -o else if (i == 3) o else 0f
                glyphShadowDst.set(g.left + dx, g.top + dy, g.left + w + dx, g.top + h + dy)
                canvas.drawBitmap(bmp, null, glyphShadowDst, glyphShadowPaint)
            }
            glyphDst.set(g.left, g.top, g.left + w, g.top + h)
            canvas.drawBitmap(bmp, null, glyphDst, glyphPaint)
        }
    }

    /** 워치 걸음수 컴플리케이션에서 오늘 걸음수를 읽는다. 없으면 기본값. */
    private fun stepsValue(zdt: ZonedDateTime): Int {
        val slot = complicationSlotsManager.complicationSlots[PokeWatchFaceService.STEP_SLOT_ID]
        val complication = slot?.renderer
        val data = complication?.getData() as? ShortTextComplicationData
        val text = try {
            data?.text?.getTextAt(appContext.resources, zdt.toInstant())
        } catch (t: Throwable) {
            null
        }
        return TextComposer.parseSteps(text) ?: DEFAULT_STEPS
    }

    companion object {
        const val DEFAULT_STEPS = 4520
        const val AMBIENT_ALPHA = 120

        /** 글자 뒤 어두운 테 — 포켓몬 위에서도 크레파스 글자가 또렷하게 */
        private const val SHADOW_ALPHA = 0.62f
        private const val SHADOW_OFFSET = 1.2f

        /** 베젤 금속색 — 12시 방향 금, 3시 은, 6시 금, 9시 은 … 으로 도는 느낌. */
        private val METAL_BASE = intArrayOf(
            0xFFF7ECCC.toInt(), 0xFFBFCBD9.toInt(), 0xFFE2C68D.toInt(),
            0xFFA7B4C6.toInt(), 0xFFF7ECCC.toInt(),
        )
        private val METAL_POSITIONS = floatArrayOf(0f, 0.22f, 0.50f, 0.74f, 1f)
    }
}
