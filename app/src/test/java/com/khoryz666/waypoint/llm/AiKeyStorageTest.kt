package com.khoryz666.waypoint.llm

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.backup.BackupFormat
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.SecretCipher
import com.khoryz666.waypoint.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** Robolectric has no AndroidKeyStore; mirrors SecretStore's AES-256-GCM envelope with a JVM key. */
private class AesTestCipher : SecretCipher {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    override fun encrypt(plain: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        val b64 = Base64.getEncoder()
        return b64.encodeToString(cipher.iv) + ":" + b64.encodeToString(cipher.doFinal(plain))
    }

    override fun decrypt(sealed: String): ByteArray? = runCatching {
        val (iv, data) = sealed.split(':').map { Base64.getDecoder().decode(it) }
        Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }
            .doFinal(data)
    }.getOrNull()
}

@RunWith(RobolectricTestRunner::class)
class AiKeyStorageTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    @After fun tearDown() = db.close()

    private fun store(scope: CoroutineScope): Pair<SettingsStore, File> {
        val file = File(tmp.root, "settings.preferences_pb")
        return SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { file }, AesTestCipher()) to file
    }

    @Test
    fun `key is saved encrypted, tested through the client, removed, and absent from backup export`() = runTest {
        val (settings, file) = store(backgroundScope)
        val key = "sk-secret-key-9876"
        val server = MockWebServer().apply { start() }
        try {
            settings.setApiKey("  $key  ")
            assertEquals(key, settings.apiKey())
            val state = settings.current()
            assertTrue(state.hasApiKey)
            assertEquals("9876", state.apiKeyHint)
            val raw = file.readBytes().decodeToString()
            assertFalse(raw.contains(key))
            assertFalse(raw.contains("sk-secret"))

            val client = DeepSeekClient({ settings.apiKey() }, server.url("").toString().trimEnd('/'), backoffMs = 1)
            val ai = DeepSeekAiClient(client, settings)
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"deepseek-flash"}]}"""))
            assertEquals(AiResult.Ok(Unit), ai.testKey(key))
            assertEquals("Bearer $key", server.takeRequest().getHeader("Authorization"))
            server.enqueue(
                MockResponse().setBody(
                    """{"model":"deepseek-flash","choices":[{"message":{"content":"hi"}}],"usage":{}}""",
                ),
            )
            assertEquals(AiResult.Ok("hi"), ai.complete("system", "user"))
            assertEquals("Bearer $key", server.takeRequest().getHeader("Authorization"))

            val exported = BackupFormat.export(db, now = 1, appVersion = "4.0.0").decodeToString()
            assertFalse(exported.contains(key))
            assertFalse(exported.contains("apiKey"))

            settings.setApiKey(null)
            assertNull(settings.apiKey())
            assertFalse(settings.current().hasApiKey)
            assertNull(settings.current().apiKeyHint)
            assertFalse(file.readBytes().decodeToString().contains(key))

            assertEquals(AiError.NO_KEY, (ai.complete("system", "user") as AiResult.Err).error)
            assertEquals(2, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
