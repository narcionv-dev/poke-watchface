package com.kkabi.pokewatchface.preview

import com.kkabi.pokewatchface.core.GlyphMetrics
import com.kkabi.pokewatchface.core.Layout
import com.kkabi.pokewatchface.core.LineLayout
import com.kkabi.pokewatchface.core.Scene
import com.kkabi.pokewatchface.core.TextComposer
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.MultipleGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Point2D
import java.awt.image.BufferedImage
import java.io.File
import java.time.ZonedDateTime
import java.util.regex.Pattern
import javax.imageio.ImageIO
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 실제 워치페이스 렌더링을 그대로 옮긴 미리보기 렌더러 (JVM/Java2D).
 *
 * 앱과 같은 Scene·Layout·TextComposer·글리프 PNG를 쓰므로 미리보기가 곧 실제 화면이다.
 */
object PreviewCanvas {

    class Assets(
        val sprites: Map<String, BufferedImage>,
        val glyphs: Map<String, BufferedImage>,
        val metrics: Map<String, GlyphMetrics>,
    )

    fun load(root: File): Assets {
        val base = File(root, "app/src/main/assets")
        val sprites = mutableMapOf<String, BufferedImage>()
        File(base, "sprites").listFiles()?.sortedBy { it.name }?.forEach {
            sprites[it.name.removeSuffix(".png")] = ImageIO.read(it)
        }
        val glyphs = mutableMapOf<String, BufferedImage>()
        File(base, "glyphs").listFiles()?.sortedBy { it.name }?.forEach {
            glyphs[it.name.removeSuffix(".png")] = ImageIO.read(it)
        }
        val metrics = mutableMapOf<String, GlyphMetrics>()
        val json = File(base, "glyphs.json").readText()
        val p = Pattern.compile(
            "\"([^\"]+)\": \\{\\s*\"w\": (\\d+),\\s*\"h\": (\\d+),\\s*\"baseline\": (\\d+),\\s*\"em\": (\\d+)",
        )
        val m = p.matcher(json)
        while (m.find()) {
            metrics[m.group(1)!!] = GlyphMetrics(
                width = m.group(2)!!.toFloat(),
                baseline = m.group(4)!!.toFloat(),
                em = m.group(5)!!.toFloat(),
            )
        }
        return Assets(sprites, glyphs, metrics)
    }

    fun renderFace(
        assets: Assets,
        layout: Layout,
        scene: Scene,
        zdt: ZonedDateTime,
        steps: Int,
        ambient: Boolean,
        seed: Long = 20261210L,
    ): BufferedImage {
        val w = layout.w.toInt()
        val h = layout.h.toInt()
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        // 워치 원형 화면 밖은 투명
        val clip = Ellipse2D.Float(0f, 0f, w.toFloat(), h.toFloat())
        g.clip = clip

        if (ambient) {
            g.color = Color.BLACK
            g.fill(clip)
        } else {
            drawBackground(g, layout, seed)
            drawPokemon(g, assets, layout, scene)
            drawDate(g, assets, layout, zdt, scene)
        }
        drawTime(g, assets, layout, zdt, scene, ambient)
        if (!ambient) drawSteps(g, assets, layout, steps, zdt, scene)

        g.dispose()
        return img
    }

    // --------------------------------------------------------------- 배경
    private fun drawBackground(g: Graphics2D, layout: Layout, seed: Long) {
        val cx = layout.cx.toDouble()
        val cy = layout.cy.toDouble()
        val r = layout.stageRadius.toDouble()
        val radial = RadialGradientPaint(
            Point2D.Double(cx, cy), r.toFloat(),
            floatArrayOf(0f, 0.66f, 1f),
            arrayOf(Color(0x1C, 0x25, 0x40), Color(0x12, 0x1A, 0x2E), Color(0x0A, 0x0E, 0x1A)),
            MultipleGradientPaint.CycleMethod.NO_CYCLE,
        )
        g.paint = radial
        g.fill(Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2))

        val vignette = RadialGradientPaint(
            Point2D.Double(cx, cy), (r * 1.18).toFloat(),
            floatArrayOf(0f, 0.82f, 1f),
            arrayOf(Color(0, 0, 0, 0), Color(0, 0, 0, 0), Color(0, 0, 0, 205)),
            MultipleGradientPaint.CycleMethod.NO_CYCLE,
        )
        g.paint = vignette
        g.fill(Ellipse2D.Double(cx - r * 1.2, cy - r * 1.2, r * 2.4, r * 2.4))
        g.paint = null

