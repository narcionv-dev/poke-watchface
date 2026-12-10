package com.kkabi.pokewatchface.core

/** 크레파스 글리프 이름 규칙과 문장 조립. */
object Glyphs {
    const val DIGIT_VARIANTS = 4
    const val HANGUL_VARIANTS = 3

    val WEEKDAYS = listOf("월", "화", "수", "목", "금", "토", "일")

    fun digit(d: Int, variant: Int): String =
        "d${d.coerceIn(0, 9)}_v${((variant % DIGIT_VARIANTS) + DIGIT_VARIANTS) % DIGIT_VARIANTS}"

    fun hangul(ch: String, variant: Int): String =
        "${ch}_v${((variant % HANGUL_VARIANTS) + HANGUL_VARIANTS) % HANGUL_VARIANTS}"

    fun dot(variant: Int) = "dot_v${variant and 1}"
    fun comma(variant: Int) = "comma_v${variant and 1}"
    fun lparen(variant: Int) = "lparen_v${variant and 1}"
    fun rparen(variant: Int) = "rparen_v${variant and 1}"
    fun foot(variant: Int) = "foot_v${variant and 1}"

    /** 결정적이지만 매번 조금씩 달라 보이게 하는 해시. */
    fun hash(seed: Int, a: Int, b: Int): Int {
        var h = seed * 374761393 + a * 668265263 + b * 2147483647
        h = (h xor (h shr 13)) * 1274126177
        return (h xor (h shr 16)) and 0x7fffffff
    }
}

/**
 * 시간·날짜·걸음수를 크레파스 글리프 목록으로 만든다.
 *
 * 같은 숫자가 한 줄에 두 번 나와도(11:11, 22:22) 서로 다른 변형을 골라
 * 폰트 복붙처럼 보이지 않게 한다.
 */
object TextComposer {
    /** @return 글리프 이름 목록 (예: ["d1_v0","d1_v2","colon_v1",...]) */
    fun timeGlyphs(hour: Int, minute: Int, is24h: Boolean, seed: Int): List<String> {
        val hh = if (is24h) hour else {
            val h12 = hour % 12
            if (h12 == 0) 12 else h12
        }
        val hText = if (is24h) twoDigits(hh) else hh.toString()
        val digits = hText.map { it - '0' } + listOf(minute / 10, minute % 10)
        val variants = pickVariants(digits.map { it }, seed)
        val out = mutableListOf<String>()
        for (i in hText.indices) out += Glyphs.digit(digits[i], variants[i])
        out += "colon_v" + (Glyphs.hash(seed, 9, 3) and 1)
        out += Glyphs.digit(digits[digits.size - 2], variants[digits.size - 2])
        out += Glyphs.digit(digits[digits.size - 1], variants[digits.size - 1])
        return out
    }

    /** 같은 숫자는 반드시 다른 변형을 쓰게 배정한다. */
    fun pickVariants(digits: List<Int>, seed: Int): IntArray {
        val used = HashMap<Int, MutableList<Int>>()
        val out = IntArray(digits.size)
        digits.forEachIndexed { slot, d ->
            var v = Glyphs.hash(seed, slot, d) % Glyphs.DIGIT_VARIANTS
            val seen = used.getOrPut(d) { mutableListOf() }
            var guard = 0
            while (v in seen && guard < Glyphs.DIGIT_VARIANTS) {
                v = (v + 1) % Glyphs.DIGIT_VARIANTS
                guard++
            }
            seen += v
            out[slot] = v
        }
        return out
    }

