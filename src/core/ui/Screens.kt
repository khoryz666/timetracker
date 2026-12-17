package com.khoryz666.waypoint.core.ui

import com.khoryz666.waypoint.core.*
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Draws whatever [app] shows now. All numbers are in dp. */
class Screens(private val app: App, private val ruler: Ruler, private val look: Look, clock24: Boolean) {
    private val say = Say(app.zone(), clock24)
    private lateinit var scene: Scene
    private lateinit var layer: Layer
    private lateinit var days: Days
    private var left = 0f
    private var width = 0f
    private var topInset = 0f
    private var bottom = 0f
    private val right get() = left + width

    fun draw(w: Float, h: Float, insetTop: Float, insetBottom: Float): Scene {
        scene = Scene(w, h, look.ground)
        days = app.days()
        width = minOf(w - 40, 480f)
        left = (w - width) / 2
        topInset = insetTop + 8
        bottom = h - insetBottom - 8
        val stack = app.stack
        val sheet = stack.last().let { it is Route.Edit || it is Route.Labels }
        // A sheet lies on the last full page.
        val page = stack.last { it !is Route.Edit && it !is Route.Labels }
        fixed { page(page) }
        if (sheet) {
            fixed(modal = true) { scrim() }
            when (val r = stack.last()) { is Route.Labels -> labels(r); else -> edit() }
        }
        app.toast?.takeIf { app.now < it.until }?.let { fixed { toast(it) } }
        return scene
    }

    private fun page(r: Route) = when (r) {
        Route.Welcome -> welcome()
        Route.Apps -> apps()
        Route.Today -> today()
        is Route.Past -> past(r)
        is Route.Day -> day(r.date)
        Route.Settings -> settings()
        Route.BackupPage -> backup()
        else -> Unit
    }

    // Pieces

    private fun fixed(modal: Boolean = false, body: () -> Unit) { layer = Layer(modal = modal); scene.layers += layer; body() }

    private fun scrolling(top: Float, end: Float, body: () -> Float) {
        val outer = layer
        layer = Layer(top = top, bottom = end)
        scene.layers += layer
        scene.scroll = layer
        layer.height = body() - top
        layer = outer
    }

    private fun box(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int, key: String? = null) { layer.nodes += Box(x, y, w, h, r, color, key) }
    private fun tap(x: Float, y: Float, w: Float, h: Float, label: String, on: Boolean? = null, act: () -> Unit) { layer.taps += Tap(x, y, w, h, label, on, act) }
    private fun glyph(i: Icon, cx: Float, cy: Float, size: Float, color: Int, key: String? = null) { layer.nodes += Glyph(i, cx - size / 2, cy - size / 2, size, color, key) }

    /** One line. It shrinks, then shortens, to stay inside [max]. */
    private fun text(s: String, x: Float, y: Float, size: Float, color: Int = look.ink, bold: Boolean = false, align: Align = Align.LEFT, max: Float = Float.MAX_VALUE, key: String? = null) {
        var z = size
        var t = s
        while (z > size * .6f && ruler.width(t, z, bold) > max) z -= 1
        while (t.length > 1 && ruler.width(t, z, bold) > max) t = t.dropLast(2).trimEnd() + "…"
        layer.nodes += Words(t, x, y, z, bold, color, align, key)
    }

