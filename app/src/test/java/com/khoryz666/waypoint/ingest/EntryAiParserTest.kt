package com.khoryz666.waypoint.ingest

import com.khoryz666.waypoint.data.ApiProblem
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.LocalEntryParser
import com.khoryz666.waypoint.domain.ParseResult
import com.khoryz666.waypoint.fakes.testSettings
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.DeepSeekAiClient
import com.khoryz666.waypoint.llm.DeepSeekClient
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.LocalDateTime

class EntryAiParserTest {
    @get:Rule val tmp = TemporaryFolder()
    private var server: MockWebServer? = null
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 20, 0))
    private val localParser = LocalEntryParser(clock)

    @After fun tearDown() {
        runCatching { server?.shutdown() }
    }

    private class Env(val settings: SettingsStore, val parser: EntryAiParser, val server: MockWebServer)

    private suspend fun TestScope.env(
        aiEnabled: Boolean = true,
        key: String? = "sk-test",
        apiProblem: ApiProblem? = null,
        readTimeoutMs: Long = 60_000,
    ): Env {
        val started = MockWebServer().also { it.start(); server = it }
        val settings = testSettings(backgroundScope, tmp.newFolder())
        if (key != null) settings.setApiKey(key)
        settings.update {
            it.copy(
                aiEnabled = aiEnabled,
                apiProblem = apiProblem,
                profile = it.profile.copy(currency = "MYR"),
            )
        }
        val client = DeepSeekClient(
            { settings.apiKey() },
            started.url("").toString().trimEnd('/'),
            backoffMs = 1,
            readTimeoutMs = readTimeoutMs,
        )
        val ai = DeepSeekAiClient(client, settings)
        return Env(settings, EntryAiParser(ai, clock) { settings.current() }, started)
    }

    private fun completion(content: String) = MockResponse().setBody(
        """{"model":"deepseek-flash","choices":[{"message":{"content":${JsonPrimitive(content)}}}],
           "usage":{"prompt_cache_hit_tokens":5,"prompt_cache_miss_tokens":6,"completion_tokens":7}}""",
    )

    @Test
    fun `confident local entry never calls AI`() = runTest {
        val e = env()
        val local = localParser.parse("lunch RM 9.50")
        assertTrue(local is ParseResult.Confident)
        assertEquals(EntryAiOutcome.Skipped, e.parser.parse(local))
        assertEquals(0, e.server.requestCount)
    }

    @Test
    fun `uncertain or unparsed entry with AI off or no key makes zero requests`() = runTest {
        val off = env(aiEnabled = false)
        assertEquals(EntryAiOutcome.Skipped, off.parser.parse(localParser.parse("bus 3")))
        assertEquals(EntryAiOutcome.Skipped, off.parser.parse(localParser.parse("asdf qwer")))
        assertEquals(0, off.server.requestCount)

        val noKey = env(aiEnabled = true, key = null)
        assertEquals(EntryAiOutcome.Skipped, noKey.parser.parse(localParser.parse("asdf qwer")))
        assertEquals(0, noKey.server.requestCount)

        val problem = env(aiEnabled = true, apiProblem = ApiProblem.KEY_INVALID)
        assertEquals(EntryAiOutcome.Skipped, problem.parser.parse(localParser.parse("asdf qwer")))
        assertEquals(0, problem.server.requestCount)
    }

    @Test
    fun `distress match skips AI and signals hard day with zero requests`() = runTest {
        val e = env()
        var hardDay = 0
        val local = localParser.parse("I want to die")
        val outcome = e.parser.parse(local) { hardDay++ }
        assertTrue(outcome is EntryAiOutcome.HardDay)
        assertEquals(1, hardDay)
        assertEquals(0, e.server.requestCount)
        // A Confident local result is never passed to the AI fallback.
        var again = 0
        val confidentRaw = ParseResult.Confident("slept 8h", com.khoryz666.waypoint.domain.EntryDraft(EntryType.SLEEP, minutes = 480))
        assertTrue(e.parser.parse(confidentRaw) { again++ } is EntryAiOutcome.Skipped)
        assertEquals(0, again)
    }

    @Test
    fun `valid AI json fills a draft for the confirm card and sends minimal prompt`() = runTest {
        val e = env()
        e.server.enqueue(completion("""{"type":"spending","amountMinor":3250,"note":"dinner","date":"2026-12-14"}"""))
        val outcome = e.parser.parse(localParser.parse("dinner yesterday"))
        val entry = (outcome as EntryAiOutcome.Entry).draft
        assertEquals(EntryType.SPENDING, entry.type)
        assertEquals(3250L, entry.amountMinor)
        assertEquals("dinner", entry.note)
        assertEquals(LocalDate.of(2026, 12, 14), entry.date)

        val sent = e.server.takeRequest()
        val body = sent.body.readUtf8()
        assertTrue(body.contains("\"response_format\":{\"type\":\"json_object\"}"))
        assertTrue(body.contains("deepseek-flash"))
        assertTrue(body.contains("json"))
        assertTrue(body.contains("2026-12-15"))
        assertTrue(body.contains("MYR"))
        assertTrue(body.contains("dinner yesterday"))
        assertFalse(body.contains("photos"))
        assertEquals("Bearer sk-test", sent.getHeader("Authorization"))
    }

    @Test
    fun `all four AI entry types validate into drafts`() = runTest {
        val e = env()
        val replies = listOf(
            """{"type":"goal","title":"publish one small game"}""",
            """{"type":"focus","title":"the game","minutes":45}""",
            """{"type":"spending","amountMinor":950,"note":"lunch","date":"2026-12-15"}""",
            """{"type":"sleep","bed":"23:00","wake":"06:30","date":"2026-12-15"}""",
        )
        for (reply in replies) e.server.enqueue(completion(reply))
        val goal = (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Entry).draft
        assertEquals(EntryType.GOAL, goal.type)
        assertEquals("publish one small game", goal.title)
        val focus = (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Entry).draft
        assertEquals(EntryType.FOCUS, focus.type)
        assertEquals(45, focus.minutes)
        val spending = (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Entry).draft
        assertEquals(950L, spending.amountMinor)
        val sleep = (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Entry).draft
        assertEquals(EntryType.SLEEP, sleep.type)
        assertEquals(450, sleep.minutes)
        assertEquals("23:00", sleep.bed)
        assertEquals("06:30", sleep.wake)
    }

    @Test
    fun `malformed json, wrong schema and unknown type map to BAD_RESPONSE`() = runTest {
        val e = env()
        val badReplies = listOf(
            "not json",
            """{"type":"goal"}""",
            """{"type":"goal","title":"x","extra":1}""",
            """{"type":"goal","title":42}""",
            """{"type":"goal","title":"x","minutes":"45"}""",
            """{"type":"exercise","title":"run"}""",
            """{"type":"spending","amountMinor":950,"date":"2026-13-40"}""",
            """{"type":"sleep","bed":"25:00","wake":"06:30"}""",
            """{"type":"sleep","bed":"23:00"}""",
        )
        for (reply in badReplies) {
            e.server.enqueue(completion(reply))
            val outcome = e.parser.parse(localParser.parse("asdf qwer"))
            assertTrue("reply: $reply -> $outcome", outcome is EntryAiOutcome.Error && outcome.error == AiError.BAD_RESPONSE)
        }
    }

    @Test
    fun `numbers outside EntryRules ranges are rejected`() = runTest {
        val e = env()
        val outOfRange = listOf(
            """{"type":"focus","title":"the game","minutes":900}""",
            """{"type":"focus","title":"the game","minutes":0}""",
            """{"type":"spending","amountMinor":0,"date":"2026-12-15"}""",
            """{"type":"spending","amountMinor":-1,"date":"2026-12-15"}""",
            """{"type":"sleep","minutes":1500}""",
            """{"type":"sleep","minutes":30}""",
            """{"type":"sleep","bed":"23:00","wake":"23:10"}""",
            """{"type":"sleep","bed":"23:00","wake":"06:30","minutes":400}""",
        )
        for (reply in outOfRange) {
            e.server.enqueue(completion(reply))
            val outcome = e.parser.parse(localParser.parse("asdf qwer"))
            assertTrue("reply: $reply -> $outcome", outcome is EntryAiOutcome.Error && outcome.error == AiError.BAD_RESPONSE)
        }
    }

    @Test
    fun `HTTP 401 maps to INVALID_KEY and 429 or 5xx map to RATE_LIMIT and NETWORK`() = runTest {
        val e = env()
        e.server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(AiError.INVALID_KEY, (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Error).error)

        repeat(4) { e.server.enqueue(MockResponse().setResponseCode(429)) }
        assertEquals(AiError.RATE_LIMIT, (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Error).error)

        repeat(4) { e.server.enqueue(MockResponse().setResponseCode(503)) }
        assertEquals(AiError.NETWORK, (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Error).error)
    }

    @Test
    fun `timeout maps to NETWORK`() = runTest {
        val e = env(readTimeoutMs = 100)
        e.server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertEquals(AiError.NETWORK, (e.parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Error).error)
    }

    @Test
    fun `connection failure maps to NETWORK`() = runTest {
        val started = MockWebServer().also { it.start(); server = it }
        val url = started.url("").toString().trimEnd('/')
        started.shutdown()
        val settings = testSettings(backgroundScope, tmp.newFolder())
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val ai = DeepSeekAiClient(DeepSeekClient({ settings.apiKey() }, url, backoffMs = 1), settings)
        val parser = EntryAiParser(ai, clock) { settings.current() }
        assertEquals(AiError.NETWORK, (parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Error).error)
    }

    @Test
    fun `blank stored key maps to NO_KEY without network`() = runTest {
        val started = MockWebServer().also { it.start(); server = it }
        val settings = testSettings(backgroundScope, tmp.newFolder())
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val client = DeepSeekClient({ null }, started.url("").toString().trimEnd('/'), backoffMs = 1)
        val parser = EntryAiParser(DeepSeekAiClient(client, settings), clock) { settings.current() }
        assertEquals(AiError.NO_KEY, (parser.parse(localParser.parse("asdf qwer")) as EntryAiOutcome.Error).error)
        assertEquals(0, started.requestCount)
    }
}
