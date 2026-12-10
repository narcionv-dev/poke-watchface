package com.kkabi.pokewatchface.preview

import com.kkabi.pokewatchface.core.Layout
import com.kkabi.pokewatchface.core.Scene
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.imageio.ImageIO

/**
 * 실제 워치페이스 엔진으로 미리보기 PNG를 만든다.
 *
 *   ./gradlew :preview:run --args="/path/to/poke-watchface"
 *
 * 결과: preview-out/face-interactive.png, face-ambient.png, poke-watchface-preview.png
 */
fun main(args: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    val root = File(args.firstOrNull() ?: "../").canonicalFile
    val assets = PreviewCanvas.load(root)
    val out = File(root, "preview-out").apply { mkdirs() }

    val layout = Layout(450f, 450f)
    val scene = Scene(layout, seed = 20261210L)
    scene.warmUp(9.8f)

    val zdt = ZonedDateTime.of(2026, 12, 10, 12, 35, 0, 0, ZoneId.of("Asia/Seoul"))
    val interactive = PreviewCanvas.renderFace(assets, layout, scene, zdt, steps = 4520, ambient = false)
    val ambient = PreviewCanvas.renderFace(assets, layout, scene, zdt, steps = 4520, ambient = true)

    ImageIO.write(interactive, "png", File(out, "face-interactive.png"))
    ImageIO.write(ambient, "png", File(out, "face-ambient.png"))
    val sheet = PreviewCanvas.compose(interactive, ambient)
    ImageIO.write(sheet, "png", File(out, "poke-watchface-preview.png"))

    // 반복 숫자 검수용
    listOf(11 to 11, 22 to 22, 12 to 12, 10 to 10).forEachIndexed { i, (h, m) ->
        val t = ZonedDateTime.of(2026, 12, 10, h, m, 0, 0, ZoneId.of("Asia/Seoul"))
        val img = PreviewCanvas.renderFace(assets, layout, scene, t, steps = 4520 + i * 111, ambient = false)
        ImageIO.write(img, "png", File(out, "repeat-$h$m.png"))
    }

    // 396x396 (갤럭시워치5 40mm)에서도 배치가 무너지지 않는지 확인
    val small = Layout(396f, 396f)
    val smallScene = Scene(small, seed = 77L)
    smallScene.warmUp(8.2f)
    ImageIO.write(
        PreviewCanvas.renderFace(assets, small, smallScene, zdt, steps = 4520, ambient = false),
        "png",
        File(out, "face-396.png"),
    )

    println("layout: dateEm=${layout.dateEm} timeEm=${layout.timeEm} stepsEm=${layout.stepsEm}")
    println("date ids=" + com.kkabi.pokewatchface.core.TextComposer.dateGlyphs(12, 10, 3, 344 * 17))
    println("preview written: ${out.absolutePath}")
    println("canvas 450: ${interactive.width}x${interactive.height}, sheet: ${sheet.width}x${sheet.height}")
    println("herd: ${scene.herd.summary()}")
}
