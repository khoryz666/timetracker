package com.khoryz666.waypoint.llm

import com.khoryz666.waypoint.data.SettingsStore
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

/** The one place the DeepSeek model name lives (rule 3). */
const val DEEPSEEK_MODEL = "deepseek-flash"

/** User-facing DeepSeek failure states (rule 3). Each screen shows a short inline message. */
enum class AiError { NO_KEY, INVALID_KEY, RATE_LIMIT, NETWORK, BAD_RESPONSE }

sealed interface AiResult<out T> {
    data class Ok<T>(val value: T) : AiResult<T>
    data class Err(val error: AiError, val detail: String? = null) : AiResult<Nothing>
}

/**
 * The single AI entry point for features (rule 3). Callers send only what the action needs and
 * validate the returned text against their schema; nothing is ever saved automatically.
 */
interface AiClient {
    suspend fun complete(
        system: String,
        user: String,
        maxTokens: Int = 400,
        json: Boolean = false,
        model: String = DEEPSEEK_MODEL,
    ): AiResult<String>

    /** Checks a key the user typed, without saving it first. */
    suspend fun testKey(key: String): AiResult<Unit>
}

fun Throwable.toAiError(): AiError = when (this) {
    is ApiException.NoKey -> AiError.NO_KEY
    is ApiException.KeyInvalid -> AiError.INVALID_KEY
    is ApiException.NoBalance -> AiError.INVALID_KEY
    is ApiException.ModelUnavailable -> AiError.INVALID_KEY
    is ApiException.Network -> AiError.NETWORK
    is ApiException.Http -> when (code) {
        401, 402, 403 -> AiError.INVALID_KEY
        429 -> AiError.RATE_LIMIT
        in 500..599 -> AiError.NETWORK
        else -> AiError.BAD_RESPONSE
    }
    is SocketTimeoutException, is InterruptedIOException, is IOException -> AiError.NETWORK
    else -> AiError.BAD_RESPONSE
}

/** Thin adapter over the existing [DeepSeekClient]; keeps one HTTP stack and one error mapping. */
class DeepSeekAiClient(
    private val client: DeepSeekClient,
    private val settings: SettingsStore,
) : AiClient {
    override suspend fun complete(
        system: String,
        user: String,
        maxTokens: Int,
        json: Boolean,
        model: String,
    ): AiResult<String> = try {
        val result = client.complete(
            ChatRequest(
                model = model,
                system = system,
                user = listOf(Part.Text(user)),
                maxTokens = maxTokens,
                json = json,
                thinking = false,
            ),
        )
        if (result.content.isBlank()) AiResult.Err(AiError.BAD_RESPONSE, "empty reply")
        else AiResult.Ok(result.content)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AiResult.Err(e.toAiError(), e.message)
    }

    override suspend fun testKey(key: String): AiResult<Unit> {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return AiResult.Err(AiError.NO_KEY, "empty key")
        return try {
            client.models(trimmed)
            AiResult.Ok(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiResult.Err(e.toAiError(), e.message)
        }
    }
}