    /** 날짜: 12.10 (목) */
    fun dateGlyphs(month: Int, day: Int, weekdayIndex0: Int, seed: Int): List<String> {
        val digits = month.toString().map { it - '0' } + listOf(-1) + twoDigits(day).map { it - '0' }
        val real = digits.filter { it >= 0 }
        val variants = pickVariants(real, seed)
        var vi = 0
        val out = mutableListOf<String>()
        digits.forEachIndexed { i, d ->
            when {
                d < 0 -> out += Glyphs.dot(seed + i)
                else -> out += Glyphs.digit(d, variants[vi++])
            }
        }
        out += "space"
        out += Glyphs.lparen(seed shr 3)
        out += Glyphs.hangul(Glyphs.WEEKDAYS[weekdayIndex0.coerceIn(0, 6)], Glyphs.hash(seed, 21, day))
        out += Glyphs.rparen(seed shr 5)
        return out
    }

    /** 걸음수: 👣 4,520 */    fun stepsGlyphs(steps: Int, seed: Int): List<String> {
        val text = formatSteps(steps)
        val digits = text.filter { it.isDigit() }.map { it - '0' }
        val variants = pickVariants(digits, seed)
        var vi = 0
        val out = mutableListOf(Glyphs.foot(seed shr 7))
        text.forEachIndexed { i, ch ->
            when {
                ch == ',' -> out += Glyphs.comma(seed + i)
                ch.isDigit() -> out += Glyphs.digit(ch - '0', variants[vi++])
            }
        }
        return out
    }

    /** 컴플리케이션 텍스트("4,520 걸음")에서 숫자만 뽑는다. */
    fun parseSteps(raw: CharSequence?): Int? {
        if (raw == null) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return digits.toString().toLongOrNull()?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
    }

    /**
     * 날씨 온도: `8°` · `-3°`.
     * 컴플리케이션 텍스트에서 숫자만 뽑아 크레파스 숫자 + 도(°) 기호로 조판한다.
     */
    fun weatherGlyphs(temp: Int, seed: Int): List<String> {
        val digits = kotlin.math.abs(temp).toString().map { it - '0' }
        val variants = pickVariants(digits, seed)
        val out = mutableListOf<String>()
        if (temp < 0) out += "minus_v" + (seed and 1)
        digits.forEachIndexed { i, d -> out += Glyphs.digit(d, variants[i]) }
        out += "deg_v" + ((seed shr 3) and 1)
        return out
    }

    /** 배터리 잔량: `85%` */
    fun batteryGlyphs(percent: Int, seed: Int): List<String> {
        val p = percent.coerceIn(0, 100)
        val digits = p.toString().map { it - '0' }
        val variants = pickVariants(digits, seed)
        val out = mutableListOf<String>()
        digits.forEachIndexed { i, d -> out += Glyphs.digit(d, variants[i]) }
        out += "pct_v" + ((seed shr 5) and 1)
        return out
    }

    /** 날씨·배터리를 한 줄로 — `8° 85%`. 둘 다 없으면 빈 목록. */
    fun statusGlyphs(weather: Int?, battery: Int?, seed: Int): List<String> {
        if (weather == null && battery == null) return emptyList()
        val out = mutableListOf<String>()
        if (weather != null) out += weatherGlyphs(weather, seed)
        if (weather != null && battery != null) out += "space"
        if (battery != null) out += batteryGlyphs(battery, seed + 13)
        return out
    }

    /** 컴플리케이션 텍스트("8°", "-3°C", "맑음 8°")에서 온도만 뽑는다. */
    fun parseTemperature(raw: CharSequence?): Int? {
        if (raw == null) return null
        val text = raw.toString()
        val m = TEMP_RE.find(text) ?: return null
        return m.groupValues[1].toIntOrNull()?.coerceIn(-99, 99)
    }

    /** 영하 기호까지 포함한 첫 정수 (예: "-3°" → -3, "8°C" → 8) */
    private val TEMP_RE = Regex("(-?\\d{1,2})")

    fun formatSteps(steps: Int): String {
        val s = steps.coerceAtLeast(0).toString()
        val sb = StringBuilder()
        s.forEachIndexed { i, c ->
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(c)
        }
        return sb.toString()
    }

    fun twoDigits(v: Int) = if (v < 10) "0$v" else v.toString().takeLast(2)
}
