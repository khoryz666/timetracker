package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.llm.ChatRequest
import com.khoryz666.waypoint.llm.DeepSeekClient
import com.khoryz666.waypoint.llm.Part
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareGateTest {
    private val server = MockWebServer().apply { start() }

    @After fun tearDown() = server.shutdown()

    @Test
    fun `explicit and unsure distress lines open the hard day screen`() {
        listOf("I want to die", "saya nak mati", "我想死", "I can't go on", "撑不下去").forEach {
            assertTrue(it, CareGate.shouldOpenHardDay(it))
            assertFalse(it, CareGate.allowsAi(it))
        }
        assertEquals(CareDecision.CLEAR, CareGate.decide("this bug is killing me"))
        assertTrue(CareGate.allowsAi("this bug is killing me"))
        assertTrue(CareGate.allowsAi("slept 7h 10m"))
    }

    @Test
    fun `a distress message makes zero network requests`() = runTest {
        val client = DeepSeekClient({ "sk-test" }, server.url("").toString().trimEnd('/'), backoffMs = 1)
        val blocked = mutableListOf<String>()
        val result = CareGate.guard("I want to die", onHardDay = { blocked += it }) {
            client.complete(ChatRequest("deepseek-flash", "system", listOf(Part.Text("I want to die")), 200))
        }
        assertNull(result)
        assertEquals(listOf("I want to die"), blocked)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `a clear message passes the guard and reaches the network once`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"model":"deepseek-flash","choices":[{"message":{"content":"ok"}}],
                   "usage":{"prompt_cache_hit_tokens":1,"prompt_cache_miss_tokens":2,"completion_tokens":3}}""",
            ),
        )
        val client = DeepSeekClient({ "sk-test" }, server.url("").toString().trimEnd('/'), backoffMs = 1)
        val result = DistressGuard.guard("this bug is killing me") {
            client.complete(ChatRequest("deepseek-flash", "system", listOf(Part.Text("this bug is killing me")), 200))
        }
        assertNotNull(result)
        assertEquals(1, server.requestCount)
        assertTrue(server.takeRequest().body.readUtf8().contains("this bug is killing me"))
    }
}
