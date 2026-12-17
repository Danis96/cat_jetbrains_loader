package elpollo.cats.paint

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.pow

enum class Cat(val file: String) { IRINA("irina"), HANI("hani") }

/** Glave iz PNG-a, smanjene na tačan broj fizičkih piksela i keširane. */
internal object Heads {
    private const val MAX_CACHED = 32
    private val originals = Cat.entries.associateWith { cat ->
        Heads::class.java.getResourceAsStream("/cats/${cat.file}.png").use {
            checkNotNull(ImageIO.read(checkNotNull(it) { "Nema slike ${cat.file}.png" }))
        }
    }
    private val cache = object : LinkedHashMap<Triple<Cat, Int, Boolean>, BufferedImage>(16, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Triple<Cat, Int, Boolean>, BufferedImage>) = size > MAX_CACHED
    }

    @Synchronized
    fun get(cat: Cat, pixels: Int, faded: Boolean): BufferedImage =
        cache.getOrPut(Triple(cat, pixels, faded)) {
            val small = shrink(originals.getValue(cat), pixels.coerceIn(1, 512))
            val lit = if (cat == Cat.IRINA) lift(small) else small
            if (faded) fade(lit) else lit
        }

    /** Prepolavlja u koracima, jer jedno veliko smanjenje daje nazubljenu sliku. */
    private fun shrink(source: BufferedImage, target: Int): BufferedImage {
        var image = source
        var size = source.width
        do {
            size = if (size > target) max(target, size / 2) else target
            val next = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE)
            val g = next.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.drawImage(image, 0, 0, size, size, null)
            g.dispose()
            image = next
        } while (size != target)
        return image
    }

    /** Irinina crna kapa i sjene nestaju na tamnoj traci: podiže sjene (gamma) i svjetlinu. */
    private fun lift(source: BufferedImage): BufferedImage {
        val out = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until source.height) for (x in 0 until source.width) out.setRGB(x, y, liftArgb(source.getRGB(x, y)))
        return out
    }

    private fun fade(source: BufferedImage): BufferedImage {
        val out = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until source.height) for (x in 0 until source.width) out.setRGB(x, y, fadeArgb(source.getRGB(x, y)))
        return out
    }
}

/** CSS `saturate(.35)`. */
internal fun fadeArgb(argb: Int): Int {
    val r = argb shr 16 and 255
    val g = argb shr 8 and 255
    val b = argb and 255
    val gray = .213 * r + .715 * g + .072 * b
    fun mix(c: Int) = (gray + (c - gray) * .35).toInt().coerceIn(0, 255)
    return (argb and (255 shl 24)) or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
}

/** Gamma .55 plus podizanje sjena: kapa iz skoro crne postaje čitljivo siva, boje ostaju. */
internal fun liftArgb(argb: Int): Int {
    fun f(c: Int) = (255 * (c / 255.0).pow(.55) * .88 + 22).toInt().coerceIn(0, 255)
    return (argb and (255 shl 24)) or (f(argb shr 16 and 255) shl 16) or (f(argb shr 8 and 255) shl 8) or f(argb and 255)
}
