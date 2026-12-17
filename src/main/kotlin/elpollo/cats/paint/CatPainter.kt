package elpollo.cats.paint

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crta jedan kadar loadera. Geometrija je iz design/src/longcat.template.html: scena je visoka 31 jedinicu
 * (viewBox `0 -4 W 31`), a širina W slijedi iz odnosa stranica. Nema zavisnosti od IDE-a.
 */
object CatPainter {
    /** Ispod ove visine (px) mačka se ne vidi. */
    const val MIN_HEIGHT = 8
    private const val THIN_HEIGHT = 15

    fun paint(g: Graphics2D, width: Int, height: Int, scene: Scene, time: Double, look: Look) {
        if (width <= 0 || height <= 0) return
        val thin = height < THIN_HEIGHT
        // Tanja verzija bez nogu: izrezana na tijelo i glavu (y 0..25).
        val top = if (thin) 0.0 else -4.0
        val scale = height / (if (thin) 25.0 else 31.0)
        val copy = g.create() as Graphics2D
        try {
            copy.clipRect(0, 0, width, height)
            copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            copy.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            copy.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            copy.scale(scale, scale)
            copy.translate(0.0, -top)
            Frame(copy, width / scale, time, look, thin).draw(scene)
        } finally {
            copy.dispose()
        }
    }
}

private class Coat(base: Int, patch: Int, dark: Int, belly: Int) {
    val base = Color(base)
    val patch = Color(patch)
    val dark = Color(dark)
    val belly = Color(belly)
}

private val COATS = mapOf(
    Cat.HANI to Coat(0x746a5b, 0xe08f3e, 0x4a4238, 0xfff6ea),
    Cat.IRINA to Coat(0x686774, 0x7a7987, 0x55545f, 0xf4efe9),
)
private val PINK = Color(0xe0708c)
private val YARN_LIGHT = Color(0xfbd3dc)
private val HEART = Color(0xe0607e)
private val FOOD = Color(0x9a5b2c)
private val KIBBLE = Color(0xc98245)
private val BOWL = Color(0x3f9c93)
private val BOWL_RIM = Color(0x7fcac2)

private const val FAIL_AT = .7
private const val WHOLE_HEAD = 25.0

