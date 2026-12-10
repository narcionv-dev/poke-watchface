package com.kkabi.pokewatchface

import com.kkabi.pokewatchface.core.GlyphMetrics
import com.kkabi.pokewatchface.core.Herd
import com.kkabi.pokewatchface.core.Layout
import com.kkabi.pokewatchface.core.LineLayout
import com.kkabi.pokewatchface.core.Runner
import com.kkabi.pokewatchface.core.RunnerState
import com.kkabi.pokewatchface.core.SpeciesCatalog
import com.kkabi.pokewatchface.core.SpriteCache
import com.kkabi.pokewatchface.core.SlotBands
import com.kkabi.pokewatchface.core.TextComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 마릿수를 늘려도(12·14·15) 구역·안전 영역·겹침 규칙이 그대로 지켜지는지. */
class HerdCountTest {

    private val watches = listOf(396f, 450f, 466f)

    @Test
    fun everyWatchSizeSpawnsItsCountAndStaysOnStage() {
        watches.forEach { side ->
            val layout = Layout(side, side)
            val herd = Herd(layout.stage, layout.herdCount(), 5L, layout.spriteHalf, layout.spriteScale)
            assertEquals("${side}px 마릿수", layout.herdCount(), herd.runners.size)
            val dt = 1f / 30f
            repeat(30 * 20) {
                herd.update(dt)
                herd.runners.forEach { r ->
                    assertTrue(
                        "${side}px 안전 영역 침범 ${r.species.id}",
                        layout.stage.safeMetric(r.x, r.y, 0f) >= 1f,
                    )
                    assertTrue("${side}px 원형 무대 이탈 ${r.species.id}", layout.stage.insideCircle(r.x, r.y, 0f))
                }
            }
        }
    }

    @Test
    fun fifteenStayApartOnTheBiggestWatch() {
        val layout = Layout(466f, 466f)
        val herd = Herd(layout.stage, layout.herdCount(), 21L, layout.spriteHalf, layout.spriteScale)
        val dt = 1f / 30f
        var frames = 0
        var tightFrames = 0
        var nnSum = 0.0
        var nnCount = 0
        repeat(30 * 40) {
            herd.update(dt)
            val running = herd.runners.filter { it.state == RunnerState.RUNNING }
            if (running.size < herd.targetCount - 1) return@repeat
            frames++
            var tight = false
            running.forEachIndexed { i, a ->
                var nn = Float.MAX_VALUE
                for (j in running.indices) {
                    if (i == j) continue
                    val d = kotlin.math.hypot(a.x - running[j].x, a.y - running[j].y)
                    if (d < nn) nn = d
                    if (j > i && d < layout.spriteHalf) tight = true
                }
                nnSum += nn
                nnCount++
            }
            if (tight) tightFrames++
        }
        assertTrue(
            "몸이 겹치는 프레임이 너무 많다: ${tightFrames * 100 / frames}%",
            tightFrames * 100 <= frames * 5,
        )
        val nnAvg = nnSum / nnCount
        assertTrue(
            "이웃과 너무 붙어 지낸다: 평균 ${nnAvg}px (몸 반지름 ${layout.spriteHalf})",
            nnAvg > layout.spriteHalf * 1.4f,
        )
        assertEquals("무리가 15마리로 유지", 15, herd.runners.size)
    }

    @Test
    fun rosterVersionChangesWhenTheHerdChanges() {
        val layout = Layout(450f, 450f)
        val herd = Herd(layout.stage, layout.herdCount(), 3L, layout.spriteHalf, layout.spriteScale)
        val before = herd.rosterVersion
        val live = herd.liveSpeciesIds.toSet()
        assertEquals("무대 위 14종이 모두 캐시 대상", 14, live.size)
        herd.startTransition()
        assertTrue("교체가 시작되면 캐시 대상이 바뀐다", herd.rosterVersion > before)
        herd.liveSpeciesIds.forEach { assertNotNull("알 수 없는 종: $it", SpeciesCatalog.byId(it)) }
        assertTrue("새로 들어올 종도 미리 읽도록 목록에 포함", herd.liveSpeciesIds.size >= herd.runners.size)
    }
}

/** 부딫히면 서로 반대 방향으로 튕기고 살짝 뛴다. */
class CollisionTest {

