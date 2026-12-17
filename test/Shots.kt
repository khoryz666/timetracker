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

class Desk(var now: Long, state: State = State(), override val hasAccess: Boolean = true) : Host {
    val app = App(state, this, { ZONE }, { now })
    var saves = 0
    var answer = "Coding"
    var minute = 0
    val calls = ArrayList<String>()
    override fun changed(old: State, new: State) { saves++ }
    override fun pickTime(minute: Int, done: (Int) -> Unit) = done(this.minute)
    override fun askText(title: String, done: (String) -> Unit) = done(answer)
    override fun confirm(title: String, text: String, button: String, done: () -> Unit) { calls += title; done() }
    override fun askAccess() { calls += "access" }
    override fun signIn() { calls += "signIn" }
    override fun backUp() { calls += "backUp" }
    override fun restore() { calls += "restore" }
    override fun export() { calls += "export" }
    override fun deleteAll() { calls += "deleteAll" }
    fun scene(dark: Boolean = false, w: Float = 390f, h: Float = 844f) = Screens(app, Laptop, Look(dark), false).draw(w, h, 40f, 16f)
    /** Taps what a finger would hit: the top layer first. */
    fun tap(label: String) {
        val s = scene()
        val all = s.layers.asReversed().let { l -> val m = l.indexOfFirst { it.modal }; if (m < 0) l else l.take(m + 1) }
        val t = all.flatMap { it.taps }.firstOrNull { it.label == label || it.label.startsWith("$label,") } ?: error("no \"$label\" in ${all.flatMap { it.taps }.map { it.label }}")
        t.act()
    }
}

/** A made-up autumn, ending on Thursday 17 December 2026 at 7:05 pm. */
fun example(): State {
    val r = java.util.Random(4)
    var log = Log()
    val names = listOf("Maths", "Maths", "Chemistry", "Coding")
    val scrolls = ArrayList<Scroll>()
    var day = t(17, 0) - 135 * 24 * HOUR
    var i = 0
    while (day < t(17, 0)) {
        val wake = day + 7 * HOUR + r.nextInt(60) * MINUTE
        val bed = day + 23 * HOUR + r.nextInt(100) * MINUTE
        if (i == 0) log = log.put(Kind.SLEEP, null, wake - 8 * HOUR, wake)
        val scale = minOf(1.0, .45 + i / 180.0)
        for ((h, len) in listOf(9 to 60, 15 to 45, 20 to 80)) {
            if (r.nextInt(10) < 8) {
                val a = day + h * HOUR + r.nextInt(50) * MINUTE
                log = log.put(Kind.WORK, names[r.nextInt(4)], a, a + ((len + r.nextInt(40)) * scale).toLong() * MINUTE)
            }
        }
        for (h in listOf(8, 12, 17, 22)) {
            val a = day + h * HOUR + 10 * MINUTE + r.nextInt(30) * MINUTE
            scrolls += Scroll(0, "a", a, a + (25 + r.nextInt(40)) * MINUTE)
        }
        day += 24 * HOUR
        if (day < t(17, 0)) log = log.put(Kind.SLEEP, null, bed, day + 7 * HOUR + 30 * MINUTE)
        i++
    }
    log = log.erase(t(16, 2340), t(18, 0)).put(Kind.SLEEP, null, t(16, 2340), t(17, 710))
        .put(Kind.WORK, "Maths", t(17, 1020), t(17, 1145))
        .put(Kind.SELF, null, t(17, 1145), t(17, 1240))
        .put(Kind.WORK, "Chemistry", t(17, 1510), t(17, 1600))
        .put(Kind.SELF, "Football", t(17, 1600), t(17, 1720))
        .put(Kind.WORK, "Maths", t(17, 1820), null)
    scrolls += listOf(805 to 850, 1240 to 1350, 1720 to 1755).map { (a, b) -> Scroll(0, "a", t(17, a), t(17, b)) }
    return State(
        log = log.addScrolls(scrolls),
        labels = listOf("Coding", "Chemistry", "Maths").mapIndexed { n, s -> Label(Kind.WORK, s, n.toLong()) },
        apps = listOf("TikTok", "Instagram", "YouTube", "X", "Reddit").map { ScrollApp(it, it, it != "Reddit") },
        backup = Backup("you@gmail.com", true, t(17, 210)),
        welcomed = true,
    )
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
    shot("small", w = 320f, h = 568f)
    shot("small-week", w = 320f, h = 568f) { tap("Past") }
    shot("wide", w = 844f, h = 390f)
    shot("first", state = State(welcomed = true), access = false)
    shot("first-past", state = State(welcomed = true), access = false) { tap("Past") }
    println("drew ${out.list()!!.size} screens in $out")
}