    /** Wrapped text from [top]. Gives back its height. */
    private fun para(s: String, x: Float, top: Float, size: Float, color: Int, bold: Boolean = false, max: Float = width, leading: Float = size * 1.35f): Float {
        var line = ""
        var y = top + leading / 2
        for (word in s.split(' ')) {
            val longer = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && ruler.width(longer, size, bold) > max) {
                layer.nodes += Words(line, x, y, size, bold, color)
                y += leading
                line = word
            } else line = longer
        }
        layer.nodes += Words(line, x, y, size, bold, color)
        return y + leading / 2 - top
    }

    private fun button(s: String, x: Float, y: Float, w: Float, color: Int, ink: Int, h: Float = 56f, act: () -> Unit) {
        box(x, y, w, h, 16f, color)
        text(s, x + w / 2, y + h / 2, 18f, ink, true, Align.CENTER, w - 16)
        tap(x, y, w, h, s, act = act)
    }

    private fun quiet(s: String, cx: Float, y: Float, color: Int = look.ink, align: Align = Align.CENTER, act: () -> Unit) {
        text(s, cx, y + 24, 18f, color, true, align)
        val w = ruler.width(s, 18f, true) + 32
        val x = when (align) { Align.LEFT -> cx - 16; Align.CENTER -> cx - w / 2; Align.RIGHT -> cx + 16 - w }
        tap(x, y, w, 48f, s, act = act)
    }

    private fun header(title: String, size: Float = 28f, back: Boolean = false): Float {
        val y = topInset + 24
        if (back) {
            glyph(Icon.BACK, left + 10, y, 24f, look.ink)
            tap(left - 14, y - 24, 48f, 48f, "Back") { app.back() }
        }
        text(title, left + if (back) 38f else 0f, y, if (back) 24f else size, bold = true, max = width - 100)
        return topInset + 48
    }

    private fun nav(today: Boolean) {
        val y = bottom - 56
        text("Today", left + width / 4, y + 28, 18f, if (today) look.ink else look.quiet, today, Align.CENTER)
        text("Past", left + width * 3 / 4, y + 28, 18f, if (today) look.quiet else look.ink, !today, Align.CENTER)
        tap(left, y, width / 2, 56f, "Today", today) { app.go(Route.Today) }
        tap(left + width / 2, y, width / 2, 56f, "Past", !today) { if (today) app.go(Route.Past(Span.WEEK, 0)) }
    }

    /** The day as one bar, from waking up. A day is 24 hours wide, or longer when it was. */
    private fun dayStrip(x: Float, y: Float, w: Float, h: Float, date: LocalDate): Long {
        val from = days.start(date)
        val span = maxOf(24 * HOUR, days.end(date) - from)
        val blocks = days.blocks(date)
        val used = blocks.sumOf { it.length }
        layer.nodes += Strip(x, y, w, h, 12f, blocks.map { it.length.toFloat() / span to look.of(it.kind, it.timed) } + ((span - used).toFloat() / span to look.empty))
        return span
    }

    private fun ticks(x: Float, y: Float, w: Float, from: Long, span: Long) {
        val first = say.clock(from)
        text(first, x + 2, y, 13f, look.quiet)
        var free = x + ruler.width(first, 13f, false) + 6
        var t = days.at(days.dateOf(from), 0)
        while (t < from + span) {
            val z = java.time.Instant.ofEpochMilli(t).atZone(app.zone())
            if (t > from && z.hour % 6 == 0 && z.minute == 0) {
                val s = say.hour(z.hour)
                val half = ruler.width(s, 13f, false) / 2
                val cx = x + w * (t - from) / span
                if (cx - half > free && cx + half < x + w) {
                    text(s, cx, y, 13f, look.quiet, align = Align.CENTER)
                    free = cx + half + 10
                }
            }
            t += HOUR
        }
    }

    private fun dot(x: Float, cy: Float, color: Int) = box(x, cy - 9, 18f, 18f, 6f, color)

    private fun scrim() {
        box(0f, 0f, scene.w, scene.h, 0f, look.scrim)
        tap(0f, 0f, scene.w, scene.h, "Close") { app.back() }
    }

    private fun sheet(h: Float, body: (Float) -> Unit) = fixed {
        val top = scene.h - h - (scene.h - bottom)
        box(0f, top, scene.w, scene.h - top + 40, 30f, look.card)
        tap(0f, top, scene.w, scene.h - top, "") {}
        body(top + 24)
    }

    private fun toast(t: Toast) {
        val y = bottom - 68
        box(left - 8, y, width + 16, 60f, 18f, look.toast)
        text(t.text, left + 12, y + 30, 18f, look.onToast, true, max = width - 110)
        if (t.undo != null) {
            text("Undo", right - 12, y + 30, 18f, look.toastAct, true, Align.RIGHT)
            tap(right - 80, y, 88f, 60f, "Undo") { app.undo() }
        }
    }

    // Today

    private fun today() {
        val date = days.today
        var y = header(date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH))
        glyph(Icon.GEAR, right - 12, topInset + 24, 24f, look.ink)
        tap(right - 36, topInset, 48f, 48f, "Settings") { app.go(Route.Settings) }
        y += 14
        val span = dayStrip(left, y, width, 44f, date)
        tap(left, y, width, 44f, "Open today in detail") { app.go(Route.Day(date)) }
        ticks(left, y + 60, width, days.start(date), span)
        y += 96
        val totals = days.totals(date)
        dot(left, y, look.scroll)
        text("Scrolling", left + 28, y, 18f, bold = true)
        if (app.hasAccess) {
            val s = totals.of(Kind.SCROLL)
            text(say.length(s), right, y, 18f, if (s < MINUTE) look.quiet else look.scrollText, true, Align.RIGHT)
        } else {
            text("Turn on", right, y, 18f, look.workText, true, Align.RIGHT)
            tap(left, y - 24, width, 48f, "Turn on scrolling time") { app.access() }
        }
        y += 28
        val end = bottom - 64
        if (end - y >= 230) blocksOfToday(y, end, totals)
        else scrolling(y, end) { blocksOfToday(y, y + 330, totals); y + 330 }
        nav(true)
    }

    private fun blocksOfToday(top: Float, end: Float, totals: Totals) {
        val run = app.state.log.running
        val night = app.night.takeIf { run == null }
        val open = run?.kind ?: night?.kind
        val kinds = listOf(Kind.WORK, Kind.SELF, Kind.SLEEP)
        val all = end - top - 20
        val small = minOf(84f, all / 5)
        var y = top
        for (k in kinds) {
            val h = if (open == null) all / 3 else if (k == open) all - 2 * small else small
            when {
                run != null && k == run.kind -> running(y, h, run, totals)
                night != null && k == Kind.SLEEP -> askNight(y, h, night)
                else -> waiting(y, h, k, totals, large = open == null)
            }
            y += h + 10
        }
    }

    private fun waiting(y: Float, h: Float, k: Kind, totals: Totals, large: Boolean) {
        box(left, y, width, h, 22f, look.card, "slab$k")
        dot(left + 22, y + h / 2, look.of(k))
        text(k.title, left + 54, y + h / 2, if (large) 28f else 24f, bold = true, key = "name$k")
        val total = if (k == Kind.SLEEP) days.nightBefore(days.today)?.let { it.end!! - it.start } ?: totals.of(k) else totals.of(k)
        text(say.length(total), right - 22, y + h / 2, 18f, look.quiet, align = Align.RIGHT)
        tap(left, y, width, h, "Start ${k.title}") { app.tap(k) }
    }

    private fun running(y: Float, h: Float, run: Session, totals: Totals) {
        val k = run.kind
        val ink = look.on(k)
        val tiny = app.state.tinyEnd?.takeIf { it > app.now }
        box(left, y, width, h, 22f, if (tiny != null && k == Kind.WORK) look.workDeep else look.of(k), "slab$k")
        if (tiny != null && k == Kind.WORK) {
            val share = 1 - (tiny - app.now).toFloat() / App.TINY
            val fill = h * share.coerceIn(0f, 1f)
            // Two parts, so the fill keeps the round corners of the block.
            layer.nodes += Strip(left, y, width, h, 22f, listOf((h - fill) / h to look.workDeep, fill / h to look.work), down = true)
        }
        text(k.title, left + 22, y + 34, 24f, ink, true, key = "name$k")
        glyph(Icon.STOP, right - 34, y + 34, 26f, ink)
        val big = if (tiny != null) "${(tiny - app.now + MINUTE - 1) / MINUTE}m" else say.length(app.now - run.start)
        text(big, left + 20, y + h / 2, minOf(92f, h * .34f), ink, true, max = width - 40)
        tap(left, y, width, h, "Stop ${k.title}", true) { app.tap(k) }
        val foot = y + h - 32
        if (tiny != null) text("left of 10", left + 22, foot, 18f, ink)
        else {
            if (k != Kind.SLEEP) {
                val s = run.label ?: "Add label"
                val used = minOf(ruler.width(s, 19f, true), width * .5f)
                text(s, left + 22, foot, 19f, ink, true, max = width * .5f)
                tap(left + 6, foot - 24, used + 32, 48f, "Label: $s") { app.go(Route.Labels(false)) }
                // On a narrow screen with large text, "today" makes way for the label.
                val total = say.length(totals.of(k)).let { if (used + ruler.width("$it today", 18f, false) + 60 <= width) "$it today" else it }
                text(total, right - 22, foot, 18f, ink, align = Align.RIGHT)
            }
        }
    }

    private fun askNight(y: Float, h: Float, s: Session) {
        box(left, y, width, h, 22f, look.sleep, "slab${Kind.SLEEP}")
        text("Is this right?", left + 22, y + 34, 24f, Look.WHITE, true, key = "name${Kind.SLEEP}")
        val mid = y + (h - 76) / 2 + 4
        text(say.length(s.end!! - s.start), left + 20, mid, minOf(84f, h * .26f), Look.WHITE, true, max = width - 40)
        text("${say.clock(s.start)} to ${say.clock(s.end)}", left + 22, mid + minOf(62f, h * .2f), 20f, Look.WHITE)
        val by = y + h - 76
        button("Yes", left + 20, by, width - 126, Look.WHITE, 0xFF28305E.toInt()) { app.confirmNight() }
        button("Fix", right - 96, by, 76f, 0x33FFFFFF, Look.WHITE) { app.fixNight() }
    }

    // One day

    private fun day(date: LocalDate) {
        val near = daysBetween(date, days.today) < 7
        val name = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val top = header(if (near) name else "${name.take(3)} ${date.dayOfMonth} ${month(date, TextStyle.SHORT)}", back = true)
        quiet("Add", right, topInset, look.workText, Align.RIGHT) { app.add(date) }
        val blocks = days.blocks(date).filter { it.length >= MINUTE || it.running }.asReversed()
        scrolling(top + 8, scene.h) {
            var y = top + 16
            if (blocks.isEmpty()) y += para("Nothing here yet.", left, y, 19f, look.quiet)
            val heights = blocks.map { 48f + ((it.length / MINUTE - 25).coerceAtLeast(0) * .16f).coerceAtMost(76f) }
            val sum = heights.sum()
            if (blocks.isNotEmpty()) layer.nodes += Strip(left, y, 28f, sum, 10f, blocks.mapIndexed { i, b -> heights[i] / sum to look.of(b.kind, b.timed) }, down = true)
            blocks.forEachIndexed { i, b ->
                val h = heights[i]
                val when_ = if (b.running) "Since ${say.clock(b.start)}" else "${say.clock(b.start)} to ${say.clock(b.end)}"
                val long = if (b.running) "Now" else say.length(b.length)
                text(b.title, left + 44, y + h / 2 - 10, 18f, bold = true, max = width - 130)
                text(when_, left + 44, y + h / 2 + 11, 15f, look.quiet)
                text(long, right, y + h / 2, 18f, align = Align.RIGHT)
                tap(left, y, width, h, "${b.title}, $when_, $long") { app.edit(date, b) }
                y += h
            }
            y + (scene.h - bottom) + 24
        }
    }

    private fun edit() {
        val d = app.draft ?: return
        val end = d.end ?: app.now
        sheet(if (d.was != null && d.was.timed) 444f else 396f) { top ->
            var y = top
            val w = (width - 16) / 3
            listOf(Kind.WORK, Kind.SELF, Kind.SLEEP).forEachIndexed { i, k ->
                val on = d.kind == k
                val x = left + i * (w + 8)
                box(x, y, w, 64f, 16f, if (on) look.of(k) else look.ground)
                text(k.title, x + w / 2, y + 32, 19f, if (on) look.on(k) else look.ink, true, Align.CENTER)
                tap(x, y, w, 64f, k.title, on) { app.draftKind(k) }
            }
            y += 88
            val room = app.room(d)
            val span = (room.last - room.first).toFloat()
            val edge = { start: Boolean, t: Long, x: Float, a: Align ->
                val s = if (!start && d.end == null) "Now" else say.clock(t)
                text(s, x, y + 26, 34f, bold = true, align = a, max = width * .46f)
                if (start || d.end != null) tap(if (start) left else left + width / 2, y, width / 2, 52f, (if (start) "Start " else "End ") + s) { app.pickEdge(start) }
            }
            edge(true, d.start, left, Align.LEFT)
            edge(false, end, right, Align.RIGHT)
            y += 64
            val around = days.blocks(room.first, room.last)
            layer.nodes += Strip(left, y, width, 64f, 12f, around.map { it.length / span to look.of(it.kind, it.timed) })
            val ax = left + width * ((d.start - room.first) / span).coerceIn(0f, 1f)
            val bx = left + width * ((end - room.first) / span).coerceIn(0f, 1f)
            box(ax, y, bx - ax, 64f, 0f, look.of(d.kind))
            val at = { px: Float -> snap(room.first + ((px - left) / width * span).toLong()) }
            val grip = { x: Float, name: String, move: (Float) -> Unit ->
                box(x - 9, y - 8, 18f, 80f, 7f, look.ink)
                layer.drags += Drag(x - 28, y - 16, 56f, 96f, name, move)
            }
            grip(ax, "Start") { px -> app.draftStart(at(px)) }
            if (d.end != null) grip(bx, "End") { px -> app.draftEnd(minOf(at(px), room.last)) }
            y += 84
            if (d.kind == Kind.WORK || d.kind == Kind.SELF) {
                text(d.label ?: "Add label", left, y + 30, 19f, bold = true, max = width - 40)
                glyph(Icon.NEXT, right - 10, y + 30, 20f, look.quiet)
                tap(left, y, width, 60f, "Label: ${d.label ?: "none"}") { app.go(Route.Labels(true)) }
            }
            y += 72
            button("Done", left, y, width, look.work, Look.WHITE) { app.saveDraft() }
            y += 62
            if (d.was != null && d.was.timed) {
                quiet("Split", left + 4, y, align = Align.LEFT) { app.split() }
                quiet("Delete", right - 4, y, look.scrollText, Align.RIGHT) { app.deleteDraft() }
            }
        }
    }

    private fun snap(t: Long) = (t + 5 * MINUTE / 2) / (5 * MINUTE) * (5 * MINUTE)

    private fun labels(r: Route.Labels) {
        val kind = (if (r.forEdit) app.draft?.kind else app.state.log.running?.kind) ?: return
        val now = if (r.forEdit) app.draft?.label else app.state.log.running?.label
        val list = app.labels(kind)
        sheet(24f + 48 + (list.size + 1) * 68 + 4) { top ->
            text(if (kind == Kind.WORK) "Work on" else kind.title, left, top + 16, 24f, bold = true)
            var y = top + 48
            for (name in list) {
                val on = name == now
                box(left, y, width, 60f, 16f, if (on) look.of(kind) else look.ground)
                text(name, left + 18, y + 30, 19f, if (on) look.on(kind) else look.ink, true, max = width - 70)
                if (on) glyph(Icon.CHECK, right - 28, y + 30, 22f, look.on(kind))
                tap(left, y, width, 60f, name, on) { app.label(if (on) null else name) }
                y += 68
            }
            box(left, y, width, 60f, 16f, look.empty)
            box(left + 2, y + 2, width - 4, 56f, 14f, look.card)
            text("New label", left + 18, y + 30, 19f, look.quiet)
            tap(left, y, width, 60f, "New label") { app.newLabel() }
        }
    }

    // Past

    private fun month(d: LocalDate, style: TextStyle) = d.month.getDisplayName(style, Locale.ENGLISH)

    private fun past(r: Route.Past) {
        val stats = Stats(days)
        val p = stats.period(r.span, r.back)
        val title = when (r.span) {
            Span.WEEK -> if (r.back == 0) "This week" else if (r.back == 1) "Last week" else "${p.first.dayOfMonth} ${month(p.first, TextStyle.SHORT)} to ${p.last.dayOfMonth} ${month(p.last, TextStyle.SHORT)}"
            Span.MONTH -> month(p.first, TextStyle.FULL) + if (p.first.year != days.today.year) " ${p.first.year}" else ""
            Span.YEAR -> "${p.first.year}"
        }
        header(title)
        val cy = topInset + 24
        val older = p.first > stats.began
        if (older) {
            glyph(Icon.BACK, right - 56, cy, 24f, look.ink)
            tap(right - 80, cy - 24, 48f, 48f, "Earlier") { app.go(r.copy(back = r.back + 1)) }
        }
        if (older || r.back > 0) glyph(Icon.NEXT, right - 12, cy, 24f, if (r.back > 0) look.ink else look.empty)
        if (r.back > 0) {
            tap(right - 32, cy - 24, 48f, 48f, "Later") { app.go(r.copy(back = r.back - 1)) }
        }
        var y = topInset + 58
        val w = (width - 12) / 3
        Span.entries.forEachIndexed { i, s ->
            val on = s == r.span
            val x = left + i * (w + 6)
            box(x, y, w, 44f, 14f, if (on) look.ink else look.card)
            text(s.title, x + w / 2, y + 22, 17f, if (on) look.ground else look.ink, true, Align.CENTER)
            tap(x, y, w, 44f, s.title, on) { app.go(Route.Past(s, 0)) }
        }
        y += 52
        scrolling(y, bottom - 64) {
            y += 14
            text("${say.length(p.total.of(Kind.WORK))} work", left, y + 30, 56f, bold = true, max = width)
            y += 66
            y += 12
            val line = when {
                p.ahead != null && p.ahead >= MINUTE -> "${say.length(p.ahead)} ahead of ${if (r.back == 0) "last week" else "the week before"}"
                p.ahead != null && p.ahead <= -MINUTE -> "${say.length(-p.ahead)} behind ${if (r.back == 0) "last week" else "the week before"}"
                p.ahead != null -> "Level with last week"
                p.bestHour != null -> "Best hours ${say.hour(p.bestHour)} to ${say.hour((p.bestHour + 2) % 24)}"
                else -> "Your first records"
            }
            text(line, left, y, 18f, if (p.ahead != null && p.ahead < 0) look.quiet else look.workText, true, max = width)
            y += 28
            y = when (r.span) { Span.WEEK -> week(p, y); Span.MONTH -> monthGrid(p, y); Span.YEAR -> year(p, y) }
            y += 16
            if (r.span == Span.YEAR) {
                val weeks = p.days.size / 7f
                if (weeks >= 1) fact("Work a week", say.length((p.total.of(Kind.WORK) / weeks).toLong()), y).also { y += 40 }
                stats.average(p, Kind.SLEEP)?.let { fact("Sleep a night", say.length(it), y); y += 40 }
                stats.average(p, Kind.SCROLL)?.let { fact("Scrolling a day", say.length(it), y); y += 40 }
            } else if (r.span == Span.WEEK) {
                for (k in Kind.entries) {
                    dot(left, y + 17, look.of(k))
                    text(k.title, left + 30, y + 17, 18f, bold = true)
                    text(say.length(p.total.of(k)), right, y + 17, 18f, align = Align.RIGHT)
                    y += 34
                }
            }
            if (p.labels.any { it.first != "No label" }) y = labelBars(p, y + 10)
            y + 20
        }
        nav(false)
    }

    private fun fact(a: String, b: String, y: Float) {
        text(a, left, y + 20, 18f, bold = true)
        text(b, right, y + 20, 18f, align = Align.RIGHT)
    }

    private fun week(p: Period, top: Float): Float {
        val w = (width - 48) / 7
        val most = maxOf(24 * HOUR, p.days.maxOfOrNull { it.second.values.sum() } ?: 0)
        for (i in 0..6) {
            val d = p.first.plusDays(i.toLong())
            val x = left + i * (w + 8)
            val t = p.days.firstOrNull { it.first == d }?.second ?: emptyMap()
            val parts = listOf(Kind.WORK, Kind.SELF, Kind.SCROLL, Kind.SLEEP).map { t.of(it).toFloat() / most to look.of(it) }
            layer.nodes += Strip(x, top, w, 232f, 10f, listOf(1f - parts.sumOf { it.first.toDouble() }.toFloat() to look.empty) + parts, down = true)
            val on = d == days.today
            text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), x + w / 2, top + 250, 15f, if (t.isEmpty()) look.quiet else look.ink, on, Align.CENTER)
            if (t.isNotEmpty()) tap(x - 4, top, w + 8, 262f, "Open ${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}") { app.go(Route.Day(d)) }
        }
        return top + 264
    }

    private fun monthGrid(p: Period, top: Float): Float {
        val w = (width - 36) / 7
        val lead = p.first.dayOfWeek.value - 1
        val length = p.last.dayOfMonth
        val work = p.days.associate { it.first to it.second.of(Kind.WORK) }
        for (n in 1..length) {
            val d = p.first.plusDays((n - 1).toLong())
            val x = left + (lead + n - 1) % 7 * (w + 6)
            val y = top + (lead + n - 1) / 7 * 50
            val t = work[d]
            val dim = t == null || t < MINUTE
            val light = !look.dark && !dim && t!! < 130 * MINUTE
            box(x, y, w, 44f, 11f, if (dim) look.empty else look.shade(t!!))
            text("$n", x + w / 2, y + 22, 16f, if (dim) look.quiet else if (light) Look.DARK else Look.WHITE, !dim, Align.CENTER)
            if (t != null) tap(x, y, w, 44f, "Open $n, ${say.length(t)} work") { app.go(Route.Day(d)) }
        }
        return top + ((lead + length - 1) / 7 + 1) * 50
    }

    private fun year(p: Period, top: Float): Float {
        val w = (width - 55) / 12
        val sums = (1..12).map { m -> p.days.filter { it.first.monthValue == m }.sumOf { it.second.of(Kind.WORK) } }
        val most = maxOf(sums.max(), HOUR)
        val best = sums.indexOf(sums.max())
        sums.forEachIndexed { i, s ->
            val x = left + i * (w + 5)
            val h = maxOf(6f, 190f * s / most)
            box(x, top + 216 - h, w, h, minOf(7f, h / 2), if (s < MINUTE) look.empty else if (i == best) look.work else look.shade(100 * MINUTE))
            if (s >= HOUR) text("${s / HOUR}", x + w / 2, top + 206 - h, 14f, bold = true, align = Align.CENTER)
            text("JFMAMJJASOND"[i].toString(), x + w / 2, top + 232, 14f, look.quiet, align = Align.CENTER)
            if (s >= MINUTE) {
                val back = (days.today.year - p.first.year) * 12 + days.today.monthValue - (i + 1)
                tap(x - 2, top, w + 5, 244f, "Open ${p.first.plusMonths(i.toLong()).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}") { app.go(Route.Past(Span.MONTH, back)) }
            }
        }
        return top + 244
    }

    private fun labelBars(p: Period, top: Float): Float {
        var y = top
        val most = p.labels.first().second
        val name = width * .28f
        for ((s, t) in p.labels.take(6)) {
            text(s, left, y + 17, 18f, bold = true, max = name - 8)
            val room = width - name - 84
            box(left + name, y + 8, maxOf(6f, room * t / most), 18f, 6f, look.work)
            text(say.length(t), right, y + 17, 18f, align = Align.RIGHT)
            y += 34
        }
        return y
    }

    // Settings

    private class Row(val name: String, val value: String? = null, val color: Int? = null, val on: Boolean? = null, val act: () -> Unit)

    private fun group(top: Float, vararg rows: Row): Float {
        box(left, top, width, rows.size * 60f + 8, 22f, look.card)
        rows.forEachIndexed { i, r ->
            val cy = top + 4 + i * 60 + 30
            text(r.name, left + 18, cy, 19f, r.color ?: look.ink, true, max = width * .6f)
            if (r.on != null) {
                box(right - 70, cy - 15, 52f, 30f, 10f, if (r.on) look.work else look.off)
                box(right - if (r.on) 44f else 66f, cy - 11, 22f, 22f, 7f, Look.WHITE)
            } else if (r.value != null) {
                text(r.value, right - 18, cy, 19f, look.quiet, align = Align.RIGHT, max = width * .5f)
            }
            tap(left, cy - 30, width, 60f, if (r.value.isNullOrEmpty()) r.name else "${r.name}, ${r.value}", r.on, r.act)
        }
        return top + rows.size * 60 + 8 + 14
    }

    private fun minutes(m: Int) = if (m == 0) "Off" else "$m min"

    private fun settings() {
        val s = app.state
        val top = header("Settings", back = true)
        scrolling(top, scene.h) {
            var y = top + 14
            y = group(
                y,
                Row("Scrolling apps", if (app.hasAccess) "${s.apps.count { it.picked }}" else "Off") { app.go(Route.Apps) },
                Row("Scroll nudge", minutes(s.prefs.nudge)) { app.nextNudge() },
            )
            y = group(
                y,
                Row("Bedtime", say.clock(s.prefs.bed)) { app.pickBed() },
                Row("Long work", minutes(s.prefs.long)) { app.nextLong() },
            )
            y = group(
                y,
                Row("Backup", if (s.backup.error != null) "Needs you" else if (s.backup.last > 0) ago(s.backup.last) else "Off") { app.go(Route.BackupPage) },
                Row("Export") { app.export() },
            )
            y = group(y, Row("Delete everything", color = look.scrollText) { app.deleteAll() })
            text("Version ${app.version}", left + width / 2, y + 6, 15f, look.quiet, align = Align.CENTER)
            y + 30 + (scene.h - bottom)
        }
    }

    private fun ago(t: Long): String = when (daysBetween(days.dateOf(t), days.dateOf(app.now))) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> days.dateOf(t).let { "${it.dayOfMonth} ${month(it, TextStyle.SHORT)}" }
    }

    private fun backup() {
        val top = header("Backup", back = true)
        scrolling(top, scene.h) { backupBody(top + 14) + (scene.h - bottom) + 8 }
    }

    private fun backupBody(top: Float): Float {
        val b = app.state.backup
        var y = top
        val bad = b.error != null
        val on = b.account != null && b.last > 0 && !bad
        val color = if (bad) look.scroll else if (on) look.work else look.card
        val ink = if (bad) Look.DARK else if (on) Look.WHITE else look.ink
        box(left, y, width, 210f, 22f, color)
        glyph(Icon.CLOUD, left + 44, y + 44, 44f, ink)
        val big = app.busy ?: if (bad) "Not backed up" else if (on) "Safe in your Drive" else "Keep your history"
        text(big, left + 22, y + 140, 32f, ink, true, max = width - 44)
        val small = b.error ?: if (b.last > 0) "${ago(b.last)}, ${say.clock(b.last)}" else "A copy in your own Google Drive."
        text(small, left + 22, y + 174, 18f, ink, max = width - 44)
        y += 224
        if (b.account == null) {
            button("Choose Google account", left, y, width, look.work, Look.WHITE) { app.signIn() }
            return y + 56
        }
        y = group(
            y,
            Row("Every night", on = b.nightly) { app.nightly() },
            Row("Account", b.account) { app.signIn() },
        )
        y = group(
            y,
            Row("Back up now", color = look.workText) { app.backUp() },
            Row("Restore", color = look.workText) { app.restore() },
        )
        return y + para("Your whole history, in a private app folder.", left + 18, y, 17f, look.quiet, max = width - 36)
    }

    // First run

    private fun welcome() {
        var y = topInset + 4
        box(left, y, 56f, 56f, 13f, look.work)
        glyph(Icon.MARK_A, left + 28, y + 28, 46f, Look.WHITE)
        glyph(Icon.MARK_B, left + 28, y + 28, 46f, look.self)
        y += 84
        val h = minOf(330f, bottom - y - 330)
        if (h > 60) layer.nodes += Strip(left, y, width, h, 28f, listOf(.16f to look.work, .34f to look.self, .13f to look.scroll, .37f to look.sleep))
        y += maxOf(h, 0f) + 28
        y += para("Where does your day go?", left, y, 44f, look.ink, true, leading = 45f, max = minOf(width, 330f))
        para("Work means study too.", left, y + 10, 19f, look.quiet)
        button("Start", left, bottom - 110, width, look.work, Look.WHITE) { app.go(Route.Apps) }
        quiet("Restore from Drive", left + width / 2, bottom - 48) { app.welcome(); app.go(Route.Today); app.go(Route.BackupPage) }
    }

    private fun apps() {
        val first = !app.state.welcomed
        var y = if (first) topInset + 12 else header("Scrolling apps", back = true) + 8
        if (first) y += para("Where do you scroll?", left, y, 36f, look.ink, true, leading = 40f) + 10
        y += para("Waypoint sees which app is open. Never what is in it.", left, y, 19f, look.quiet)
        // The first run always needs a way on, also when access is still there from before.
        val needs = first || !app.hasAccess
        scrolling(y + 4, if (needs) bottom - 124 else scene.h) {
            var z = y + 14
            if (app.state.apps.isEmpty()) z += para("No apps found.", left, z, 19f, look.quiet)
            else {
                val (near, rest) = app.state.apps.partition { it.picked || it.likely }
                fun rows(l: List<ScrollApp>) = l.map { a -> Row(a.name, color = if (a.picked) look.work else null, on = a.picked) { app.toggleApp(a.id) } }.toTypedArray()
                if (near.isNotEmpty()) z = group(z, *rows(near))
                if (rest.isNotEmpty()) z = if (app.allApps || near.isEmpty()) group(z, *rows(rest)) else group(z, Row("All apps", "${rest.size}") { app.showAllApps() })
            }
            z + (scene.h - bottom)
        }
        if (needs) {
            button("Allow", left, bottom - 110, width, look.work, Look.WHITE) { if (first) app.allow() else app.access() }
            if (first) quiet("Not now", left + width / 2, bottom - 48) { app.skip() }
        }
    }
}
