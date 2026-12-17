package com.khoryz666.waypoint

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Bundle
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.view.animation.PathInterpolator
import android.widget.OverScroller
import com.khoryz666.waypoint.core.App
import com.khoryz666.waypoint.core.Route
import com.khoryz666.waypoint.core.ui.*

/** Shows the scene, passes on touches, and tells screen readers what is there. */
class SceneView(c: Context, private val app: App) : View(c) {
    private val paint = Paint(c)
    private val look = Paint.look(c)
    // Large text grows the whole page, so nothing is cut off.
    private val scale = resources.displayMetrics.density * resources.configuration.fontScale.coerceIn(1f, 1.3f)
    private var top = 0f
    private var bottom = 0f
    private var scene: Scene? = null
    private var from: Map<String, Node> = emptyMap()
    private var progress = 1f
    private var route: Route? = null
    private val offsets = HashMap<Route, Float>()
    private var offset = 0f
    private var glider: ValueAnimator? = null
    private var acting = false

    private val scroller = OverScroller(c)
    private var speed: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var pressed: Tap? = null
    private var drag: Drag? = null
    private var moving = false
    private val slop = ViewConfiguration.get(c).scaledTouchSlop / scale

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    @Suppress("DEPRECATION")
    override fun onApplyWindowInsets(i: WindowInsets): WindowInsets {
        top = i.systemWindowInsetTop / scale
        bottom = i.systemWindowInsetBottom / scale
        redraw(false)
        return i
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = redraw(false)

    /** Draws the state as it is now. On the same page, blocks glide to their new place. */
    fun redraw(glide: Boolean = true) {
        // One tap may change several things. They show together.
        if (acting || width == 0 || height == 0) return
        val old = scene
        val now = app.route
        val page = app.stack.last { it !is Route.Edit && it !is Route.Labels }
        val fresh = Screens(app, paint, look, DateFormat.is24HourFormat(context)).draw(width / scale, height / scale, top, bottom)
        if (page != route) {
            route?.let { offsets[it] = offset }
            scroller.forceFinished(true)
            // Going back returns to the same spot. Going on starts at the top.
            offset = if (now == page) offsets.remove(page) ?: 0f else offset
            route = page
        }
        scene = fresh
        offset = offset.coerceIn(0f, reach(fresh))
        val before = if (glide && old != null) old.layers.flatMap { it.nodes }.filter { it.key != null }.associateBy { it.key!! } else emptyMap()
        val changed = before.isNotEmpty() && fresh.layers.any { l -> l.nodes.any { n -> before[n.key]?.let { moved(it, n) } == true } }
        if (changed) {
            glider?.cancel()
            from = before
            glider = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 260
                interpolator = PathInterpolator(.2f, .8f, .2f, 1f)
                addUpdateListener { progress = it.animatedValue as Float; invalidate() }
                start()
            }
        } else if (glider?.isRunning != true) {
            progress = 1f
        }
        invalidate()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }

    private fun moved(a: Node, b: Node) = a is Box && b is Box && (a.y != b.y || a.h != b.h)

    private fun reach(s: Scene) = s.scroll?.let { (it.top + it.height - minOf(it.bottom, s.h)).coerceAtLeast(0f) } ?: 0f

    override fun onDraw(canvas: Canvas) {
        val s = scene ?: return
        canvas.drawColor(s.background)
        canvas.scale(scale, scale)
        for (l in s.layers) {
            canvas.save()
            if (l === s.scroll) {
                canvas.clipRect(0f, l.top, s.w, minOf(l.bottom, s.h))
                canvas.translate(0f, -offset)
            }
            for (n in l.nodes) {
                paint.draw(canvas, if (progress < 1f && n.key != null) glide(from[n.key!!], n, progress) else n)
                val p = pressed
                if (p != null && !moving && n is Box && n.x == p.x && n.y == p.y && n.w == p.w && n.h == p.h) paint.draw(canvas, n.copy(color = 0x1A000000, key = null))
            }
            canvas.restore()
        }
    }

    // Touch

    /** Layers a finger can reach, front first, with touch in their own coordinates. */
    private fun <T> hit(find: (Layer, Float) -> T?, y: Float): T? {
        val s = scene ?: return null
        for (l in s.layers.asReversed()) {
            if (l !== s.scroll) find(l, y)?.let { return it }
            else if (y >= l.top && y < l.bottom) find(l, y + offset)?.let { return it }
            if (l.modal) return null
        }
        return null
    }