    private val layout = Layout(450f, 450f)

    private fun runner(id: String, x: Float, y: Float, vx: Float, vy: Float, seed: Long): Runner {
        val species = SpeciesCatalog.byId(id)!!
        val r = Runner.spawn(
            species, layout.stage, layout.spriteHalf, kotlin.random.Random(seed),
            entering = false, at = x to y,
        )
        r.x = x
        r.y = y
        r.vx = vx
        r.vy = vy
        // 목표는 진행 방향과 수직으로 — 충돌 반발만 남겨 놓고 관찰한다
        r.targetX = x
        r.targetY = y + (if (y < layout.cy) 1f else -1f) * 60f
        r.targetTimer = 8f
        return r
    }

    @Test
    fun headsOnCollisionBouncesApartAndHops() {
        val a = this.runner("pikachu", 210f, 350f, 90f, 0f, 1)
        val b = this.runner("eevee", 232f, 350f, -90f, 0f, 2)
        assertEquals("a가 먼저 만들어져 반발을 한 번만 적용한다", true, a.seq < b.seq)
        val all = listOf(a, b)
        val dt = 1f / 30f
        repeat(3) {
            a.update(dt, layout.stage, all)
            b.update(dt, layout.stage, all)
        }
        assertTrue("왼쪽 아이는 왼쪽으로 튕긴다 (${a.vx})", a.vx < 0f)
        assertTrue("오른쪽 아이는 오른쪽으로 튕긴다 (${b.vx})", b.vx > 0f)
        assertTrue("두 아이 모두 부딫힘을 기록", a.collisions >= 1 && b.collisions >= 1)
        assertTrue("부딫힌 아이가 뛰어오른다 (hop=${a.hop}, timer=${a.hopTimer})", a.hop < 0f && a.hopTimer > 0f)
        assertTrue("상대도 함께 뛴다", b.hop < 0f && b.hopTimer > 0f)
    }

    @Test
    fun hopLandsAgain() {
        val a = this.runner("pikachu", 210f, 350f, 90f, 0f, 3)
        val b = this.runner("eevee", 232f, 350f, -90f, 0f, 4)
        val all = listOf(a, b)
        val dt = 1f / 30f
        a.update(dt, layout.stage, all)
        b.update(dt, layout.stage, all)
        repeat(20) {
            a.update(dt, layout.stage, all)
            b.update(dt, layout.stage, all)
        }
        assertEquals("홉은 잠깐 떴다 내려온다", 0f, a.hop, 0.001f)
        assertEquals(0f, a.hopTimer, 0.001f)
    }

    @Test
    fun walkingApartDoesNotBounce() {
        val a = this.runner("pikachu", 210f, 350f, -60f, 0f, 5)
        val b = this.runner("eevee", 232f, 350f, 60f, 0f, 6)
        val all = listOf(a, b)
        val dt = 1f / 30f
        repeat(3) {
            a.update(dt, layout.stage, all)
            b.update(dt, layout.stage, all)
        }
        assertEquals("멀어지는 중에는 튕기지 않는다", 0, a.collisions + b.collisions)
    }
}

/** 스프라이트 온디맨드 로드 + LRU + 해제. */
class SpriteCacheTest {

    @Test
    fun loadsOnDemandOnlyOnce() {
        var loads = 0
        val cache = SpriteCache(maxEntries = 8, loader = { key -> loads++; "img:$key" })
        assertEquals(0, loads)
        assertEquals("img:pikachu_0", cache.get("pikachu_0"))
        assertEquals("img:pikachu_0", cache.get("pikachu_0"))
        assertEquals("같은 장은 한 번만 읽는다", 1, loads)
        assertEquals(1, cache.size)
        assertNull("없는 스프라이트는 null", SpriteCache<Int>(4, loader = { null }).get("none_0"))
    }

