package elpollo.cats

import elpollo.cats.paint.CatPainter
import elpollo.cats.paint.Look
import elpollo.cats.paint.Outcome
import elpollo.cats.paint.Scene
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Crta sve scene u build/renders, u obje teme, 1x i 2x. */
class RenderTest {
    private val out = File(System.getProperty("renders")).apply { mkdirs() }

    private fun render(scene: Scene, width: Int, height: Int, scale: Int, dark: Boolean, time: Double): BufferedImage {
        val image = BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = if (dark) Color(0x2b2d30) else Color(0xf3f4f7)
        g.fillRect(0, 0, image.width, image.height)
        val empty = image.getRGB(0, 0)
        g.scale(scale.toDouble(), scale.toDouble())
        CatPainter.paint(g, width, height, scene, time, Look(dark = dark))
        g.dispose()
        val painted = (0 until image.width).any { x -> (0 until image.height).any { y -> image.getRGB(x, y) != empty } }
        assertTrue(painted, "Prazna slika: $scene")
        return image
    }

    private fun sheet(name: String, scenes: List<Scene>, width: Int, height: Int, time: Double = 7.44) {
        for (scale in 1..2) for (dark in listOf(true, false)) {
            val gap = 6 * scale
            val rows = scenes.map { render(it, width, height, scale, dark, time) }
            val sheet = BufferedImage(width * scale, rows.sumOf { it.height + gap }, BufferedImage.TYPE_INT_RGB)
            val g = sheet.createGraphics()
            rows.forEachIndexed { i, row -> g.drawImage(row, 0, i * (row.height + gap), null) }
            g.dispose()
            ImageIO.write(sheet, "png", File(out, "$name-${if (dark) "dark" else "light"}-${scale}x.png"))
        }
    }

    private val bars = listOf(0.0, .5, .62, 1.0, null).map { Scene.Main(it) } +
        listOf(0.0, .5, .62, 1.0, null).map { Scene.Build(it) } + Scene.Build(.8, Outcome.BAD) +
        Scene.Indexing +
        listOf(0.0, .5, .62, 1.0, null).map { Scene.Sync(it) } + Scene.Sync(.8, Outcome.BAD)

    @Test fun bars() = sheet("bars", bars, 388, 31)
    @Test fun barsInIdeSize() = sheet("bars-ide", bars, 240, 24)
    @Test fun thinBars() = sheet("bars-thin", bars, 170, 12)

    @Test fun widget() = sheet(
        "widget",
        listOf(
            Scene.Tests(0, 0, 10, 9.0, true),
            Scene.Tests(4, 2, 10, .3, true),
            Scene.Tests(4, 3, 10, .4, false),
            Scene.Tests(10, 0, 10, 9.0, true, Outcome.OK),
            Scene.Tests(7, 3, 10, 9.0, false, Outcome.BAD),
            Scene.Run(.3), Scene.Run(.8), Scene.Run(2.0),
            Scene.Push(1.5), Scene.Push(3.0, Outcome.OK), Scene.Push(3.0, Outcome.BAD),
            Scene.Pull(1.5), Scene.Pull(3.0, Outcome.OK), Scene.Pull(3.0, Outcome.BAD),
            Scene.Sleep(), Scene.Sleep(.2), Scene.LongBuild,
        ),
        190, 31,
    )

    /** Isti kadar kao preview: t = 7.44, napredak 62%. */
    @Test fun matchesPreview() = sheet(
        "compare",
        listOf(Scene.Main(.62), Scene.Build(.62), Scene.Sync(.62), Scene.Main(1.0), Scene.Build(1.0), Scene.Sync(1.0), Scene.Build(.8, Outcome.BAD), Scene.Sync(.8, Outcome.BAD)),
        388, 31,
    )

    @Test fun neverThrowsOnOddSizes() {
        for (scene in bars) for ((w, h) in listOf(1 to 1, 10 to 24, 60 to 8, 2000 to 24, 100 to 200)) {
            for (time in listOf(0.0, 1.0, 1e6)) {
                val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                val g = image.createGraphics()
                CatPainter.paint(g, w, h, scene, time, Look())
                g.dispose()
            }
        }
    }
}
