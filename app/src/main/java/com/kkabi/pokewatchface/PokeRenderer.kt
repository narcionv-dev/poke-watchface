package com.kkabi.pokewatchface

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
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
 * - 인터랙티브: 별빛 스테이지 위에서 1·2세대 포켓몬 6~8마리가 뛰어다니고,
 *   중앙에 크레파스 손글씨 시간·날짜·걸음수가 표시된다.
 * - AOD: 배경/포켓몬을 모두 숨기고 시간만 낮은 휘도로 그린다.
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

    // ------------------------------------------------------------ 배경
    private fun backgroundFor(w: Float, h: Float, layout: Layout): Bitmap {
        val cached = background
        if (cached != null && cached.width == w.toInt() && cached.height == h.toInt()) return cached

        val bmp = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1) 은은한 원형 무대 그라데이션
        p.shader = RadialGradient(
            layout.cx, layout.cy, layout.stageRadius * 1.02f,
            intArrayOf(0xFF1C2540.toInt(), 0xFF121a2e.toInt(), 0xFF0A0E1A.toInt()),
            floatArrayOf(0f, 0.66f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(layout.cx, layout.cy, layout.stageRadius, p)
        p.shader = null

        // 2) 바깥쪽은 살짝 더 어둡게 (테두리 선 없이 무대 느낌만)
        p.shader = RadialGradient(
            layout.cx, layout.cy, layout.stageRadius * 1.18f,
            intArrayOf(0x00000000, 0x00000000, 0xCC000000.toInt()),
            floatArrayOf(0f, 0.82f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(layout.cx, layout.cy, layout.stageRadius * 1.2f, p)
        p.shader = null

        // 3) 잔디/모래 도트 — 무대 안쪽에 아주 옅게
        val rnd = Random(20261210)
        val dots = (layout.stageRadius * 0.55f).toInt()
        repeat(dots) {
            val ang = rnd.nextFloat() * 6.2831855f
            val rad = layout.stageRadius * (0.18f + 0.80f * kotlin.math.sqrt(rnd.nextFloat()))
            val x = layout.cx + cos(ang) * rad
            val y = layout.cy + sin(ang) * rad
            val green = rnd.nextFloat() < 0.55f
            val alpha = 14 + rnd.nextInt(30)
            p.color = if (green) Color.argb(alpha, 120, 220, 150) else Color.argb(alpha, 130, 180, 255)
            canvas.drawCircle(x, y, layout.side * (0.004f + rnd.nextFloat() * 0.006f), p)
        }

        // 4) 작은 별빛
        repeat(18) {
            val ang = rnd.nextFloat() * 6.2831855f
            val rad = layout.stageRadius * (0.30f + 0.68f * rnd.nextFloat())
            val x = layout.cx + cos(ang) * rad
            val y = layout.cy + sin(ang) * rad
            p.color = Color.argb(40 + rnd.nextInt(50), 255, 248, 220)
            val s = layout.side * 0.006f
            canvas.drawCircle(x, y, s, p)
        }

        // 5) 아래쪽 은은한 풀밭 느낌 (반원 아치)
        val grass = Paint(Paint.ANTI_ALIAS_FLAG)
        grass.shader = LinearGradient(
            0f, layout.cy + layout.stageRadius * 0.25f, 0f, layout.cy + layout.stageRadius,
            Color.argb(0, 60, 140, 100), Color.argb(26, 60, 160, 110), Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(layout.cx, layout.cy, layout.stageRadius, grass)

        background = bmp
        return bmp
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
        for (g in placed) {
            val bmp = assets.glyphs[g.glyph] ?: continue
            val dst = RectF(g.left, g.top, g.left + bmp.width * g.scale, g.top + bmp.height * g.scale)
            canvas.drawBitmap(bmp, null, dst, glyphPaint)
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
    }
}