    @Test
    fun releasesSpeciesThatLeftTheStage() {
        val released = mutableListOf<String>()
        val cache = SpriteCache(
            maxEntries = 16,
            loader = { key -> key },
            releaser = { released += it },
        )
        cache.get("pikachu_0")
        cache.get("pikachu_1")
        cache.get("eevee_0")
        cache.retainIfChanged(1, setOf("pikachu"))
        assertEquals("무대에서 빠진 종만 해제", listOf("eevee_0"), released)
        assertEquals(2, cache.size)
        // 같은 버전에서는 다시 훑지 않는다
        cache.get("eevee_1")
        cache.retainIfChanged(1, setOf("pikachu"))
        assertEquals("버전이 같으면 해제 없음", 1, released.size)
        cache.retainIfChanged(2, setOf("pikachu"))
        assertEquals("구성이 바뀌면 새로 빠진 종을 해제", 2, released.size)
    }

    @Test
    fun keepsWithinTheLimit() {
        val released = mutableListOf<String>()
        val cache = SpriteCache(maxEntries = 4, loader = { key -> key }, releaser = { released += it })
        (0 until 10).forEach { cache.get("s${it}_0") }
        assertEquals("상한을 넘지 않는다", 4, cache.size)
        assertEquals("그리는 도중에는 해제하지 않는다", 0, released.size)
        cache.releaseEvicted()
        assertEquals("가장 오래 안 쓴 것부터 버린다", 6, released.size)
        assertEquals("밀려난 것을 전부 해제한다", listOf("s0_0", "s1_0", "s2_0", "s3_0", "s4_0", "s5_0"), released)
        // 한 번 비우면 다시 부를 때 아무 일도 없다
        cache.releaseEvicted()
        assertEquals(6, released.size)
        assertEquals("남은 4장은 그대로", 4, cache.size)
    }

    @Test
    fun evictedSpriteSurvivesUntilTheFrameEnds() {
        // 밀려난 장도 다음 프레임이 시작될 때까지는 살아 있어야 한다 (그 프레임에서 그려질 수 있음)
        val released = mutableListOf<String>()
        val cache = SpriteCache(maxEntries = 1, loader = { key -> key }, releaser = { released += it })
        val first = cache.get("pikachu_0")
        cache.get("eevee_0")
        assertEquals("이미 그린 장은 아직 살아 있다", 0, released.size)
        assertEquals("pikachu_0", first)
        cache.releaseEvicted()
        assertEquals(listOf("pikachu_0"), released)
    }

    @Test
    fun releaseAllEmptiesTheCache() {
        val released = mutableListOf<String>()
        val cache = SpriteCache(maxEntries = 8, loader = { key -> key }, releaser = { released += it })
        cache.get("a_0")
        cache.get("b_0")
        cache.releaseAll()
        assertEquals(2, released.size)
        assertEquals(0, cache.size)
    }
}

/** 날씨·배터리 표시용 글자 조판과 컴플리케이션 텍스트 파싱. */
class WeatherBatteryTest {

    @Test
    fun parsesTemperatureFromComplicationText() {
        assertEquals(8, TextComposer.parseTemperature("8°"))
        assertEquals(-3, TextComposer.parseTemperature("-3°C"))
        assertEquals(23, TextComposer.parseTemperature("맑음 23°"))
        assertEquals(0, TextComposer.parseTemperature("0°"))
        assertNull(TextComposer.parseTemperature("맑음"))
        assertNull(TextComposer.parseTemperature(""))
        assertNull(TextComposer.parseTemperature(null))
    }

    @Test
    fun weatherGlyphsCarryDigitsAndDegree() {
        val warm = TextComposer.weatherGlyphs(8, seed = 3)
        assertEquals("8° → 숫자 + 도", 2, warm.size)
        assertTrue(warm[0].startsWith("d8_"))
        assertTrue(warm[1].startsWith("deg_"))

        val cold = TextComposer.weatherGlyphs(-3, seed = 3)
        assertEquals("-3° → 영하 + 숫자 + 도", 3, cold.size)
        assertTrue(cold[0].startsWith("minus_"))
        assertTrue(cold[1].startsWith("d3_"))
        assertTrue(cold[2].startsWith("deg_"))
    }

