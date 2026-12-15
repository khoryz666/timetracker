package com.khoryz666.waypoint.llm

import com.khoryz666.waypoint.fakes.testSettings
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AiClientTest {
    @get:Rule val tmp = TemporaryFolder()
    private var server: MockWebServer? = null

    @After fun tearDown() {
        runCatching { server?.shutdown() }
    }

    private fun startServer(): MockWebServer = MockWebServer().also {
        it.start()
        server = it
    }

    private fun completion(content: String) = MockResponse().setBody(
        """{"model":"deepseek-flash","choices":[{"message":{"content":${JsonPrimitive(content)}}}],
           "usage":{"prompt_cache_hit_tokens":5,"prompt_cache_miss_tokens":6,"completion_tokens":7}}""",
    )

    private suspend fun TestScope.ai(
        key: String? = "sk-test",
        server: MockWebServer,
        readTimeoutMs: Long = 60_000,
        readKey: suspend () -> String? = { key },
    ): DeepSeekAiClient {
        val settings = testSettings(backgroundScope, tmp.root)
        val client = DeepSeekClient(readKey, server.url("").toString().trimEnd('/'), backoffMs = 1, readTimeoutMs = readTimeoutMs)
        return DeepSeekAiClient(client, settings)
    }

    @Test
    fun `no key maps to NO_KEY without calling the network`() = runTest {
        val server = startServer()
        val ai = ai(key = null, server = server) { null }
        val result = ai.complete("system", "user")
        assertEquals(AiError.NO_KEY, (result as AiResult.Err).error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `blank key on testKey maps to NO_KEY without calling the network`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        val result = ai.testKey("   ")
        assertEquals(AiError.NO_KEY, (result as AiResult.Err).error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `401 402 and 403 map to INVALID_KEY`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        for (code in listOf(401, 402, 403)) {
            server.enqueue(MockResponse().setResponseCode(code))
            val result = ai.complete("system", "user")
            assertEquals("HTTP $code", AiError.INVALID_KEY, (result as AiResult.Err).error)
        }
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `testKey sends the trimmed key and maps 401 to INVALID_KEY`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        server.enqueue(MockResponse().setBody("""{"data":[{"id":"deepseek-flash"}]}"""))
        assertEquals(AiResult.Ok(Unit), ai.testKey("  sk-typed  "))
        assertEquals("Bearer sk-typed", server.takeRequest().getHeader("Authorization"))
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(AiError.INVALID_KEY, (ai.testKey("sk-typed") as AiResult.Err).error)
    }

    @Test
    fun `429 maps to RATE_LIMIT after retries`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        repeat(4) { server.enqueue(MockResponse().setResponseCode(429)) }
        val result = ai.complete("system", "user")
        assertEquals(AiError.RATE_LIMIT, (result as AiResult.Err).error)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `5xx maps to NETWORK after retries`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        repeat(4) { server.enqueue(MockResponse().setResponseCode(503)) }
        val result = ai.complete("system", "user")
        assertEquals(AiError.NETWORK, (result as AiResult.Err).error)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `timeout maps to NETWORK`() = runTest {
        val server = startServer()
        val ai = ai(server = server, readTimeoutMs = 100)
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val result = ai.complete("system", "user")
        assertEquals(AiError.NETWORK, (result as AiResult.Err).error)
    }

    @Test
    fun `connection refused maps to NETWORK`() = runTest {
        val server = startServer()
        val url = server.url("").toString().trimEnd('/')
        server.shutdown()
        val settings = testSettings(backgroundScope, tmp.root)
        val client = DeepSeekClient({ "sk-test" }, url, backoffMs = 1)
        val ai = DeepSeekAiClient(client, settings)
        val result = ai.complete("system", "user")
        assertEquals(AiError.NETWORK, (result as AiResult.Err).error)
    }

    @Test
    fun `malformed response body and empty content map to BAD_RESPONSE`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        server.enqueue(MockResponse().setBody("{not json"))
        assertEquals(AiError.BAD_RESPONSE, (ai.complete("system", "user") as AiResult.Err).error)
        server.enqueue(completion("   "))
        assertEquals(AiError.BAD_RESPONSE, (ai.complete("system", "user") as AiResult.Err).error)
    }

    @Test
    fun `valid JSON content decodes strictly and wrong schema is BAD_RESPONSE`() = runTest {
        val server = startServer()
        val ai = ai(server = server)
        server.enqueue(completion("""{"narrative":"You did 2 steps."}"""))
        val ok = ai.complete("system", "user", json = true) as AiResult.Ok
        assertEquals(
            AiResult.Ok(ReviewOutput(narrative = "You did 2 steps.")),
            ok.decodeAiJson(ReviewOutput.serializer()),
        )
        server.enqueue(completion("""{"narrative":"ok","extra":1}"""))
        val wrongSchema = (ai.complete("system", "user", json = true) as AiResult.Ok)
            .decodeAiJson(ReviewOutput.serializer())
        assertEquals(AiError.BAD_RESPONSE, (wrongSchema as AiResult.Err).error)
        server.enqueue(completion("not json"))
        val prose = (ai.complete("system", "user", json = true) as AiResult.Ok)
            .decodeAiJson(ReviewOutput.serializer())
        assertEquals(AiError.BAD_RESPONSE, (prose as AiResult.Err).error)
    }

    @Test
    fun `strict JSON helper rejects missing and wrong-typed fields`() {
        val missing = parseAiJson("""{}""", ReviewOutput.serializer())
        assertEquals(AiError.BAD_RESPONSE, (missing as AiResult.Err).error)
        val wrongType = parseAiJson("""{"narrative": 42}""", ReviewOutput.serializer())
        assertEquals(AiError.BAD_RESPONSE, (wrongType as AiResult.Err).error)
        val notObject = parseAiJson("""["no"]""", ReviewOutput.serializer())
        assertEquals(AiError.BAD_RESPONSE, (notObject as AiResult.Err).error)
        assertTrue((notObject as AiResult.Err).detail!!.contains("json object"))
    }
}