    private fun scrolls(y: Float): Boolean {
        val s = scene ?: return false
        val l = s.scroll ?: return false
        return s.layers.none { it.modal } && y >= l.top && y < l.bottom && reach(s) > 0
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x / scale
        val y = e.y / scale
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scroller.forceFinished(true)
                downX = x; downY = y; lastY = y; moving = false
                drag = hit({ l, ly -> l.drags.filter { x >= it.x && x < it.x + it.w && ly >= it.y && ly < it.y + it.h }.minByOrNull { kotlin.math.abs(it.x + it.w / 2 - x) } }, y)
                pressed = if (drag != null) null else hit({ l, ly -> l.taps.lastOrNull { it.has(x, ly) } }, y)
                speed = VelocityTracker.obtain()
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val d = drag
                if (d != null) {
                    val before = app.draft
                    d.move(x)
                    if (app.draft != before) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        redraw(false)
                    }
                } else {
                    if (!moving && kotlin.math.hypot(x - downX, y - downY) > slop) { moving = true; lastY = y; invalidate() }
                    if (moving && scrolls(downY)) {
                        offset = (offset + lastY - y).coerceIn(0f, reach(scene!!))
                        lastY = y
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                val t = pressed
                if (t != null && !moving) {
                    playSoundEffect(SoundEffectConstants.CLICK)
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    run(t)
                } else if (moving && scrolls(downY)) {
                    speed?.computeCurrentVelocity(1000)
                    scroller.fling(0, offset.toInt(), 0, (-(speed?.yVelocity ?: 0f) / scale).toInt(), 0, 0, 0, reach(scene!!).toInt())
                    postInvalidateOnAnimation()
                }
                release()
            }
            MotionEvent.ACTION_CANCEL -> release()
        }
        speed?.addMovement(e)
        return true
    }

    private fun release() {
        pressed = null
        drag = null
        speed?.recycle()
        speed = null
        invalidate()
    }

    private fun run(t: Tap) {
        acting = true
        try { t.act() } finally { acting = false }
        redraw()
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            offset = scroller.currY.toFloat()
            postInvalidateOnAnimation()
        }
    }

    // Screen readers see every control and every line of text that is not part of one.

    private class Seen(val rect: Rect, val label: String, val tap: Tap?)

    private fun seen(): List<Seen> {
        val s = scene ?: return emptyList()
        val front = s.layers.indexOfLast { it.modal }.coerceAtLeast(0)
        return s.layers.drop(front).flatMap { l ->
            val dy = if (l === s.scroll) offset else 0f
            fun rect(x: Float, y: Float, w: Float, h: Float) = Rect((x * scale).toInt(), ((y - dy) * scale).toInt(), ((x + w) * scale).toInt(), ((y - dy + h) * scale).toInt())
            val words = l.nodes.filterIsInstance<Words>().filter { n -> l.taps.none { it.label.isNotEmpty() && it.has(n.x.coerceAtMost(s.w - 21), n.y) } }.map { n ->
                val w = paint.width(n.text, n.size, n.bold)
                val x = when (n.align) { Align.LEFT -> n.x; Align.CENTER -> n.x - w / 2; Align.RIGHT -> n.x - w }
                Seen(rect(x, n.y - n.size * .7f, w, n.size * 1.4f), n.text, null)
            }
            words + l.taps.filter { it.label.isNotEmpty() }.map { Seen(rect(it.x, it.y, it.w, it.h), it.label, it) }
        }.filter { it.rect.bottom > 0 && it.rect.top < height }.sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
    }

    private var reading = -1

    private val provider = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(id: Int): AccessibilityNodeInfo? {
            val all = seen()
            if (id == HOST_VIEW_ID) return AccessibilityNodeInfo.obtain(this@SceneView).also { n ->
                onInitializeAccessibilityNodeInfo(n)
                all.indices.forEach { n.addChild(this@SceneView, it) }
                if (scene?.let { reach(it) > 0 } == true) {
                    n.isScrollable = true
                    n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
                    n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
                }
            }
            val s = all.getOrNull(id) ?: return null
            return AccessibilityNodeInfo.obtain(this@SceneView, id).apply {
                packageName = context.packageName
                className = if (s.tap != null) "android.widget.Button" else "android.widget.TextView"
                setParent(this@SceneView)
                contentDescription = s.label
                isEnabled = true
                isVisibleToUser = true
                s.tap?.on?.let { isSelected = it }
                val at = IntArray(2).also { getLocationOnScreen(it) }
                @Suppress("DEPRECATION") setBoundsInParent(s.rect)
                setBoundsInScreen(Rect(s.rect).apply { offset(at[0], at[1]) })
                isFocusable = true
                isAccessibilityFocused = reading == id
                addAction(if (reading == id) AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS else AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS)
                if (s.tap != null) { isClickable = true; addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK) }
            }
        }

        override fun performAction(id: Int, action: Int, args: Bundle?): Boolean {
            if (id == HOST_VIEW_ID) {
                val step = when (action) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> height / scale / 2
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -height / scale / 2
                    else -> return performAccessibilityAction(action, args)
                }
                offset = (offset + step).coerceIn(0f, scene?.let { reach(it) } ?: 0f)
                redraw(false)
                return true
            }
            when (action) {
                AccessibilityNodeInfo.ACTION_CLICK -> run(seen().getOrNull(id)?.tap ?: return false)
                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> { reading = id; tell(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED) }
                AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> { reading = -1; tell(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED) }
                else -> return false
            }
            return true
        }
    }

    private fun tell(id: Int, type: Int) {
        val e = AccessibilityEvent.obtain(type)
        e.packageName = context.packageName
        e.setSource(this, id)
        parent?.requestSendAccessibilityEvent(this, e)
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = provider

    override fun dispatchHoverEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_HOVER_EXIT) return super.dispatchHoverEvent(e)
        val id = seen().indexOfLast { it.rect.contains(e.x.toInt(), e.y.toInt()) }
        if (id < 0) return super.dispatchHoverEvent(e)
        if (id != reading) tell(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        return true
    }
}
