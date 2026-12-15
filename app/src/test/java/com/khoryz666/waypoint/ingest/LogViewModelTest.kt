package com.khoryz666.waypoint.ingest

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.ApiProblem
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.fakes.testSettings
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.llm.DeepSeekAiClient
import com.khoryz666.waypoint.llm.DeepSeekClient
import com.khoryz666.waypoint.ui.log.LogViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import android.os.Looper
import org.robolectric.Shadows
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class LogViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 20, 0))

    @After fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private class FakeAi : AiClient {
        var calls = 0
        var lastUser: String? = null
        var reply: AiResult<String> = AiResult.Ok("{}")
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun complete(system: String, user: String, maxTokens: Int, json: Boolean, model: String): AiResult<String> {
            calls++
            lastUser = user
            gate?.await()
            return reply
        }

        override suspend fun testKey(key: String): AiResult<Unit> = AiResult.Ok(Unit)
    }

    private class Env(
        val vm: LogViewModel,
        val ai: FakeAi,
        val settings: SettingsStore,
        val watcher: Job,
    )

    private suspend fun TestScope.env(
        aiEnabled: Boolean = true,
        key: String? = "sk-test",
        apiProblem: ApiProblem? = null,
        onHardDay: () -> Unit = {},
    ): Env {
        val settings = testSettings(CoroutineScope(Dispatchers.Unconfined), tmp.newFolder())
        if (key != null) settings.setApiKey(key)
        settings.update {
            it.copy(
                aiEnabled = aiEnabled,
                apiProblem = apiProblem,
                profile = it.profile.copy(currency = "MYR"),
            )
        }
        val ai = FakeAi()
        val vm = LogViewModel(
            ai = ai,
            settings = settings,
            clock = clock,
            entries = LocalEntries(db, clock),
            activeTracks = MutableStateFlow(emptyList()),
            inboxFlow = MutableStateFlow(null),
            importImage = { null },
            deleteImages = {},
            cancelAsk = {},
            onHardDay = onHardDay,
        )
        val watcher = launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        drain()
        awaitUntil { vm.state.value.currency == "MYR" }
        return Env(vm, ai, settings, watcher)
    }

    private fun TestScope.drain() {
        advanceUntilIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun TestScope.awaitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) error("timed out waiting for state") // debug
            drain()
            Thread.sleep(5)
        }
        drain()
    }

    private fun TestScope.submit(env: Env, text: String, until: (com.khoryz666.waypoint.ui.log.LogUiState) -> Boolean = { !it.busy && !it.aiLoading && it.card != null }) {
        env.vm.setInput(text)
        env.vm.submit()
        awaitUntil { until(env.vm.state.value) }
    }

    private fun vmTest(body: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        body()
    }

    private fun cleanup(env: Env) {
        env.watcher.cancel()
        env.vm.viewModelScope.cancel()
    }

    @Test
    fun `confident entry saves locally with zero AI calls`() = vmTest {
        val env = env()
        try {
            submit(env, "lunch RM 9.50") { it.saved != null }
            assertEquals(0, env.ai.calls)
            assertEquals(-950L, db.balance().live().single().amount)
            assertNull(env.vm.state.value.card)
            assertNotNull(env.vm.state.value.saved)
        } finally {
            cleanup(env)
        }
    }

    @Test
    fun `uncertain and unparsed entries with AI off or no key make zero AI calls`() = vmTest {
        for ((enabled, key, problem) in listOf(
            Triple(false, "sk-test", null),
            Triple(true, null, null),
            Triple(true, "sk-test", ApiProblem.KEY_INVALID),
        )) {
            val env = env(aiEnabled = enabled, key = key, apiProblem = problem)
            try {
                submit(env, "bus 3")
                assertEquals(0, env.ai.calls)
                val card = env.vm.state.value.card
                assertNotNull(card)
                assertEquals("3", card!!.amount)
                assertNull(env.vm.state.value.aiError)
                assertFalse(env.vm.state.value.aiLoading)
                assertNull(env.vm.state.value.saved)
            } finally {
                cleanup(env)
            }
        }
    }

    @Test
    fun `distress entry fires hard day callback and makes zero AI calls and saves nothing`() = vmTest {
        var hardDay = 0
        val env = env(onHardDay = { hardDay++ })
        try {
            submit(env, "I want to die") { hardDay == 1 }
            assertEquals(1, hardDay)
            assertEquals(0, env.ai.calls)
            assertNull(env.vm.state.value.card)
            assertNull(env.vm.state.value.saved)
            assertTrue(db.balance().live().isEmpty())
        } finally {
            cleanup(env)
        }
    }

    @Test
    fun `AI loading shows local card then valid json fills it without saving`() = vmTest {
        val env = env()
        try {
            val gate = CompletableDeferred<Unit>()
            env.ai.gate = gate
            env.ai.reply = AiResult.Ok("""{"type":"spending","amountMinor":350,"note":"bus","date":"2026-12-15"}""")
            submit(env, "bus 3") { it.aiLoading }
            assertTrue(env.vm.state.value.aiLoading)
            assertEquals("3", env.vm.state.value.card!!.amount)
            assertEquals(1, env.ai.calls)
            assertTrue(env.ai.lastUser!!.contains("bus 3"))
            assertTrue(env.ai.lastUser!!.contains("2026-12-15"))
            assertTrue(env.ai.lastUser!!.contains("MYR"))

            gate.complete(Unit)
            awaitUntil { !env.vm.state.value.aiLoading && env.vm.state.value.card?.amount == "3.5" }

            val state = env.vm.state.value
            val card = state.card!!
            assertEquals("3.5", card.amount)
            assertEquals("bus", card.note)
            assertNull(state.aiError)
            assertFalse(state.aiLoading)
            assertNull(state.saved)
            assertTrue(db.balance().live().isEmpty())

            env.vm.saveCard()
            awaitUntil { env.vm.state.value.saved != null }
            assertNotNull(env.vm.state.value.saved)
            assertEquals(-350L, db.balance().live().single().amount)
        } finally {
            cleanup(env)
        }
    }

    @Test
    fun `valid AI JSON over HTTP fills confirm card without saving`() = vmTest {
        val server = MockWebServer().also { it.start() }
        val settings = testSettings(CoroutineScope(Dispatchers.Unconfined), tmp.newFolder())
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true, profile = it.profile.copy(currency = "MYR")) }
        val client = DeepSeekClient({ settings.apiKey() }, server.url("").toString().trimEnd('/'), backoffMs = 1)
        val vm = LogViewModel(
            ai = DeepSeekAiClient(client, settings),
            settings = settings,
            clock = clock,
            entries = LocalEntries(db, clock),
            activeTracks = MutableStateFlow(emptyList()),
            inboxFlow = MutableStateFlow(null),
            importImage = { null },
            deleteImages = {},
            cancelAsk = {},
            onHardDay = {},
        )
        val watcher = launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        try {
            drain()
            awaitUntil { vm.state.value.currency == "MYR" }
            val json = """{"type":"spending","amountMinor":350,"note":"bus","date":"2026-12-15"}"""
            server.enqueue(
                MockResponse().setBody(
                    """{"model":"deepseek-flash","choices":[{"message":{"content":${JsonPrimitive(json)}}}],
                       "usage":{"prompt_cache_hit_tokens":1,"prompt_cache_miss_tokens":2,"completion_tokens":3}}""",
                ),
            )
            vm.setInput("bus 3")
            vm.submit()
            awaitUntil { !vm.state.value.busy && !vm.state.value.aiLoading && vm.state.value.card?.amount == "3.5" }
            assertEquals(1, server.requestCount)
            val state = vm.state.value
            assertEquals("bus", state.card!!.note)
            assertNull(state.aiError)
            assertNull(state.saved)
            assertTrue(db.balance().live().isEmpty())
        } finally {
            watcher.cancel()
            vm.viewModelScope.cancel()
            server.shutdown()
        }
    }

    @Test
    fun `AI failures keep the local prefilled card and map inline errors`() = vmTest {
        val failures = listOf(
            AiResult.Ok("not json") to AiError.BAD_RESPONSE,
            AiResult.Ok("""{"type":"goal","title":"x","extra":1}""") to AiError.BAD_RESPONSE,
            AiResult.Ok("""{"type":"focus","title":"x","minutes":900}""") to AiError.BAD_RESPONSE,
            AiResult.Err(AiError.NO_KEY) to AiError.NO_KEY,
            AiResult.Err(AiError.INVALID_KEY) to AiError.INVALID_KEY,
            AiResult.Err(AiError.RATE_LIMIT) to AiError.RATE_LIMIT,
            AiResult.Err(AiError.NETWORK) to AiError.NETWORK,
        )
        for ((reply, expected) in failures) {
            val env = env()
            try {
                env.ai.reply = reply
                submit(env, "asdf qwer") { it.aiError != null && !it.aiLoading }
                val state = env.vm.state.value
                assertEquals(expected, state.aiError)
                assertNotNull(state.card)
                assertEquals("asdf qwer", state.card!!.raw)
                assertFalse(state.aiLoading)
                assertNull(state.saved)
                assertTrue(db.balance().live().isEmpty())
            } finally {
                cleanup(env)
            }
        }
    }
}
