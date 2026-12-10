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
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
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

    private val METAL_BASE = arrayOf(
        Color(0xF7, 0xEC, 0xCC), Color(0xBF, 0xCB, 0xD9), Color(0xE2, 0xC6, 0x8D),
        Color(0xA7, 0xB4, 0xC6), Color(0xF7, 0xEC, 0xCC),
    )
    private val METAL_POSITIONS = floatArrayOf(0f, 0.22f, 0.50f, 0.74f, 1f)
    private const val SHADOW_ALPHA = 0.62f
    private const val SHADOW_OFFSET = 1.2f

    class Assets(
        val sprites: Map<String, BufferedImage>,
        val glyphs: Map<String, BufferedImage>,
        /** 글자 뒤에 까는 어두운 테(투명도만 남긴 검은 실루엣) */
        val glyphShadows: Map<String, BufferedImage>,
        val metrics: Map<String, GlyphMetrics>,
    )

    fun load(root: File): Assets {
        val base = File(root, "app/src/main/assets")
        val sprites = mutableMapOf<String, BufferedImage>()
        File(base, "sprites").listFiles()?.sortedBy { it.name }?.forEach {
            sprites[it.name.removeSuffix(".png")] = ImageIO.read(it)
        }
        val glyphs = mutableMapOf<String, BufferedImage>()
        val glyphShadows = mutableMapOf<String, BufferedImage>()
        File(base, "glyphs").listFiles()?.sortedBy { it.name }?.forEach {
            val img = ImageIO.read(it)
            val name = it.name.removeSuffix(".png")
            glyphs[name] = img
            glyphShadows[name] = silhouette(img)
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
        return Assets(sprites, glyphs, glyphShadows, metrics)
    }

    /** 같은 모양의 검은 실루엣 — 글자 뒤 어두운 테를 깔 때 쓴다. */
    private fun silhouette(src: BufferedImage): BufferedImage {
        val out = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until src.height) {
            for (x in 0 until src.width) {
                val a = (src.getRGB(x, y) ushr 24) and 0xFF
                out.setRGB(x, y, (a shl 24) or 0x0003050A)
            }
        }
        return out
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
            drawAmbientDial(g, layout)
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

    // --------------------------------------------------------------- 배경 (OLED 다이얼)
    private fun drawBackground(g: Graphics2D, layout: Layout, seed: Long) {
        val cx = layout.cx.toDouble()
        val cy = layout.cy.toDouble()

        g.color = Color(4, 6, 11)
        g.fillRect(0, 0, layout.w.toInt(), layout.h.toInt())

        // 1) 깊은 네이비 글로우
        val radial = RadialGradientPaint(
            Point2D.Double(cx, cy), (layout.stageRadius * 1.10f),
            floatArrayOf(0f, 0.52f, 0.86f, 1f),
            arrayOf(Color(0x12, 0x1C, 0x31), Color(0x0A, 0x0F, 0x1B), Color(0x05, 0x08, 0x0F), Color(0x03, 0x05, 0x0A)),
            MultipleGradientPaint.CycleMethod.NO_CYCLE,
        )
        g.paint = radial
        g.fill(Ellipse2D.Double(0.0, 0.0, layout.w.toDouble(), layout.h.toDouble()))
        g.paint = null

        // 2) 옅은 별가루
        val rnd = Random(seed)
        repeat(24) {
            val ang = rnd.nextFloat() * 6.2831855f
            val rad = layout.stageRadius * (0.34f + 0.62f * sqrt(rnd.nextFloat()))
            val x = cx + cos(ang) * rad
            val y = cy + sin(ang) * rad
            g.color = Color(255, 246, 214, 7 + rnd.nextInt(14))
            val s = layout.side * (0.0032 + rnd.nextFloat() * 0.0038)
            g.fill(Ellipse2D.Double(x - s, y - s, s * 2, s * 2))
        }

        // 3) 금속 베젤 링 + 인덱스 눈금
        drawDialRings(g, layout, ambient = false)
        drawIndexTicks(g, layout, ambient = false)
    }

    private fun drawAmbientDial(g: Graphics2D, layout: Layout) {
        drawDialRings(g, layout, ambient = true)
        drawIndexTicks(g, layout, ambient = true)
    }

    /** 금·은이 번갈아 도는 가는 베젤 링. Android SweepGradient와 같은 결로 그린다. */
    private fun drawDialRings(g: Graphics2D, layout: Layout, ambient: Boolean) {
        val light = if (ambient) 0.20f else 1f
        val r = layout.stageRadius + layout.side * 0.006
        drawMetalRing(g, layout, r, layout.side * (if (ambient) 0.0022 else 0.0042), light)
        drawMetalRing(
            g, layout, r - layout.side * 0.013, layout.side * 0.0014, light * 0.38f,
        )
    }

    private fun drawMetalRing(g: Graphics2D, layout: Layout, r: Double, width: Double, light: Float) {
        val steps = 180
        g.stroke = BasicStroke(width.toFloat(), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND)
        val cx = layout.cx.toDouble()
        val cy = layout.cy.toDouble()
        for (i in 0 until steps) {
            val t = i / steps.toFloat()
            val base = metalColor(t)
            g.color = Color(
                base.red, base.green, base.blue,
                (255 * light).toInt().coerceIn(0, 255),
            )
            // 12시에서 시작해 시계 방향으로 (Java2D 각도는 반시계가 +)
            val start = 90.0 - 360.0 * t
            g.draw(Arc2D.Double(cx - r, cy - r, r * 2, r * 2, start, -360.0 / steps - 0.9, Arc2D.OPEN))
        }
    }

    /** 60칸 인덳스 눈금 — 12·3·6·9시만 조금 길고 밝다. */
    private fun drawIndexTicks(g: Graphics2D, layout: Layout, ambient: Boolean) {
        val cx = layout.cx.toDouble()
        val cy = layout.cy.toDouble()
        val rOuter = layout.stageRadius + layout.side * 0.0015
        val minorLen = layout.side * 0.0085
        val majorLen = layout.side * 0.019
        for (i in 0 until 60) {
            val major = i % 5 == 0
            if (ambient && !major) continue
            val a = Math.toRadians(i * 6.0 - 90.0)
            val len = if (major) majorLen else minorLen
            g.color = when {
                ambient -> Color(226, 203, 152, 46)
                major -> Color(232, 210, 160, 168)
                else -> Color(198, 178, 132, 66)
            }
            g.stroke = BasicStroke(
                (if (major) layout.side * 0.0030 else layout.side * 0.0017).toFloat(),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
            )
            g.draw(
                Line2D.Double(
                    cx + cos(a) * rOuter, cy + sin(a) * rOuter,
                    cx + cos(a) * (rOuter - len), cy + sin(a) * (rOuter - len),
                ),
            )
        }
    }

    private fun metalColor(t: Float): Color {
        var i = 0
        while (i < METAL_POSITIONS.size - 2 && t > METAL_POSITIONS[i + 1]) i++
        val p0 = METAL_POSITIONS[i]
        val p1 = METAL_POSITIONS[i + 1]
        val k = ((t - p0) / (p1 - p0)).coerceIn(0f, 1f)
        val a = METAL_BASE[i]
        val b = METAL_BASE[i + 1]
        fun mix(x: Int, y: Int) = (x + (y - x) * k).toInt()
        return Color(
            mix(a.red, b.red), mix(a.green, b.green), mix(a.blue, b.blue),
        )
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
        // 1) 글자 뒤 어두운 테 — 포켓몬 몸 위로 글자가 지나가도 또렷하게 읽힌다
        val sh = g.create() as Graphics2D
        sh.composite = AlphaComposite.getInstance(
            AlphaComposite.SRC_OVER, (alpha * SHADOW_ALPHA).coerceIn(0f, 1f),
        )
        val o = SHADOW_OFFSET
        for (p in placed) {
            val bmp = assets.glyphShadows[p.glyph] ?: continue
            val dw = bmp.width * p.scale
            val dh = bmp.height * p.scale
            intArrayOf(-1, 1, 0, 0).forEachIndexed { i, sx ->
                val sy = if (i < 2) 0f else if (i == 2) -o else o
                val dx = if (i < 2) sx * o else 0f
                sh.drawImage(bmp, (p.left + dx).toInt(), (p.top + sy).toInt(), dw.toInt(), dh.toInt(), null)
            }
        }
        sh.dispose()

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
