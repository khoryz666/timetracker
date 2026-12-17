import com.khoryz666.waypoint.core.*
import com.khoryz666.waypoint.core.ui.*

/** A phone made of nothing: it holds the app and taps its screens. */
class Desk(var now: Long, state: State = State(), override val hasAccess: Boolean = true, override val version: String = "5.0.1") : Host {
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
    fun scene(dark: Boolean = false, w: Float = 390f, h: Float = 844f) = Screens(app, Widths, Look(dark), false).draw(w, h, 40f, 16f)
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
        apps = listOf("TikTok", "Instagram", "YouTube", "X", "Reddit").map { ScrollApp(it, it, it != "Reddit", true) } + ScrollApp("Notes", "Notes", false),
        backup = Backup("you@gmail.com", true, t(17, 210)),
        welcomed = true,
    )
}
