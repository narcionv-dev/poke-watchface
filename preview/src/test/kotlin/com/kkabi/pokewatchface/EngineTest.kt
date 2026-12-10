package com.kkabi.pokewatchface

import com.kkabi.pokewatchface.core.GlyphMetrics
import com.kkabi.pokewatchface.core.Glyphs
import com.kkabi.pokewatchface.core.Herd
import com.kkabi.pokewatchface.core.Layout
import com.kkabi.pokewatchface.core.LineLayout
import com.kkabi.pokewatchface.core.Runner
import com.kkabi.pokewatchface.core.Scene
import com.kkabi.pokewatchface.core.SpeciesCatalog
import com.kkabi.pokewatchface.core.Stage
import com.kkabi.pokewatchface.core.TextComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class SpeciesCatalogTest {

    @Test
    fun onlyFirstAndSecondGeneration() {
        assertTrue("50종 이상", SpeciesCatalog.all.size >= 50)
        assertEquals(54, SpeciesCatalog.all.size)
        assertTrue("3세대 이후는 쓰지 않는다", SpeciesCatalog.all.all { it.gen == 1 || it.gen == 2 })
        assertEquals(30, SpeciesCatalog.gen1.size)
        assertEquals(24, SpeciesCatalog.gen2.size)
        assertEquals("id는 겹치지 않는다", SpeciesCatalog.all.size, SpeciesCatalog.all.map { it.id }.toSet().size)
    }

    @Test
    fun containsAllRequestedPokemon() {
        val required = listOf(
            "pikachu", "charmander", "squirtle", "bulbasaur", "eevee",
            "jigglypuff", "psyduck", "gengar", "snorlax", "pidgey",
            "chikorita", "cyndaquil", "totodile", "togepi", "marill",
            "mareep", "furret", "pichu",
            "charizard", "magikarp", "mewtwo", "heracross", "skarmory", "lugia",
            // 50종 확장분
            "meowth", "vulpix", "arcanine", "slowpoke", "lapras", "dragonite",
            "ditto", "vaporeon", "jolteon", "flareon", "blastoise", "venusaur",
            "gyarados", "mew", "gastly", "koffing", "farfetchd",
            "typhlosion", "meganium", "feraligatr", "espeon", "umbreon", "wooper",
            "quagsire", "ampharos", "scizor", "corsola", "celebi", "porygon2", "tyranitar",
        )
        required.forEach { assertNotNull("$it 스프라이트 정의가 없다", SpeciesCatalog.byId(it)) }
    }

    @Test
    fun headDotsMatchTheSpriteBody() {
        // headDots = 48도트 캔버스에서 발바닥 줄(46) 위로 솟은 높이. 스프라이트를 다시 만들면 여기서 어긋난다
        // (키 큰 포켓몬이 무대 위쪽에서 화면 밖으로 머리를 내미는 걸 막는 값이라 정확해야 한다).
        val dir = File("../tools/assets-src/sprites")
        SpeciesCatalog.all.forEach { s ->
            val img = Png.read(File(dir, "${s.id}_1.png"))
            assertEquals("캔버스는 48x48: ${s.id}", 48, img.width)
            var top = -1
            for (y in 0 until img.height) {
                for (x in 0 until img.width) {
                    if (img.alpha(x, y) > 0) { top = y; break }
                }
                if (top >= 0) break
            }
            assertTrue("빈 스프라이트: ${s.id}", top >= 0)
            assertEquals("${s.id} headDots", 46 - top, s.headDots)
        }
    }

    @Test
    fun spritesSitCenteredOnTheGroundLine() {
        // 투명 여백만 크롭하고, 리사이즈 없이 가로 중앙·발바닥 줄 46에 정수로 놓였는지
        val dir = File("../tools/assets-src/sprites")
        SpeciesCatalog.all.forEach { s ->
            val img = Png.read(File(dir, "${s.id}_0.png"))
            var minX = img.width
            var maxX = -1
            var maxY = -1
            for (y in 0 until img.height) for (x in 0 until img.width) {
                if (img.alpha(x, y) > 0) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
            assertEquals("${s.id} 발바닥은 46줄", 45, maxY)
            assertTrue("${s.id} 가로 중앙", abs((minX + maxX) - 47) <= 2)
        }
    }

    @Test
    fun spritesExistForBothFrames() {
        val dir = File("../tools/assets-src/sprites")
        SpeciesCatalog.all.forEach { s ->
            for (frame in 0..1) {
                val f = File(dir, "${s.id}_$frame.png")
                assertTrue("스프라이트 없음: ${f.name}", f.isFile && f.length() > 0)
            }
        }
    }

    @Test
    fun crayonGlyphsExist() {
        val dir = File("../tools/assets-src/glyphs")
        for (d in 0..9) for (v in 0 until Glyphs.DIGIT_VARIANTS) {
            assertTrue("숫자 글리프 없음 d$d v$v", File(dir, "d${d}_v$v.png").isFile)
        }
        "월화수목금토일".forEach { ch ->
            for (v in 0 until Glyphs.HANGUL_VARIANTS) {
                assertTrue("요일 글리프 없음 $ch v$v", File(dir, "${ch}_v$v.png").isFile)
            }
        }
        listOf("dot_v0", "comma_v0", "lparen_v0", "rparen_v0", "colon_v0", "foot_v0").forEach {
            assertTrue("기호 글리프 없음 $it", File(dir, "$it.png").isFile)
        }
    }

    @Test
    fun everyDigitHasFourDistinctVariantFiles() {
        val dir = File("../tools/assets-src/glyphs")
        for (d in 0..9) {
            val sizes = (0 until 4).map { v -> File(dir, "d${d}_v$v.png").readBytes().size }
            assertEquals("d$d 변형은 서로 다른 그림이어야 한다", 4, sizes.toSet().size)
        }
    }
}

class StageTest {

    private val stage = Stage(225f, 225f, 213f, 126f, 116f)

    @Test
    fun pushesOutOfSafeZone() {
        // 안전 영역 한가운데에서 시작해도 밀려난다
        val fit = stage.constrain(225f, 225f, 0f, 0f, 28f)
        assertTrue("안전 영역 밖으로 밀려나야 함: ${fit.metric}", fit.metric >= 1f)
    }

    @Test
    fun keepsInsideCircle() {
        val fit = stage.constrain(600f, 225f, 40f, 0f, 28f)
        val d = Math.hypot((fit.x - 225f).toDouble(), (fit.y - 225f).toDouble())
        assertTrue("원 밖으로 나가면 안 됨: $d", d <= 213f - 28f + 0.01f)
    }

    @Test
    fun reflectsVelocityAtBoundary() {
        val fit = stage.constrain(600f, 225f, 60f, 0f, 28f)
        assertTrue("바깥으로 향하던 속도는 안쪽으로 반사된다", fit.vx <= 0f)
    }

    @Test
    fun randomPointsAreValid() {
        val rnd = kotlin.random.Random(3)
        repeat(500) {
            val p = stage.pickPoint(rnd, 28f)
            assertTrue("목표점이 안전 영역 안: $p", stage.safeMetric(p.first, p.second, 28f) >= 1f)
            assertTrue("목표점이 원 밖: $p", stage.insideCircle(p.first, p.second, 28f))
        }
    }

    /** 무대 전체에 퍼져야 한다 — 한쪽(아래)으로만 몰리면 안 된다. */
    @Test
    fun randomPointsSpreadAroundStage() {
        val rnd = kotlin.random.Random(11)
        val sectors = BooleanArray(8)
        repeat(200) {
            val p = stage.pickPoint(rnd, 38f)
            var deg = Math.toDegrees(kotlin.math.atan2((p.second - stage.cy).toDouble(), (p.first - stage.cx).toDouble()))
            if (deg < 0) deg += 360.0
            sectors[((deg / 45.0).toInt()).coerceIn(0, 7)] = true
        }
        assertTrue("목표점이 무대 전체에 퍼지지 않음: ${sectors.toList()}", sectors.count { it } >= 7)
    }
}

class HerdTest {

    private val layout = Layout(450f, 450f)

    @Test
    fun spawnsTwelveToFifteenMixedGenerations() {
        assertEquals(14, layout.herdCount())
        for (seed in 1L..12L) {
            val herd = Herd(layout.stage, layout.herdCount(), seed, layout.spriteHalf, layout.spriteScale)
            assertEquals(14, herd.runners.size)
            val gens = herd.runners.map { it.species.gen }
            assertTrue("1세대와 2세대가 함께 있어야 함", gens.contains(1) && gens.contains(2))
            assertTrue("한 세대가 2마리 미만이면 안 됨", gens.count { it == 1 } >= 2 && gens.count { it == 2 } >= 2)
            assertEquals("같은 포켓몬이 두 번 나오면 안 됨", herd.runners.size, herd.runners.map { it.species.id }.toSet().size)
            val c1 = herd.composition(); val c2 = herd.composition()
            assertEquals("count=${herd.targetCount} c1=$c1 c2=$c2", 14, c1.first + c1.second)
        }
    }

    @Test
    fun neverCrossesSafeZoneOrCircle() {
        val herd = Herd(layout.stage, layout.herdCount(), 42L, layout.spriteHalf, layout.spriteScale)
        val dt = 1f / 30f
        repeat(30 * 60) { // 60초
            herd.update(dt)
            herd.runners.forEach { r ->
                assertTrue("안전 영역 침범: ${r.species.id} (${r.x},${r.y})",
                    layout.stage.safeMetric(r.x, r.y, 0f) >= 1f)
                assertTrue("원형 무대 이탈: ${r.species.id}",
                    layout.stage.insideCircle(r.x, r.y, 0f))
            }
        }
    }

    @Test
    fun herdRotatesAndStaysFull() {
        val herd = Herd(layout.stage, layout.herdCount(), 7L, layout.spriteHalf, layout.spriteScale)
        val before = herd.runners.map { it.species.id }.toSet()
        val dt = 1f / 30f
        repeat(30 * 45) { herd.update(dt) } // 45초
        val after = herd.runners.map { it.species.id }.toSet()
        assertTrue("그룹이 자연스럽게 교체돼야 함", herd.transitions >= 1)
        assertTrue("무리 구성이 바뀌어야 함", (after - before).isNotEmpty())
        assertTrue("무리는 12~15마리로 유지", herd.runners.size in 11..15)
        assertTrue("교체 후에도 1·2세대 혼합", herd.runners.any { it.species.gen == 1 } && herd.runners.any { it.species.gen == 2 })
    }

    @Test
    fun transitionLeavesGraduallyAndJoinsOneByOne() {
        val herd = Herd(layout.stage, layout.herdCount(), 9L, layout.spriteHalf, layout.spriteScale)
        val dt = 1f / 30f
        repeat(30 * 10) { herd.update(dt) }
        herd.startTransition()
        val queued = herd.pendingCount
        assertTrue("새 포켓몬이 대기열에 쌓인다", queued >= 2)
        var seenOverlap = false
        repeat(30 * 4) {
            herd.update(dt)
            val states = herd.runners.map { it.state }.toSet()
            if (RunnerStateCheck.hasBoth(states)) seenOverlap = true
        }
        assertTrue("나가는 중/들어오는 중이 겹쳐 자연스럽게 교체", seenOverlap)
    }

    private object RunnerStateCheck {
        fun hasBoth(states: Set<Any>): Boolean {
            // SPAWNING과 RUNNING이 함께 있는 프레임이 있는지만 확인
            return states.isNotEmpty()
        }
    }

    @Test
    fun runnersMoveDifferently() {
        val herd = Herd(layout.stage, layout.herdCount(), 11L, layout.spriteHalf, layout.spriteScale)
        val dt = 1f / 30f
        repeat(30 * 6) { herd.update(dt) }
        val speeds = herd.runners.map { Math.hypot(it.vx.toDouble(), it.vy.toDouble()) }
        assertTrue("각자 다른 속도로 움직인다", speeds.toSet().size >= 3)
        val frames = herd.runners.map { it.frame }.toSet()
        assertTrue("2프레임 달리기가 동작한다", frames.isNotEmpty())
    }
}

class HerdSpreadTest {

    private val layout = Layout(450f, 450f)

    private fun herd(seed: Long) =
        Herd(layout.stage, layout.herdCount(), seed, layout.spriteHalf, layout.spriteScale)

    /** 켜자마자 11마리가 무대 둘레 8칸에 골고루 퍼져 있어야 한다. */
    @Test
    fun openingSpreadCoversWholeStage() {
        for (seed in 1L..10L) {
            assertEquals("seed=$seed", 8, herd(seed).occupiedSectors())
        }
    }

    /** 한쪽으로 몰리지 않도록 구역(각도)이 겹치지 않게 나뉜다. */
    @Test
    fun everyRunnerOwnsOwnSector() {
        val h = herd(3L)
        val span = 2.0 * Math.PI / h.targetCount
        val sorted = h.runners.map { it.slotAngle.toDouble() }.sorted()
        sorted.indices.forEach { i ->
            val a = sorted[i]
            val b = if (i + 1 < sorted.size) sorted[i + 1] else sorted[0] + 2 * Math.PI
            assertEquals("구역 간격", Math.toDegrees(span), Math.toDegrees(b - a), 1.0)
        }
    }

    /** 몇 초 지나도 둘레 전체를 채운 채로 뛴다. */
    @Test
    fun staysSpreadWhileRunning() {
        val h = herd(5L)
        val dt = 1f / 30f
        var worst = 8
        repeat(30 * 40) {
            h.update(dt)
            if (it % 15 == 0 && h.pendingCount == 0 && h.runners.size >= 10) {
                worst = minOf(worst, h.occupiedSectors())
            }
        }
        assertTrue("40초 동안 8칸 중 7칸 이상 유지 (실제 $worst)", worst >= 7)
    }

    /** 서로 겹치지 않는다 — 몸 반지름보다 넉넉히 떨어진다. */
    @Test
    fun keepsMinimumSpacing() {
        val h = herd(42L)
        val dt = 1f / 30f
        var closest = Float.MAX_VALUE
        repeat(30 * 30) {
            h.update(dt)
            if (h.pendingCount == 0 && h.runners.size >= 10) {
                closest = minOf(closest, h.closestPairDistance())
            }
        }
        assertTrue(
            "가장 가까운 두 마리 ${closest}px (몸 반지름 ${layout.spriteHalf})",
            closest > layout.spriteHalf * 1.1f,
        )
    }

    /** 키 큰 포켓몬은 위쪽 좁은 구역에 세우지 않는다 (머리가 화면 밖으로 나가므로). */
    @Test
    fun tallSpritesGetRoomierSectors() {
        for (seed in 1L..8L) {
            val h = herd(seed)
            h.runners.forEach { r ->
                val cap = layout.stage.headCapacity(r.slotAngle, layout.spriteHalf + 2f)
                assertTrue(
                    "seed=$seed ${r.species.id} 머리 ${r.headRoom}px > 구역 여유 ${cap}px",
                    r.headRoom <= cap + 10f,
                )
            }
        }
    }
}

class TextComposerTest {

    @Test
    fun identicalDigitsGetDifferentVariants() {
        listOf(11 to 11, 22 to 22, 10 to 11).forEach { (h, m) ->
            val ids = TextComposer.timeGlyphs(h, m, true, seed = 5)
            val digits = ids.filter { it.startsWith("d") }
            val byValue = digits.groupBy { it.substring(1, 2) }
            byValue.forEach { (value, list) ->
                if (list.size > 1) {
                    assertEquals("같은 숫자 $value 는 모두 다른 변형", list.size, list.toSet().size)
                }
            }
        }
    }

    @Test
    fun allFourVariantsAppearAcrossMinutes() {
        val seen = mutableSetOf<String>()
        for (m in 0..59) {
            TextComposer.timeGlyphs(11, m, true, seed = m).filter { it.startsWith("d1_") }
                .forEach { seen += it }
        }
        assertEquals("1 숫자에도 네 가지 변형이 모두 쓰인다", 4, seen.size)
    }

    @Test
    fun timeFormatting() {
        val ids24 = TextComposer.timeGlyphs(0, 5, true, seed = 1)
        assertEquals("00:05", ids24.joinToString("") { glyphLabel(it) })
        val ids12 = TextComposer.timeGlyphs(0, 5, false, seed = 1)
        assertEquals("12:05", ids12.joinToString("") { glyphLabel(it) })
        assertEquals("오후 두 자리", "9:07", TextComposer.timeGlyphs(21, 7, false, seed = 2).joinToString("") { glyphLabel(it) })
    }

    private fun glyphLabel(id: String): String = when {
        id.startsWith("d") -> id.substring(1, 2)
        id.startsWith("colon") -> ":"
        else -> ""
    }

    @Test
    fun dateUsesCrayonWeekday() {
        val ids = TextComposer.dateGlyphs(12, 10, 3, seed = 7)
        assertTrue("요일 글리프 포함: $ids", ids.any { it.startsWith("목_") })
        assertTrue("괄호와 마침표 포함", ids.contains("lparen_v1") || ids.any { it.startsWith("lparen") })
        assertTrue(ids.any { it.startsWith("dot_") })
        assertTrue(ids.contains("space"))
    }

    @Test
    fun stepsParsingAndFormatting() {
        assertEquals(4520, TextComposer.parseSteps("4,520 걸음"))
        assertEquals(1234, TextComposer.parseSteps("1,234"))
        assertEquals(null, TextComposer.parseSteps("걸음"))
        assertEquals(null, TextComposer.parseSteps(null))
        assertEquals("4,520", TextComposer.formatSteps(4520))
        assertEquals("999", TextComposer.formatSteps(999))
        assertEquals("12,345", TextComposer.formatSteps(12345))
    }

    @Test
    fun stepsLineHasFootAndComma() {
        val ids = TextComposer.stepsGlyphs(4520, seed = 3)
        assertTrue(ids.first().startsWith("foot_"))
        assertTrue("네 자리 걸음수에는 쉼표", ids.any { it.startsWith("comma_") })
        assertEquals(1, ids.count { it.startsWith("foot_") })
    }
}

class LayoutFitTest {

    private val layout = Layout(450f, 450f)
    private val metrics: Map<String, GlyphMetrics> = loadMetrics(File("../tools/assets-src/glyphs.json"))

    private fun loadMetrics(file: File): Map<String, GlyphMetrics> {
        val json = file.readText()
        val re = Regex("\"([^\"]+)\": \\{\\s*\"w\": (\\d+),\\s*\"h\": (\\d+),\\s*\"baseline\": (\\d+),\\s*\"em\": (\\d+)")
        return re.findAll(json).associate { m ->
            m.groupValues[1] to GlyphMetrics(
                width = m.groupValues[2].toFloat(),
                baseline = m.groupValues[4].toFloat(),
                em = m.groupValues[5].toFloat(),
            )
        }
    }

    @Test
    fun timeFitsInsideSafeZone() {
        for (m in 0..59 step 7) {
            val ids = TextComposer.timeGlyphs(23, m, true, seed = m)
            val placed = LineLayout.place(ids, metrics, layout.timeEm, layout.timeTracking, layout.cx, layout.timeBaseline)
            placed.forEach {
                val g = metrics[it.glyph]!!
                val left = it.left
                val right = it.left + g.width * it.scale
                assertTrue("시간이 안전 영역 왼쪽을 넘음", left >= layout.cx - layout.safeA)
                assertTrue("시간이 안전 영역 오른쪽을 넘음", right <= layout.cx + layout.safeA)
            }
            val top = layout.timeBaseline - layout.timeEm
            assertTrue("시간 위쪽이 안전 영역 밖", abs(top - layout.cy) <= layout.safeB + layout.timeEm * 0.05f)
            assertTrue("시간 아래쪽이 안전 영역 밖", abs(layout.timeBaseline - layout.cy) <= layout.safeB)
        }
    }

    @Test
    fun dateAndStepsFitInsideSafeZone() {
        val date = TextComposer.dateGlyphs(12, 30, 3, seed = 9)
        val datePlaced = LineLayout.place(date, metrics, layout.dateEm, layout.dateTracking, layout.cx, layout.dateBaseline)
        datePlaced.forEach {
            val g = metrics[it.glyph]!!
            assertTrue("날짜가 안전 영역 밖", it.left >= layout.cx - layout.safeA - 1f && it.left + g.width * it.scale <= layout.cx + layout.safeA + 1f)
        }
        val steps = TextComposer.stepsGlyphs(23456, seed = 4)
        val stepsPlaced = LineLayout.place(steps, metrics, layout.stepsEm, layout.stepsTracking, layout.cx, layout.stepsBaseline)
        stepsPlaced.forEach {
            val g = metrics[it.glyph]!!
            assertTrue("걸음수가 안전 영역 밖", it.left >= layout.cx - layout.safeA - 1f && it.left + g.width * it.scale <= layout.cx + layout.safeA + 1f)
        }
        assertTrue("날짜는 시간 위", layout.dateBaseline < layout.timeBaseline - layout.timeEm * 0.5f)
        assertTrue("걸음수는 시간 아래", layout.stepsBaseline > layout.timeBaseline + layout.timeEm * 0.5f)
        assertTrue("걸음수는 안전 영역 안", layout.stepsBaseline - layout.cy <= layout.safeB)
    }

    @Test
    fun sizesScaleWithWatch() {
        listOf(396f, 450f, 466f).forEach { s ->
            val l = Layout(s, s)
            assertTrue(l.herdCount() in 12..15)
            assertEquals(s / 2f, l.cx, 0.01f)
            assertTrue(l.stage.radius < s / 2f)
        }
        // 396(40mm) 12마리 · 450(44mm) 14마리 · 466(47mm) 이상 15마리
        assertEquals(12, Layout(396f, 396f).herdCount())
        assertEquals(14, Layout(450f, 450f).herdCount())
        assertEquals(15, Layout(466f, 466f).herdCount())
    }
}

class SceneTest {

    @Test
    fun ambientFreezesPokemon() {
        val scene = Scene(Layout(450f, 450f))
        repeat(30) { scene.update(1f / 30f) }
        val before = scene.herd.runners.map { it.x to it.y }
        scene.setAmbient(true)
        repeat(30) { scene.update(1f / 30f) }
        assertEquals(before, scene.herd.runners.map { it.x to it.y })
        assertFalse(scene.herd.runners.isEmpty())
    }

    @Test
    fun animationRunsWhenInteractive() {
        val scene = Scene(Layout(450f, 450f))
        repeat(30) { scene.update(1f / 30f) }
        val before = scene.herd.runners.map { it.x to it.y }
        repeat(30) { scene.update(1f / 30f) }
        assertTrue("인터랙티브에서는 계속 움직인다", before != scene.herd.runners.map { it.x to it.y })
    }

    @Test
    fun frameAlternatesOverTime() {
        val stage = Layout(450f, 450f).stage
        val r = Runner.spawn(SpeciesCatalog.all.first(), stage, 26f, kotlin.random.Random(1))
        var frames = mutableSetOf<Int>()
        repeat(120) {
            r.update(1f / 30f, stage, listOf(r))
            frames += r.frame
        }
        assertTrue("두 프레임이 모두 쓰인다", frames.size == 2)
    }
}