    @Test
    fun batteryGlyphsEndWithPercent() {
        val ids = TextComposer.batteryGlyphs(85, seed = 2)
        assertEquals(3, ids.size)
        assertTrue(ids[0].startsWith("d8_"))
        assertTrue(ids[1].startsWith("d5_"))
        assertTrue(ids[2].startsWith("pct_"))
        assertEquals("100%는 네 글자", 4, TextComposer.batteryGlyphs(100, seed = 2).size)
        assertEquals("0%는 두 글자", 2, TextComposer.batteryGlyphs(0, seed = 2).size)
        assertTrue("범위를 벗어난 값은 잘라 쓴다", TextComposer.batteryGlyphs(230, seed = 1).size == 4)
    }

    @Test
    fun statusLineCombinesWeatherAndBattery() {
        val both = TextComposer.statusGlyphs(8, 85, seed = 1)
        assertTrue("사이에 빈칸", both.contains("space"))
        assertEquals(2 + 1 + 3, both.size)
        assertEquals("날씨만 있어도 된다", 2, TextComposer.statusGlyphs(8, null, seed = 1).size)
        assertEquals("배터리만 있어도 된다", 3, TextComposer.statusGlyphs(null, 85, seed = 1).size)
        assertTrue("둘 다 없으면 빈 줄", TextComposer.statusGlyphs(null, null, seed = 1).isEmpty())
    }

    @Test
    fun glyphsForTheNewSignsExist() {
        val dir = File("../tools/assets-src/glyphs")
        listOf("pct_v0", "pct_v1", "deg_v0", "deg_v1", "minus_v0", "minus_v1").forEach {
            val f = File(dir, "$it.png")
            assertTrue("기호 글리프 없음: $it", f.isFile && f.length() > 0)
        }
    }
}

/** 날씨·배터리 줄이 시간과 걸음수 사이에 겹치지 않고 들어가는지. */
class StatusRowLayoutTest {

    private val layout = Layout(450f, 450f)
    private val metrics = loadMetrics(File("../tools/assets-src/glyphs.json"))

    private fun loadMetrics(file: File): Map<String, GlyphMetrics> {
        val re = Regex("\"([^\"]+)\": \\{\\s*\"w\": (\\d+),\\s*\"h\": (\\d+),\\s*\"baseline\": (\\d+),\\s*\"em\": (\\d+)")
        return re.findAll(file.readText()).associate { m ->
            m.groupValues[1] to GlyphMetrics(
                width = m.groupValues[2].toFloat(),
                baseline = m.groupValues[4].toFloat(),
                em = m.groupValues[5].toFloat(),
            )
        }
    }

    @Test
    fun statusRowSitsBetweenTimeAndSteps() {
        assertTrue(
            "날씨·배터리 줄은 시간 아래",
            layout.statusBaseline > layout.timeBaseline + layout.timeEm * 0.45f,
        )
        assertTrue(
            "날씨·배터리 줄은 걸음수 위",
            layout.statusBaseline < layout.stepsBaseline - layout.stepsEm,
        )
        assertTrue("날씨·배터리 줄은 안전 영역 안", layout.statusBaseline - layout.cy <= layout.safeB)
    }

    @Test
    fun worstCaseStatusFitsInsideSafeWidth() {
        // 영하 2자리(-23°) + 배터리 100% 가 가장 넓다
        val ids = TextComposer.statusGlyphs(-23, 100, seed = 5)
        val placed = LineLayout.place(
            ids, metrics, layout.statusEm, layout.statusTracking, layout.cx, layout.statusBaseline,
        )
        placed.forEach {
            val g = metrics[it.glyph]!!
            assertTrue(
                "날씨·배터리 줄이 안전 영역 밖: ${it.glyph}",
                it.left >= layout.cx - layout.safeA - 1f &&
                    it.left + g.width * it.scale <= layout.cx + layout.safeA + 1f,
            )
        }
    }

    @Test
    fun starterSlotsUseNormalizedCoordinates() {
        // Wear OS의 ComplicationSlotBounds는 0~1 단위 사각형이다 — 픽셀을 넣으면 잘려서 꾸미기에서 누를 수 없다
        listOf("steps" to SlotBands.steps, "weather" to SlotBands.weather).forEach { (name, b) ->
            assertTrue("$name 슬롯은 0~1 안: $b", b.left >= 0f && b.top >= 0f && b.right <= 1f && b.bottom <= 1f)
            assertTrue("$name 슬롯에 손가락이 닿을 면적: $b", b.right - b.left > 0.2f && b.bottom - b.top > 0.02f)
        }
    }

