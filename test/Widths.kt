import com.khoryz666.waypoint.core.ui.Ruler
import java.io.File
import java.nio.ByteBuffer

/** Measures text straight from the font files, so tests need no graphics system. */
object Widths : Ruler {
    private class Face(path: String) {
        private val b = ByteBuffer.wrap(File(path).readBytes())
        private val tables = (0 until b.getShort(4)).associate { i ->
            val at = 12 + i * 16
            String(ByteArray(4) { b.get(at + it) }) to b.getInt(at + 8)
        }
        private fun u(at: Int) = b.getShort(at).toInt() and 0xFFFF
        private val unit = u(tables["head"]!! + 18)
        private val metrics = u(tables["hhea"]!! + 34)
        private val glyphs = HashMap<Char, Int>()

        init {
            val cmap = tables["cmap"]!!
            val sub = (0 until u(cmap + 2)).map { cmap + b.getInt(cmap + 4 + it * 8 + 4) }.first { u(it) == 4 }
            val n = u(sub + 6) / 2
            for (i in 0 until n) {
                val end = u(sub + 14 + i * 2)
                val start = u(sub + 16 + n * 2 + i * 2)
                val delta = u(sub + 16 + n * 4 + i * 2)
                val slot = sub + 16 + n * 6 + i * 2
                for (c in start..end) if (c != 0xFFFF) {
                    val g = if (u(slot) == 0) c + delta else u(slot + u(slot) + (c - start) * 2).let { if (it == 0) 0 else it + delta }
                    glyphs[c.toChar()] = g and 0xFFFF
                }
            }
        }

        fun width(s: String, size: Float) = s.sumOf { c -> u(tables["hmtx"]!! + minOf(glyphs[c] ?: 0, metrics - 1) * 4) } * size / unit
    }

    private val faces = listOf("medium", "bold").map { Face("assets/gabarito-$it.ttf") }
    override fun width(text: String, size: Float, bold: Boolean) = faces[if (bold) 1 else 0].width(text, size)
}
