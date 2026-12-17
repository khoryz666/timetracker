package com.khoryz666.waypoint

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.View
import android.widget.RemoteViews
import com.khoryz666.waypoint.core.*

/** Three sizes: the day with buttons, only the buttons, and one big Work button. */
object Widgets {
    private class Cell(val kind: Kind, val box: Int, val icon: Int, val text: Int, val on: Int)

    private val cells = listOf(
        Cell(Kind.WORK, R.id.work, R.id.work_icon, R.id.work_text, R.drawable.cell_work),
        Cell(Kind.SELF, R.id.self, R.id.self_icon, R.id.self_text, R.drawable.cell_self),
        Cell(Kind.SLEEP, R.id.sleep, R.id.sleep_icon, R.id.sleep_text, R.drawable.cell_sleep),
    )

    fun update(c: Context) {
        val m = AppWidgetManager.getInstance(c) ?: return
        fun each(type: Class<*>, make: () -> RemoteViews) {
            val ids = m.getAppWidgetIds(ComponentName(c, type))
            if (ids.isNotEmpty()) m.updateAppWidget(ids, make())
        }
        each(WideWidget::class.java) { buttons(c, R.layout.widget_wide).apply { setImageViewBitmap(R.id.strip, Paint.strip(c, c.hub.app.days(), 960, 120, 36f)) } }
        each(SlimWidget::class.java) { buttons(c, R.layout.widget_slim) }
        each(SmallWidget::class.java) { small(c) }
        TileService.requestListeningState(c, ComponentName(c, WorkTile::class.java))
    }

    private fun onColor(c: Context, k: Kind) = c.getColor(if (k == Kind.SELF) R.color.dark else R.color.white)

    private fun buttons(c: Context, layout: Int): RemoteViews {
        val app = c.hub.app
        val run = app.state.log.running
        val v = RemoteViews(c.packageName, layout)
        v.setOnClickPendingIntent(android.R.id.background, android.app.PendingIntent.getActivity(c, 0, c.hub.open(), android.app.PendingIntent.FLAG_IMMUTABLE))
        for (x in cells) {
            val on = run?.kind == x.kind
            v.setInt(x.box, "setBackgroundResource", if (on) x.on else R.drawable.cell)
            v.setInt(x.icon, "setColorFilter", if (on) onColor(c, x.kind) else c.getColor(when (x.kind) { Kind.WORK -> R.color.work_icon; Kind.SELF -> R.color.self_icon; else -> R.color.sleep_icon }))
            v.setTextColor(x.text, if (on) onColor(c, x.kind) else c.getColor(R.color.ink))
            v.setTextViewText(x.text, if (on) Notes.say(c).length(app.now - run.start) else x.kind.title)
            v.setContentDescription(x.box, if (on) "Stop ${x.kind.title}" else "Start ${x.kind.title}")
            v.setOnClickPendingIntent(x.box, Act.intent(c, if (on) Act.STOP else x.kind.name))
        }
        return v
    }

    private fun small(c: Context): RemoteViews {
        val app = c.hub.app
        val run = app.state.log.running
        val say = Notes.say(c)
        val v = RemoteViews(c.packageName, R.layout.widget_small)
        val kind = run?.kind ?: Kind.WORK
        val ink = if (run == null) c.getColor(R.color.ink) else onColor(c, kind)
        val days = app.days()
        v.setInt(android.R.id.background, "setBackgroundResource", when (run?.kind) {
            Kind.WORK -> R.drawable.card_work
            Kind.SELF -> R.drawable.card_self
            Kind.SLEEP -> R.drawable.card_sleep
            else -> R.drawable.card
        })
        v.setTextViewText(R.id.title, kind.title)
        v.setTextViewText(R.id.big, if (run == null) say.length(days.totals(days.today).of(Kind.WORK)) else say.length(app.now - run.start))
        v.setTextViewText(R.id.text, if (run == null) "Tap to start" else run.label ?: "Tap to stop")
        for (id in listOf(R.id.title, R.id.big, R.id.text)) v.setTextColor(id, ink)
        v.setImageViewResource(R.id.icon, if (run == null) R.drawable.ic_work else R.drawable.ic_stop)
        v.setInt(R.id.icon, "setColorFilter", ink)
        v.setContentDescription(android.R.id.background, if (run == null) "Start Work" else "Stop ${kind.title}")
        v.setOnClickPendingIntent(android.R.id.background, Act.intent(c, if (run == null) Act.WORK else Act.STOP))
        return v
    }
}

abstract class AnyWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = Widgets.update(c)
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: android.os.Bundle?) = Widgets.update(c)
}
class WideWidget : AnyWidget()
class SlimWidget : AnyWidget()
class SmallWidget : AnyWidget()

/** Work on, work off, from quick settings. */
class WorkTile : TileService() {
    override fun onStartListening() = draw()

    override fun onClick() {
        hub.app.tap(Kind.WORK)
        Beat.start(this)
        draw()
    }

    private fun draw() {
        val tile = qsTile ?: return
        val run = hub.app.state.log.running?.takeIf { it.kind == Kind.WORK }
        tile.state = if (run != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Work"
        tile.subtitle = if (run != null) "Since ${Notes.say(this).clock(run.start)}" else "Off"
        tile.updateTile()
    }
}
