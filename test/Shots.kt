import com.khoryz666.waypoint.core.*
import com.khoryz666.waypoint.core.ui.*
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Draws scenes on a laptop, so every screen can be looked at without a phone. */
object Laptop : Ruler {
    private val fonts = listOf("medium", "bold").map { Font.createFont(Font.TRUETYPE_FONT, File("assets/gabarito-$it.ttf")) }
    private val probe = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().also { hints(it) }
    private fun font(size: Float, bold: Boolean) = fonts[if (bold) 1 else 0].deriveFont(size)
    private fun hints(g: Graphics2D) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
    }
    override fun width(text: String, size: Float, bold: Boolean) = probe.getFontMetrics(font(size, bold)).getStringBounds(text, probe).width.toFloat()

    private fun path(icon: Icon): Path2D {
        val p = Path2D.Float(Path2D.WIND_EVEN_ODD)
        val t = icon.path.split(' ').iterator()
        fun f() = t.next().toFloat()
        while (t.hasNext()) when (t.next()) {
            "M" -> p.moveTo(f(), f()); "L" -> p.lineTo(f(), f())
            "C" -> p.curveTo(f(), f(), f(), f(), f(), f()); "Z" -> p.closePath()
        }
        return p
    }

    fun image(s: Scene, scale: Int = 2, scroll: Float = 0f): BufferedImage {
        val img = BufferedImage((s.w * scale).toInt(), (s.h * scale).toInt(), BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        hints(g)
        g.scale(scale.toDouble(), scale.toDouble())
        g.color = Color(s.background, true)
        g.fillRect(0, 0, s.w.toInt(), s.h.toInt())
        for (l in s.layers) {
            val c = g.create() as Graphics2D
            if (l === s.scroll) { c.clip(java.awt.geom.Rectangle2D.Float(0f, l.top, s.w, minOf(l.bottom, s.h) - l.top)); c.translate(0.0, -scroll.toDouble()) }
            for (n in l.nodes) node(c, n)
            c.dispose()
        }
        return img
    }

    private fun node(g: Graphics2D, n: Node) = when (n) {
        is Box -> { g.color = Color(n.color, true); g.fill(RoundRectangle2D.Float(n.x, n.y, n.w, n.h, n.r * 2, n.r * 2)) }
        is Strip -> {
            val c = g.create() as Graphics2D
            c.clip(RoundRectangle2D.Float(n.x, n.y, n.w, n.h, n.r * 2, n.r * 2))
            var at = 0f
            for ((share, color) in n.parts) {
                c.color = Color(color, true)
                c.fill(if (n.down) java.awt.geom.Rectangle2D.Float(n.x, n.y + at * n.h, n.w, share * n.h + .5f) else java.awt.geom.Rectangle2D.Float(n.x + at * n.w, n.y, share * n.w + .5f, n.h))
                at += share
            }
            c.dispose()
        }
        is Words -> {
            g.font = font(n.size, n.bold); g.color = Color(n.color, true)
            val w = width(n.text, n.size, n.bold)
            g.drawString(n.text, when (n.align) { Align.LEFT -> n.x; Align.CENTER -> n.x - w / 2; Align.RIGHT -> n.x - w }, n.y + n.size * .35f)
        }
        is Glyph -> {
            val c = g.create() as Graphics2D
            c.translate(n.x.toDouble(), n.y.toDouble()); c.scale(n.size / n.icon.size.toDouble(), n.size / n.icon.size.toDouble())
            c.color = Color(n.color, true); c.fill(path(n.icon)); c.dispose()
        }
    }
}

fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "out/shots").apply { mkdirs() }
    fun shot(name: String, dark: Boolean = false, w: Float = 390f, h: Float = 844f, state: State = example(), at: Long = t(17, 1905), access: Boolean = true, scroll: Float = 0f, steps: Desk.() -> Unit = {}) {
        val d = Desk(at, state, access).apply(steps)
        ImageIO.write(Laptop.image(d.scene(dark, w, h), scroll = scroll), "png", File(out, "$name.png"))
    }
    val morning = example().let { e -> e.copy(log = e.log.erase(t(16, 2340), Long.MAX_VALUE).copy(scrolls = e.log.scrolls.filter { it.end < t(17, 0) }).put(Kind.SLEEP, null, t(16, 2340), t(17, 710), guess = true)) }
    shot("today")
    shot("today-dark", dark = true)
    shot("today-idle") { tap("Stop Work") }
    shot("today-self") { tap("Start Self"); now += 20 * MINUTE }
    shot("today-tiny") { app.tiny(); now += 4 * MINUTE }
    shot("morning", state = morning, at = t(17, 730))
    shot("labels") { tap("Label: Maths") }
    shot("day") { tap("Open today in detail") }
    shot("edit") { tap("Open today in detail"); tap("Chemistry") }
    shot("edit-night", state = morning, at = t(17, 730)) { tap("Fix") }
    shot("undo") { tap("Open today in detail"); tap("Chemistry"); tap("Self"); tap("Done") }
    shot("week") { tap("Past") }
    shot("week-dark", dark = true) { tap("Past") }
    shot("month") { tap("Past"); tap("Month") }
    shot("year") { tap("Past"); tap("Year") }
    shot("settings") { tap("Settings") }
    shot("backup") { tap("Settings"); tap("Backup") }
    shot("welcome", state = State())
    shot("apps", state = State(apps = example().apps), access = false) { tap("Start") }
    shot("apps-all") { tap("Settings"); tap("Scrolling apps"); tap("All apps") }
    shot("small", w = 320f, h = 568f)
    shot("small-week", w = 320f, h = 568f) { tap("Past") }
    shot("wide", w = 844f, h = 390f)
    shot("first", state = State(welcomed = true), access = false)
    shot("first-past", state = State(welcomed = true), access = false) { tap("Past") }
    println("drew ${out.list()!!.size} screens in $out")
}
