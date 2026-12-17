package com.khoryz666.waypoint.core.ui

/** Measures text. The phone and the tests each bring their own. */
fun interface Ruler {
    fun width(text: String, size: Float, bold: Boolean): Float
}

enum class Align { LEFT, CENTER, RIGHT }

/** Things to draw. A [key] lets a node glide from one scene to the next. */
sealed interface Node { val key: String? }
data class Box(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float, val color: Int, override val key: String? = null) : Node
/** One rounded bar cut into colors, side by side or stacked. Parts are shares of the length. */
data class Strip(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float, val parts: List<Pair<Float, Int>>, val down: Boolean = false, override val key: String? = null) : Node
/** [y] is the middle of the line, so text always centers on what it stands next to. */
data class Words(val text: String, val x: Float, val y: Float, val size: Float, val bold: Boolean, val color: Int, val align: Align = Align.LEFT, override val key: String? = null) : Node
data class Glyph(val icon: Icon, val x: Float, val y: Float, val size: Float, val color: Int, override val key: String? = null) : Node

class Tap(val x: Float, val y: Float, val w: Float, val h: Float, val label: String, val on: Boolean? = null, val act: () -> Unit) {
    fun has(px: Float, py: Float) = px >= x && px < x + w && py >= y && py < y + h
}
class Drag(val x: Float, val y: Float, val w: Float, val h: Float, val label: String, val move: (Float) -> Unit)

/** A sheet of nodes. Content taller than the window scrolls. [modal] hides what is below from touch. */
class Layer(val top: Float = 0f, val bottom: Float = Float.MAX_VALUE, val modal: Boolean = false) {
    val nodes = ArrayList<Node>()
    val taps = ArrayList<Tap>()
    val drags = ArrayList<Drag>()
    var height = 0f
}

class Scene(val w: Float, val h: Float, val background: Int) {
    val layers = ArrayList<Layer>()
    /** The layer that scrolls, if any. */
    var scroll: Layer? = null
}

private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f
private fun mix(a: Int, b: Int, f: Float): Int {
    var out = 0
    for (s in intArrayOf(24, 16, 8, 0)) out = out or (mix((a ushr s and 255).toFloat(), (b ushr s and 255).toFloat(), f).toInt() shl s)
    return out
}

/** [to], seen on the way from a node with the same key. */
fun glide(from: Node?, to: Node, f: Float): Node = when {
    from is Box && to is Box -> to.copy(
        x = mix(from.x, to.x, f), y = mix(from.y, to.y, f), w = mix(from.w, to.w, f), h = mix(from.h, to.h, f), color = mix(from.color, to.color, f),
    )
    from is Words && to is Words -> to.copy(
        x = if (from.align == to.align) mix(from.x, to.x, f) else to.x, y = mix(from.y, to.y, f), size = mix(from.size, to.size, f), color = mix(from.color, to.color, f),
    )
    from is Glyph && to is Glyph -> to.copy(x = mix(from.x, to.x, f), y = mix(from.y, to.y, f), color = mix(from.color, to.color, f))
    else -> to
}
