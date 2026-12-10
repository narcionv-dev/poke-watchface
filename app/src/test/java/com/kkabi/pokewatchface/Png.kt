package com.kkabi.pokewatchface

import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.InflaterInputStream

/**
 * 테스트용 아주 작은 PNG 읽기 (8비트 RGBA, 인터레이스 없음).
 *
 * 안드로이드 단위 테스트에는 java.awt/imageio가 없어서 글리프 PNG를 직접 푼다.
 * tools/glyphs.py가 내보내는 형식(RGBA8)만 다루면 충분하다.
 */
object Png {
    class Image(val width: Int, val height: Int, private val rgba: IntArray) {
        /** (x, y)의 알파 0~255 */
        fun alpha(x: Int, y: Int): Int = (rgba[y * width + x] ushr 24) and 0xFF
    }

    fun read(file: File): Image {
        val bytes = file.readBytes()
        require(bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()) {
            "PNG가 아니다: ${file.name}"
        }
        var pos = 8
        var width = 0
        var height = 0
        var colorType = 6
        var bitDepth = 8
        val idat = java.io.ByteArrayOutputStream()
        pos = readChunks(bytes, pos) { type, data ->
            when (type) {
                "IHDR" -> {
                    width = beInt(data, 0)
                    height = beInt(data, 4)
                    bitDepth = data[8].toInt() and 0xFF
                    colorType = data[9].toInt() and 0xFF
                }
                "IDAT" -> idat.write(data)
            }
        }
        require(bitDepth == 8) { "8비트만 지원: ${file.name}" }
        val channels = when (colorType) {
            6 -> 4
            2 -> 3
            0 -> 1
            else -> error("지원하지 않는 PNG 형식($colorType): ${file.name}")
        }
        val raw = InflaterInputStream(ByteArrayInputStream(idat.toByteArray())).readBytes()
        val stride = width * channels
        val out = ByteArray(width * height * channels)
        var src = 0
        var prev = ByteArray(stride)
        for (y in 0 until height) {
            val filter = raw[src++].toInt() and 0xFF
            val line = ByteArray(stride)
            System.arraycopy(raw, src, line, 0, stride)
            src += stride
            for (i in 0 until stride) {
                val a = if (i >= channels) line[i - channels].toInt() and 0xFF else 0
                val b = prev[i].toInt() and 0xFF
                val c = if (i >= channels) prev[i - channels].toInt() and 0xFF else 0
                val x = line[i].toInt() and 0xFF
                val v = when (filter) {
                    0 -> x
                    1 -> x + a
                    2 -> x + b
                    3 -> x + (a + b) / 2
                    4 -> x + paeth(a, b, c)
                    else -> error("알 수 없는 PNG 필터 $filter")
                }
                line[i] = v.toByte()
            }
            System.arraycopy(line, 0, out, y * stride, stride)
            prev = line
        }
        // RGBA로 통일
        val rgba = IntArray(width * height)
        for (i in 0 until width * height) {
            val r: Int
            val g: Int
            val b: Int
            val a: Int
            when (channels) {
                4 -> {
                    r = out[i * 4].toInt() and 0xFF
                    g = out[i * 4 + 1].toInt() and 0xFF
                    b = out[i * 4 + 2].toInt() and 0xFF
                    a = out[i * 4 + 3].toInt() and 0xFF
                }
                3 -> {
                    r = out[i * 3].toInt() and 0xFF
                    g = out[i * 3 + 1].toInt() and 0xFF
                    b = out[i * 3 + 2].toInt() and 0xFF
                    a = 255
                }
                else -> {
                    r = out[i].toInt() and 0xFF
                    g = r
                    b = r
                    a = 255
                }
            }
            rgba[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Image(width, height, rgba)
    }

    private inline fun readChunks(bytes: ByteArray, start: Int, onChunk: (String, ByteArray) -> Unit): Int {
        var pos = start
        while (pos + 8 <= bytes.size) {
            val len = beInt(bytes, pos)
            val type = String(bytes, pos + 4, 4, Charsets.US_ASCII)
            val data = bytes.copyOfRange(pos + 8, (pos + 8 + len).coerceAtMost(bytes.size))
            onChunk(type, data)
            pos += 12 + len
            if (type == "IEND") break
        }
        return bytes.size
    }

    private fun beInt(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or (b[at + 3].toInt() and 0xFF)

    private fun paeth(a: Int, b: Int, c: Int): Int {
        val p = a + b - c
        val pa = kotlin.math.abs(p - a)
        val pb = kotlin.math.abs(p - b)
        val pc = kotlin.math.abs(p - c)
        return if (pa <= pb && pa <= pc) a else if (pb <= pc) b else c
    }
}