private class Frame(
    private val g: Graphics2D,
    private val w: Double,
    private val t: Double,
    private val look: Look,
    private val thin: Boolean,
) {
    private var faded = false
    private val gait = t * look.speed * 1.6

    fun draw(scene: Scene) {
        g.color = if (look.dark) Color(0x43454a) else Color(0xd3d5db)
        g.fill(RoundRectangle2D.Double(2.0, 23.4, w - 4, 1.8, 1.8, 1.8))
        when (scene) {
            is Scene.Main -> main(scene.progress)
            is Scene.Build -> build(scene.progress, scene.outcome)
            Scene.Indexing -> indexing()
            is Scene.Sync -> sync(scene.progress, scene.outcome)
            is Scene.Tests -> tests(scene)
            is Scene.Run -> run(scene.age)
            is Scene.Push -> push(scene.age, scene.outcome)
            is Scene.Pull -> pull(scene.age, scene.outcome)
            is Scene.Sleep -> sleep(scene.waking)
            Scene.LongBuild -> longBuild()
        }
    }

    // ---- Scene v1 ----

    private fun main(progress: Double?) {
        when (look.mainCats) {
            Cats.IRINA -> return build(progress, Outcome.NONE)
            Cats.HANI -> return sync(progress, Outcome.NONE)
            Cats.BOTH -> Unit
        }
        if (progress == null) return mainEndless()
        val p = progress.coerceIn(0.0, 1.0)
        val k = min(1.0, w / 300)
        val done = p >= 1
        val x = 14 + p * (w - 14 - 38)
        val hx = x - (24 + p * 76 * k) - 32
        val bx = hx + 20 - (if (done) 3 else 0)
        bowl(w - 15, if (done) .5 else 1.0)
        body(Cat.HANI, hx - 20 - p * 60 * k, hx, still = done)
        ball(bx, 5.5)
        head(Cat.HANI, hx, still = done)
        body(Cat.IRINA, x - (24 + p * 76 * k), x, still = done)
        if (done) head(Cat.IRINA, x + 4, y = munch()) else head(Cat.IRINA, x)
        if (done) {
            heart(x - 12, 0.0, .8)
            heart(hx - 15, 1.0, .8)
        }
    }

    private fun mainEndless() {
        val stretch = sin(t * 2.2) * 6
        val li = min(34.0, w * .2) + stretch
        val lh = min(30.0, w * .16) - stretch
        val x = lap(li + lh + 80) { it + li + lh + 60 }
        val hx = x - li - 32
        bowl(x + 30 + sin(t * 2.2) * 4, 1.0)
        body(Cat.HANI, hx - lh, hx)
        ball(hx + 20, 5.5)
        head(Cat.HANI, hx)
        body(Cat.IRINA, x - li, x)
        head(Cat.IRINA, x)
    }

    private fun build(progress: Double?, outcome: Outcome) {
        if (progress == null && outcome == Outcome.NONE) return buildEndless()
        val p = if (outcome == Outcome.OK) 1.0 else (progress ?: FAIL_AT).coerceIn(0.0, 1.0)
        val failed = outcome == Outcome.BAD
        val done = !failed && p >= 1
        val x = 24 + (if (failed) FAIL_AT else p) * (w - 24 - 38)
        bowl(w - 15, if (failed) 0.0 else if (done) .5 else 1.0)
        faded = failed
        body(Cat.IRINA, 9.0, x, still = done, flat = failed)
        when {
            failed -> head(Cat.IRINA, x + 6, rotation = 72.0, y = 1.0)
            done -> head(Cat.IRINA, x + 4, y = munch())
            else -> head(Cat.IRINA, x)
        }
        faded = false
        if (done) {
            heart(x - 14, 0.0, 1.0)
            heart(x - 24, 4.0, .6)
        }
    }

    /** Postotak nije poznat: Irina trči kratkog tijela ka zdjelici koja joj bježi. */
    private fun buildEndless() {
        val l = 36 + sin(t * 2.2) * 8
        val x = lap(110.0) { it - 5 }
        bowl(x + 30 + sin(t * 2.2) * 5, 1.0)
        body(Cat.IRINA, x - l, x)
        head(Cat.IRINA, x)
    }

    private fun indexing() {
        val l = 34 + sin(t * 2.2) * 10
        val x = lap(110.0) { it - 5 }
        val bx = x + 26 + sin(t * 2.2) * 5
        yarn(max(2.0, bx - 16), bx)
        body(Cat.HANI, x - l, x)
        ball(bx, 6.0, 18 - abs(sin(t * 4)) * 4)
        head(Cat.HANI, x)
    }

    private fun sync(progress: Double?, outcome: Outcome) {
        // Bez postotka se klupko odmotava iznova, u krug.
        val p = when {
            outcome == Outcome.OK -> 1.0
            progress != null -> progress.coerceIn(0.0, 1.0)
            outcome == Outcome.BAD -> FAIL_AT
            else -> t * look.speed * 11 / (w + 110) % 1.0
        }
        val endless = progress == null && outcome == Outcome.NONE
        val failed = outcome == Outcome.BAD
        val done = !failed && !endless && p >= 1
        val q = if (failed) FAIL_AT else p
        val r = 8 - q * 3.5
        val bx = if (endless) q * (w + 60) else 34 + q * (w - 34 - 12)
        val x = bx - (if (done) 16 else 21)
        yarn(2.0, bx)
        body(Cat.HANI, max(-30.0, x - 40), x, still = done, flat = failed)
        if (failed) {
            head(Cat.HANI, x + 4, rotation = 72.0, y = 1.0)
            for (i in 0 until 5) {
                val cx = x - 28 + i * 9
                val loop = Ellipse2D.Double(cx - (8 + i % 3), 17.0 - i % 2 * 2 - (6 + i % 2 * 2), 2.0 * (8 + i % 3), 2.0 * (6 + i % 2 * 2))
                stroke(AffineTransform.getRotateInstance(Math.toRadians(i * 37.0), cx, 17.0).createTransformedShape(loop), PINK, 1.6)
            }
            ball(bx + 10, r)
        } else {
            ball(bx, r)
            if (done) head(Cat.HANI, x, y = hop()) else head(Cat.HANI, x)
            if (done) heart(x - 17, 1.0, 1.0)
        }
    }

    // ---- Scene v2, za status bar ----

    /** Prošao test = granula upadne u zdjelicu, pao = odbije se i ostane na podu. */
    private fun tests(s: Scene.Tests) {
        val finished = s.passed + s.failed
        val bx = w - 40
        val p = when {
            s.outcome != Outcome.NONE -> 1.0
            s.total > 0 -> (finished.toDouble() / s.total).coerceIn(0.0, 1.0)
            else -> 1 - exp(-finished / 15.0)
        }
        val fill = when {
            s.passed == 0 -> 0.0
            s.total > 0 -> (s.passed.toDouble() / s.total).coerceIn(.15, 1.0)
            else -> (1 - exp(-s.passed / 10.0)).coerceAtLeast(.15)
        }
        val eating = s.outcome == Outcome.OK
        val x = 24 + p * (bx - 23 - 24)
        val flying = finished > 0 && s.sinceEvent < .6
        for (i in 0 until min(6, s.failed - (if (flying && !s.lastPassed) 1 else 0))) kibble(bx + 16 + i * 3.6, 22.2 - i % 2 * .6)
        bowl(bx, if (eating) fill * .6 else fill)
        if (flying) {
            val f = s.sinceEvent / .6
            if (s.lastPassed) kibble(bx, -5 + 20 * f * f)
            else if (f < .5) kibble(bx + 9, -5 + 20 * (f * 2).pow(2))
            else kibble(bx + 9 + 14 * (f - .5), 15 - 9 * sin((f - .5) * 2 * PI) * .6 + 7 * (f - .5) * 2)
        }
        val sad = s.outcome == Outcome.BAD
        body(Cat.IRINA, 9.0, x, still = s.outcome != Outcome.NONE)
        when {
            eating -> head(Cat.IRINA, x + 4, y = munch())
            sad -> head(Cat.IRINA, x, y = 3.0, rotation = 14.0)
            else -> head(Cat.IRINA, x)
        }
        if (eating) heart(x - 14, 0.0, 1.0)
    }

    /** Aplikacija je krenula: Hani se spusti, skoči i uhvati klupko. */
    private fun run(age: Double) {
        val bx = w - 22
        val from = 46.0
        val to = bx - 13
        val crouch = (age / .5).coerceIn(0.0, 1.0)
        val jump = ((age - .5) / .7).coerceIn(0.0, 1.0)
        val x = from + (to - from) * jump
        val up = sin(jump * PI) * 4
        val landed = jump >= 1
        val l = 34 - 8 * crouch * (1 - jump) + sin(jump * PI) * 16
        if (landed) yarn(bx - 30, bx)
        ball(bx, 6.0, if (landed) 18.0 else 18 - abs(sin(t * 4)) * 2)
        val tilt = if (jump > 0 && !landed) (jump - .5) * 24 else 0.0
        val before = g.transform
        g.translate(0.0, -up)
        g.rotate(Math.toRadians(tilt), x - l / 2, 16.0)
        val wiggle = if (jump <= 0) sin(t * 22) * crouch else 0.0
        body(Cat.HANI, x - l + wiggle, x, still = jump > 0)
        head(Cat.HANI, x, y = if (landed) hop() else 2 * crouch * (1 - jump))
        g.transform = before
        if (landed) heart(x - 17, 1.0, 1.0)
    }

    /** Push: Irina nosi punu zdjelicu preko trake. */
    private fun push(age: Double, outcome: Outcome) {
        val failed = outcome == Outcome.BAD
        val done = outcome == Outcome.OK
        val l = 36.0
        val x = when {
            done -> w - 38
            failed -> w * .6
            else -> (l + 6) + age * look.speed * 9 % (w + 20) - 20
        }
        if (failed) {
            for (i in 0 until 5) kibble(x + 14 + i * 5, 22.4 - i % 2 * .5)
            val before = g.transform
            g.rotate(Math.toRadians(150.0), x + 30, 18.0)
            bowl(x + 30, 0.0)
            g.transform = before
        }
        faded = failed
        body(Cat.IRINA, x - l, x, still = done, flat = failed)
        when {
            failed -> head(Cat.IRINA, x + 4, rotation = 72.0, y = 1.0)
            done -> head(Cat.IRINA, x + 4, y = munch())
            else -> head(Cat.IRINA, x)
        }
        faded = false
        if (!failed) {
            // Zdjelica je u zubima dok nosi, a na podu kad stigne.
            val before = g.transform
            if (done) g.translate(x + 23, 0.0) else g.translate(x + 17, -3.5 + sin(gait) * .7)
            bowl(0.0, if (done) .5 else 1.0)
            g.transform = before
        }
        if (done) heart(x - 14, 0.0, 1.0)
    }

    /** Pull: Hani ide unazad i vuče klupko za nit, s desna na lijevo. */
    private fun pull(age: Double, outcome: Outcome) {
        val failed = outcome == Outcome.BAD
        val done = outcome == Outcome.OK
        val l = 32 + (if (done || failed) 0.0 else sin(t * 4) * 4)
        val x = when {
            done -> 44.0
            failed -> w * .45
            else -> w + 10 - age * look.speed * 9 % (w + 60)
        }
        val bx = if (done) x + 17 else x + 34 + (if (failed) 8.0 else sin(t * 4) * 3)
        body(Cat.HANI, x - l, x, still = done, flat = failed)
        if (failed) {
            // Nit je pukla.
            yarn(x + 10, x + 20)
            yarn(bx - 10, bx)
            head(Cat.HANI, x + 4, rotation = 72.0, y = 1.0)
            ball(bx, 6.0)
            return
        }
        if (!done) {
            val strand = Path2D.Double()
            strand.moveTo(x + 7, 17.0)
            strand.quadTo((x + bx) / 2 + 4, 18 + sin(t * 4) * 2, bx, 14.0)
            stroke(strand, PINK, 1.6)
        }
        ball(bx, 6.0)
        head(Cat.HANI, x, y = if (done) hop() else null)
        if (done) heart(x - 17, 1.0, 1.0)
    }

    private fun sleep(waking: Double?) {
        val mid = w / 2
        sleeper(Cat.IRINA, mid - 27, 13.5, waking, 0.0)
        sleeper(Cat.HANI, mid + 24, 11.0, waking, .9)
        if (waking != null) {
            heart(mid, 2.0, 1.0)
            return
        }
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 10)
        for (i in 0 until 3) {
            val phase = (t * .35 + i / 3.0) % 1.0
            val size = 5 + 4 * phase
            g.color = withAlpha(if (look.dark) Color(0xdfe1e5) else Color(0x626670), sin(phase * PI))
            g.font = g.font.deriveFont(size.toFloat())
            g.drawString("z", (mid + 46 + phase * 14).toFloat(), (12 - phase * 11).toFloat())
        }
    }

    private fun sleeper(cat: Cat, cx: Double, half: Double, waking: Double?, offset: Double) {
        val coat = COATS.getValue(cat)
        val jump = if (waking == null) 0.0 else abs(sin(waking * 6 + offset)) * 3.5 * exp(-waking)
        val breath = if (waking == null) sin(t * 1.6 + offset) * .6 else 0.0
        val high = (if (cat == Cat.IRINA) 13.0 else 10.5) + breath
        val before = g.transform
        g.translate(0.0, -jump)
        val loaf = RoundRectangle2D.Double(cx - half, 23.6 - high, half * 2, high, high, high)
        coated(cat, loaf, cx - half, cx + half, 23.6 - high, high)
        val tail = Path2D.Double()
        tail.moveTo(cx - half + 2, 21.5)
        tail.curveTo(cx - half - 5, 23.5, cx - 4, 24.0, cx + 2, 22.4)
        stroke(tail, if (cat == Cat.HANI) coat.patch else coat.base, 3.2)
        val lean = if (waking == null) 10.0 else 0.0
        val headY = if (waking == null) 4.5 + breath * .3 else 2.0
        head(cat, cx + half - 2, y = headY, size = 20.0, rotation = lean, asleep = waking == null)
        g.transform = before
    }

    /** Build traje predugo: Irina sjedi, gleda pravo u tebe i pita. */
    private fun longBuild() {
        val coat = COATS.getValue(Cat.IRINA)
        val cx = 22.0
        val tail = Path2D.Double()
        tail.moveTo(cx - 9, 21.5)
        tail.curveTo(cx - 19, 23.0, cx - 18, 14 + sin(t * 3) * 2, cx - 14 + sin(t * 3) * 2, 13.0)
        stroke(tail, coat.base, 3.2)
        val loaf = RoundRectangle2D.Double(cx - 12, 9.0, 24.0, 14.6, 14.0, 14.0)
        g.color = coat.base
        g.fill(loaf)
        g.color = coat.belly
        g.fill(Ellipse2D.Double(cx - 5.5, 14.0, 11.0, 10.0))
        for (side in listOf(-5.0, 5.0)) {
            stroke(line(cx + side, 18.0, cx + side, 22.6), coat.base, 3.6)
            stroke(line(cx + side - 1, 23.0, cx + side + 1, 23.0), coat.belly, 2.6)
        }
        head(Cat.IRINA, cx, y = -2.6, size = 22.0, rotation = sin(t * 1.3) * 7)

        val text = "Gdje je hrana?"
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 10).deriveFont(9.5f)
        val textWidth = g.font.getStringBounds(text, g.fontRenderContext).width
        val bx = cx + 19
        val bubble = Area(RoundRectangle2D.Double(bx, 1.0, textWidth + 12, 16.0, 10.0, 10.0))
        val pointer = Path2D.Double()
        pointer.moveTo(bx + 1, 7.0)
        pointer.lineTo(bx - 4, 11.0)
        pointer.lineTo(bx + 1, 12.5)
        pointer.closePath()
        bubble.add(Area(pointer))
        g.color = if (look.dark) Color(0xdfe1e5) else Color(0x43454a)
        g.fill(bubble)
        g.color = if (look.dark) Color(0x1e1f22) else Color.WHITE
        g.drawString(text, (bx + 6).toFloat(), 12.4f)
        bowl(max(bx + textWidth + 26, w - 15), 0.0)
    }

    // ---- Dijelovi ----

    private fun munch() = abs(sin(t * 5)) * 3
    private fun hop() = -abs(sin(t * 5)) * 2.5

    private inline fun lap(extra: Double, position: (Double) -> Double) =
        position(t * look.speed * 11 % (w + extra))

    private fun body(cat: Cat, x0: Double, x1: Double, still: Boolean = false, flat: Boolean = false) {
        val coat = COATS.getValue(cat)
        val full = look.thickness * (if (cat == Cat.IRINA) 1.35 else .8)
        val h = if (flat) full * .45 else full
        val top = 21 - h
        val a = if (still) 0.0 else sin(gait) * 2

        val tail = Path2D.Double()
        tail.moveTo(x0 + 4, top + 3)
        tail.curveTo(x0 - 6, top + 2, x0 - 7, if (flat) 20.0 else 8 + a, x0 - 2, if (flat) 21.0 else 3 + a)
        stroke(tail, if (cat == Cat.HANI) coat.patch else coat.base, 3.2)

        if (!flat && !thin) {
            fun leg(x: Double, s: Double) {
                stroke(line(x, top + h - 3, x + s, 23.0), coat.base, 3.4)
                stroke(line(x + s, 23.0, x + s + 1.4, 23.0), coat.belly, 3.0)
            }
            leg(x0 + 5, a)
            leg(x0 + 10, -a)
            leg(x1 - 9, -a)
            leg(x1 - 4, a)
        }

        val radius = min(h / 2, 6.0) * 2
        val shape = Area(RoundRectangle2D.Double(x0, top, max(h, x1 - x0), h, radius, radius))
        if (cat == Cat.IRINA && !flat) {
            val rx = (x1 - x0) * .42
            shape.add(Area(Ellipse2D.Double((x0 + x1) / 2 - rx, top + h - 3 - 4.6, rx * 2, 9.2)))
        }
        coated(cat, shape, x0, x1, top, h)
    }

    /** Krzno izrezano na [shape]. Ide preko sloja, jer Java2D clip nema antialiasing. */
    private fun coated(cat: Cat, shape: Shape, x0: Double, x1: Double, top: Double, h: Double) {
        val coat = COATS.getValue(cat)
        layer(shape, coat.base) { l ->
            for (i in 0..ceil((x1 - x0 + 10) / 17).toInt()) {
                if (i * 17 >= x1 - x0 + 10) break
                val x = x0 + i * 17
                val r = i * 7 % 5
                if (cat == Cat.IRINA) {
                    strokeOn(l, line(x, top + 1.6, x + 7 + r, top + 1.6), coat.patch, 1.5)
                } else if (i % 2 == 0) {
                    l.color = tone(coat.patch)
                    l.fill(Ellipse2D.Double(x + 6 - (8 + r), top + 1 + r * .4 - h * .48, 2.0 * (8 + r), h * .96))
                } else {
                    val stripes = Path2D.Double()
                    stripes.moveTo(x + 2, top - 1)
                    stripes.quadTo(x + 4, top - 1 + h * .35, x + 2, top - 1 + h * .6)
                    stripes.moveTo(x + 7, top - 1)
                    stripes.quadTo(x + 9, top - 1 + h * .3, x + 7, top - 1 + h * .5)
                    l.stroke = BasicStroke(1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER)
                    l.color = tone(coat.dark)
                    l.draw(stripes)
                }
            }
            l.color = tone(coat.belly)
            l.fill(Rectangle2D.Double(x0, top + h * .76, x1 - x0 + h, h))
        }
    }

    private inline fun layer(shape: Shape, base: Color, paint: (Graphics2D) -> Unit) {
        val visible = shape.bounds2D.createIntersection(g.clipBounds ?: return)
        if (visible.width <= 0 || visible.height <= 0) return
        val toDevice = g.transform
        val device = toDevice.createTransformedShape(visible).bounds
        device.grow(1, 1)
        val image = BufferedImage(device.width, device.height, BufferedImage.TYPE_INT_ARGB_PRE)
        val l = image.createGraphics()
        l.setRenderingHints(g.renderingHints)
        l.translate(-device.x, -device.y)
        l.transform(toDevice)
        l.color = tone(base)
        l.fill(shape)
        l.composite = AlphaComposite.SrcAtop
        paint(l)
        l.dispose()
        g.transform = AffineTransform()
        g.drawImage(image, device.x, device.y, null)
        g.transform = toDevice
    }

    private fun head(
        cat: Cat,
        x: Double,
        y: Double? = null,
        still: Boolean = false,
        rotation: Double = 0.0,
        size: Double = WHOLE_HEAD,
        asleep: Boolean = false,
    ) {
        val top = (y ?: if (still) 0.0 else sin(gait) * .7) - 1
        val m = g.transform
        val pixels = (size * hypot(m.scaleX, m.shearY)).roundToInt().coerceAtLeast(1)
        val before = g.transform
        if (rotation != 0.0) g.rotate(Math.toRadians(rotation), x, if (size == WHOLE_HEAD) 13.0 else top + size / 2)
        g.translate(x - size / 2, top)
        g.scale(size / pixels, size / pixels)
        g.drawImage(Heads.get(cat, pixels, faded), 0, 0, null)
        if (asleep) {
            g.scale(pixels / 256.0, pixels / 256.0)
            if (cat == Cat.IRINA) {
                eyelid(87.0, 138.0, 20.0, Color(0x55535f))
                eyelid(177.0, 138.0, 20.0, Color(0x55535f))
            } else {
                eyelid(78.0, 157.0, 23.0, Color(0xa58a66))
                eyelid(171.0, 157.0, 23.0, Color(0xa58a66))
            }
        }
        g.transform = before
    }

    private fun eyelid(cx: Double, cy: Double, r: Double, fur: Color) {
        g.color = fur
        g.fill(Ellipse2D.Double(cx - r, cy - r * .85, r * 2, r * 1.7))
        val lash = Path2D.Double()
        lash.moveTo(cx - r, cy)
        lash.quadTo(cx, cy + r * 1.3, cx + r, cy)
        stroke(lash, Color(0x211f22), 9.0)
    }

    private fun heart(x: Double, y: Double, s: Double) {
        val p = Path2D.Double()
        p.moveTo(0.0, 3.0)
        p.curveTo(-6.0, -1.0, -3.0, -5.0, 0.0, -2.0)
        p.curveTo(3.0, -5.0, 6.0, -1.0, 0.0, 3.0)
        val m = AffineTransform.getTranslateInstance(x, y)
        m.scale(s, s)
        g.color = HEART
        g.fill(m.createTransformedShape(p))
    }

    private fun bowl(x: Double, food: Double) {
        if (food > 0) {
            val pile = Path2D.Double()
            pile.moveTo(x - 8, 16.5)
            pile.quadTo(x, 16.5 - 11 * food, x + 8, 16.5)
            pile.closePath()
            g.color = FOOD
            g.fill(pile)
            kibble(x - 3, 16 - 3 * food)
            kibble(x + 2, 15.5 - 3.4 * food)
        }
        polygon(BOWL, x - 11, 16.0, x + 11, 16.0, x + 8, 24.0, x - 8, 24.0)
        polygon(BOWL_RIM, x - 11, 16.0, x + 11, 16.0, x + 10.3, 18.0, x - 10.3, 18.0)
    }

    private fun kibble(x: Double, y: Double) {
        g.color = KIBBLE
        g.fill(Ellipse2D.Double(x - 1.5, y - 1.5, 3.0, 3.0))
    }

    private fun ball(x: Double, r: Double, y: Double = 24 - r) {
        val before = g.transform
        g.translate(x, y)
        g.rotate(x / r)
        g.scale(r / 6, r / 6)
        g.color = PINK
        g.fill(Ellipse2D.Double(-6.0, -6.0, 12.0, 12.0))
        val strands = Path2D.Double()
        strands.moveTo(-5.0, -2.0); strands.quadTo(0.0, -5.0, 4.0, -4.0)
        strands.moveTo(-6.0, 1.0); strands.quadTo(0.0, -3.0, 6.0, -1.0)
        strands.moveTo(-4.0, 4.0); strands.quadTo(1.0, 0.0, 5.0, 3.0)
        strands.moveTo(-2.0, -5.0); strands.quadTo(2.0, 0.0, -1.0, 6.0)
        stroke(strands, YARN_LIGHT, 1.0)
        g.transform = before
    }

    private fun yarn(a: Double, b: Double) {
        val p = Path2D.Double()
        p.moveTo(a, 23.2)
        var x = a + 3
        while (x < b) {
            p.lineTo(x, 23 + sin(x * .45) * .9)
            x += 3
        }
        p.lineTo(max(a, b), 23.4)
        stroke(p, PINK, 1.8)
    }

    private fun polygon(color: Color, vararg points: Double) {
        val p = Path2D.Double()
        p.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) p.lineTo(points[i], points[i + 1])
        p.closePath()
        g.color = color
        g.fill(p)
    }

    private fun line(x0: Double, y0: Double, x1: Double, y1: Double) = Line2D.Double(x0, y0, x1, y1)

    private fun stroke(shape: Shape, color: Color, width: Double) = strokeOn(g, shape, color, width)

    private fun strokeOn(target: Graphics2D, shape: Shape, color: Color, width: Double) {
        target.stroke = BasicStroke(width.toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        target.color = tone(color)
        target.draw(shape)
    }

    private fun tone(color: Color) = if (faded) Color(fadeArgb(color.rgb), true) else color

    private fun withAlpha(color: Color, alpha: Double) =
        Color(color.red, color.green, color.blue, (alpha * 255).roundToInt().coerceIn(0, 255))
}