        // 아래쪽 풀밭 느낌
        val grass = RadialGradientPaint(
            Point2D.Double(cx, cy + r * 0.45), (r * 0.95).toFloat(),
            floatArrayOf(0f, 1f),
            arrayOf(Color(60, 160, 110, 26), Color(60, 140, 100, 0)),
            MultipleGradientPaint.CycleMethod.NO_CYCLE,
        )
        g.paint = grass
        g.fill(Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2))
        g.paint = null

        val rnd = Random(seed)
        repeat((r * 0.55).toInt()) {
            val ang = rnd.nextFloat() * 6.2831855f
            val rad = r * (0.18f + 0.80f * sqrt(rnd.nextFloat()))
            val x = cx + cos(ang) * rad
            val y = cy + sin(ang) * rad
            val green = rnd.nextFloat() < 0.55f
            val alpha = 14 + rnd.nextInt(30)
            g.color = if (green) Color(120, 220, 150, alpha) else Color(130, 180, 255, alpha)
            g.fill(Ellipse2D.Double(x, y, layout.side * 0.012, layout.side * 0.012))
        }
        repeat(18) {
            val ang = rnd.nextFloat() * 6.2831855f
            val rad = r * (0.30f + 0.68f * rnd.nextFloat())
            val x = cx + cos(ang) * rad
            val y = cy + sin(ang) * rad
            g.color = Color(255, 248, 220, 40 + rnd.nextInt(50))
            val s = layout.side * 0.012
            g.fill(Ellipse2D.Double(x - s / 2, y - s / 2, s, s))
        }
    }

    // --------------------------------------------------------------- 포켓몬
    private fun drawPokemon(g: Graphics2D, assets: Assets, layout: Layout, scene: Scene) {
        for (r in scene.herd.sortedForDrawing()) {
            val bmp = assets.sprites["${r.species.id}_${r.frame}"] ?: continue
            val sc = layout.spriteScale * r.scale
            val feetY = r.y + r.bounce() + r.hop

            val g2 = g.create() as Graphics2D
            g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (0.30f * r.alpha).coerceIn(0f, 1f))
            g2.color = Color(4, 6, 12, 255)
            val sw = bmp.width * sc * 0.30
            g2.fill(Ellipse2D.Double(r.x - sw, feetY - layout.side * 0.012, sw * 2, layout.side * 0.034))
            g2.dispose()

            val gt = g.create() as Graphics2D
            gt.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, r.alpha.coerceIn(0f, 1f))
            gt.translate(r.x.toDouble(), feetY.toDouble())
            gt.rotate(Math.toRadians(r.tilt.toDouble()))
            gt.scale((r.facing * sc).toDouble(), sc.toDouble())
            gt.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
            val foot = (bmp.height * Layout.SPRITE_GROUND / Layout.SPRITE_SIZE).toInt()
            gt.drawImage(bmp, -bmp.width / 2, -foot, null)
            gt.dispose()
        }
    }

    // --------------------------------------------------------------- 글자
    private fun drawTime(
        g: Graphics2D,
        assets: Assets,
        layout: Layout,
        zdt: ZonedDateTime,
        scene: Scene,
        ambient: Boolean,
    ) {
        val variantSeed = zdt.dayOfYear * 37 + zdt.hour
        val ids = TextComposer.timeGlyphs(zdt.hour, zdt.minute, true, variantSeed)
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
        drawGlyphs(g, assets, placed, if (ambient) 0.47f else 1f)
    }

    private fun drawDate(g: Graphics2D, assets: Assets, layout: Layout, zdt: ZonedDateTime, scene: Scene) {
        val ids = TextComposer.dateGlyphs(
            zdt.monthValue, zdt.dayOfMonth, zdt.dayOfWeek.value - 1, zdt.dayOfYear * 17,
        )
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
        drawGlyphs(g, assets, placed, 0.92f)
    }

    private fun drawSteps(g: Graphics2D, assets: Assets, layout: Layout, steps: Int, zdt: ZonedDateTime, scene: Scene) {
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
        drawGlyphs(g, assets, placed, 0.94f)
    }

    private fun drawGlyphs(g: Graphics2D, assets: Assets, placed: List<LineLayout.Placed>, alpha: Float) {
        val g2 = g.create() as Graphics2D
        g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha.coerceIn(0f, 1f))
        for (p in placed) {
            val bmp = assets.glyphs[p.glyph] ?: continue
            val dw = bmp.width * p.scale
            val dh = bmp.height * p.scale
            g2.drawImage(bmp, p.left.toInt(), p.top.toInt(), dw.toInt(), dh.toInt(), null)
        }
        g2.dispose()
    }

    /** 두 장을 나란히 붙인 미리보기 시트. */
    fun compose(interactive: BufferedImage, ambient: BufferedImage, pad: Int = 26): BufferedImage {
        val w = interactive.width
        val h = interactive.height
        val sheet = BufferedImage(w * 2 + pad * 3, h + pad * 2, BufferedImage.TYPE_INT_RGB)
        val g = sheet.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0x0B0, false)
        g.color = Color(18, 22, 32)
        g.fillRect(0, 0, sheet.width, sheet.height)
        // 부드러운 배경 원
        g.color = Color(24, 29, 42)
        g.fillRoundRect(pad / 2, pad / 2, sheet.width - pad, sheet.height - pad, 28, 28)
        g.color = Color(60, 70, 92)
        g.stroke = BasicStroke(1.5f)
        g.drawRoundRect(pad / 2, pad / 2, sheet.width - pad, sheet.height - pad, 28, 28)

        g.drawImage(interactive, pad, pad, null)
        g.drawImage(ambient, pad * 2 + w, pad, null)
        g.color = Color(80, 92, 118)
        g.stroke = BasicStroke(2f)
        g.draw(Ellipse2D.Double(pad - 1.0, pad - 1.0, w + 2.0, h + 2.0))
        g.draw(Ellipse2D.Double((pad * 2 + w) - 1.0, pad - 1.0, w + 2.0, h + 2.0))
        g.dispose()
        return sheet
    }
}
