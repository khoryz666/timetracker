import kotlin.system.exitProcess

/** The smallest test harness that still says what went wrong. */
object Check {
    private var passed = 0
    private val failed = ArrayList<String>()

    fun test(name: String, body: () -> Unit) {
        try { body(); passed++ } catch (e: Throwable) { failed += "$name\n    ${e.message ?: e}" }
    }

    fun <T> same(want: T, got: T, what: String = "") {
        if (want != got) throw AssertionError("$what wanted <$want> got <$got>")
    }

    fun finish() {
        failed.forEach { println("FAIL $it") }
        println("$passed passed, ${failed.size} failed")
        if (failed.isNotEmpty()) exitProcess(1)
    }
}
