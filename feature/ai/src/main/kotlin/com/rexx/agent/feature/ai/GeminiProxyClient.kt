package com.rexx.agent.feature.ai

import com.rexx.agent.core.data.AuthOutcome
import com.rexx.agent.core.data.AuthRepository
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.privacy.PiiRedactor
import com.rexx.agent.core.rules.RexxCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AiProxyResult {
    data class Matched(val command: RexxCommand) : AiProxyResult
    data class QuotaExhausted(val message: String) : AiProxyResult
    data class Unavailable(val message: String) : AiProxyResult
}

/**
 * Sends ONLY PII-redacted command text + language tag + Firebase ID token
 * to the user's Cloudflare Worker proxy. Never holds the Gemini API key in the app.
 */
@Singleton
class GeminiProxyClient @Inject constructor(
    private val authRepository: AuthRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun classifyFallback(
        workerBaseUrl: String,
        rawText: String,
        language: AppLanguage
    ): AiProxyResult = withContext(Dispatchers.IO) {
        val base = workerBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) {
            return@withContext AiProxyResult.Unavailable(
                "AI fallback isn't configured yet (set REXX_WORKER_BASE_URL). Offline commands still work."
            )
        }
        val token = when (val t = authRepository.getIdToken(false)) {
            is AuthOutcome.Success -> t.value
            AuthOutcome.NotConfigured -> return@withContext AiProxyResult.Unavailable(
                "Sign in with Firebase to use AI fallback. Offline commands still work."
            )
            is AuthOutcome.Error -> return@withContext AiProxyResult.Unavailable(t.message)
        }

        val redacted = PiiRedactor.redactForAi(rawText)
        val payload = json.encodeToString(
            buildJsonObject {
                put("redactedText", redacted)
                put("languageTag", language.tag)
            }
        )

        return@withContext try {
            val conn = (URL("$base/v1/intent").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 9000
                readTimeout = 12000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            conn.outputStream.bufferedWriter().use { it.write(payload) }
            val code = conn.responseCode
            when (code) {
                200 -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    AiProxyResult.Matched(AiCommandSchemaParser.parseStrict(body, rawText))
                }
                429 -> {
                    conn.disconnect()
                    AiProxyResult.QuotaExhausted(
                        "Free-tier AI quota reached. Offline commands continue working normally."
                    )
                }
                401 -> {
                    conn.disconnect()
                    AiProxyResult.Unavailable("Please sign in again to use AI fallback.")
                }
                else -> {
                    conn.disconnect()
                    AiProxyResult.Unavailable("AI fallback is temporarily unavailable. Offline commands still work.")
                }
            }
        } catch (_: Exception) {
            AiProxyResult.Unavailable("No internet connection for AI fallback. Offline commands still work.")
        }
    }

    suspend fun reportAiReply(
        workerBaseUrl: String,
        language: AppLanguage,
        reason: String = "user_reported_reply"
    ): Boolean = withContext(Dispatchers.IO) {
        val base = workerBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) return@withContext false
        val token = (authRepository.getIdToken(false) as? AuthOutcome.Success)?.value ?: return@withContext false
        val payload = json.encodeToString(
            buildJsonObject {
                put("languageTag", language.tag)
                put("reason", reason.take(80))
            }
        )
        return@withContext try {
            val conn = (URL("$base/v1/report").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            conn.outputStream.bufferedWriter().use { it.write(payload) }
            val ok = conn.responseCode in 200..299
            conn.disconnect()
            ok
        } catch (_: Exception) {
            false
        }
    }
}

object RoutineMatcher {
    fun findMatchingRoutine(rawText: String, routines: List<Routine>): Routine? {
        val norm = rawText.replace("\u200C", "").replace("\u200D", "").trim().lowercase()
        if (norm.isEmpty()) return null
        return routines.firstOrNull { routine ->
            routine.isEnabled &&
                routine.triggerPhrase.replace("\u200C", "").replace("\u200D", "").trim().lowercase() == norm
        }
    }
}