    @Test
    fun slotsCoverTheLinesTheyBelongTo() {
        val l = Layout(450f, 450f)
        val w = SlotBands.weather
        assertTrue(
            "날씨 슬롯이 날씨·배터리 줄을 덮는다",
            w.top * l.side <= l.statusBaseline - l.statusEm && w.bottom * l.side >= l.statusBaseline,
        )
        val s = SlotBands.steps
        assertTrue(
            "걸음수 슬롯이 걸음수 줄을 덮는다",
            s.top * l.side <= l.stepsBaseline - l.stepsEm * 0.8f && s.bottom * l.side >= l.stepsBaseline,
        )
        assertTrue("두 슬롯은 겹치지 않는다", s.top >= w.bottom)
    }

    @Test
    fun weatherSlotMatchesWhereTheTextIsDrawn() {
        val box = layout.weatherBox
        assertTrue("슬롯이 날씨 글자 근처", box.left < layout.cx && box.right > layout.cx)
        assertTrue("슬롯이 화면 안", box.top > 0f && box.bottom < layout.side)
    }
}

/**
 * 요일 글리프의 획 배치 — '목·월·일'이 뭉개지거나 빠진 자모 없이 그려졌는지 픽셀로 확인한다.
 * (손글씨 변형마다 기울기가 조금씩 달라도 통과하도록 넉넉히 잡았다)
 */
class WeekdayShapeTest {

    private fun inkRuns(name: String, yFrom: Int, yTo: Int): Triple<Int, Int, Int> {
        val img = Png.read(File("../tools/assets-src/glyphs/$name.png"))
        var widest = 0
        var minX = img.width
        var maxX = 0
        var y = yFrom
        while (y < minOf(yTo, img.height)) {
            var run = 0
            for (x in 0 until img.width) {
                if (img.alpha(x, y) > 40) {
                    run++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (run > widest) widest = run
                } else {
                    run = 0
                }
            }
            y++
        }
        return Triple(widest, minX, maxX)
    }

    private fun variants(ch: String) = (0 until 3).map { "${ch}_v$it" }

    /** 목: ㅁ 아래 ㅗ 가로획이 가운데에 넓게 있어야 한다 (예전에는 ㅁ·ㄱ 이 위에 나란히 있었다). */
    @Test
    fun mokHasWideVowelBarInTheMiddle() {
        variants("목").forEach { name ->
            val img = Png.read(File("../tools/assets-src/glyphs/$name.png"))
            val (widest, _, _) = inkRuns(name, (img.height * 0.44).toInt(), (img.height * 0.56).toInt())
            assertTrue("$name: ㅗ 가로획이 없다 (가장 긴 획 $widest / 폭 ${img.width})", widest > img.width * 0.6f)
        }
    }

    /** 월: ㅜ 가로획이 가운데에 넓게 있어야 한다 (예전에는 ㅜ 없이 '얼'처럼 보였다). */
    @Test
    fun wolHasWideUBar() {
        variants("월").forEach { name ->
            val img = Png.read(File("../tools/assets-src/glyphs/$name.png"))
            val (widest, _, _) = inkRuns(name, (img.height * 0.38).toInt(), (img.height * 0.52).toInt())
            assertTrue("$name: ㅜ 가로획이 없다 (가장 긴 획 $widest / 폭 ${img.width})", widest > img.width * 0.6f)
        }
    }

    /** 일: 받침 ㄹ 이 ㅇ 아래에만 치우치지 않고 좌우로 고르게 놓여야 한다. */
    @Test
    fun ilHasCenteredBottomRieul() {
        variants("일").forEach { name ->
            val img = Png.read(File("../tools/assets-src/glyphs/$name.png"))
            val (widest, minX, maxX) = inkRuns(name, (img.height * 0.80).toInt(), img.height)
            assertTrue("$name: ㄹ 아래획이 짧다", widest > img.width * 0.55f)
            assertTrue("$name: ㄹ 이 왼쪽으로 치우쳤다 ($minX)", minX <= img.width * 0.30f)
            assertTrue("$name: ㄹ 이 오른쪽으로 모자란다 ($maxX)", maxX >= img.width * 0.70f)
        }
    }
}
