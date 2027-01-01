package com.rexx.agent.feature.ai

import com.rexx.agent.core.data.AuthOutcome
import com.rexx.agent.core.data.AuthRepository
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.privacy.PiiRedactor
import com.rexx.agent.core.rules.RexxCommand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AiProxyResult {
    data class Matched(val command: RexxCommand, val provider: String = "gemini") : AiProxyResult
    data class QuotaExhausted(val message: String) : AiProxyResult
    data class Unavailable(val message: String) : AiProxyResult
}

data class TranscribeResult(
    val text: String,
    val language: AppLanguage,
    val provider: String
)

data class EmailDraft(
    val subject: String,
    val greeting: String,
    val body: String,
    val signOff: String,
    val provider: String
) {
    fun toFormattedBody(): String = "$greeting\n\n$body\n\n$signOff"
}

data class BackendHealthStatus(
    val reachable: Boolean,
    val geminiConfigured: Boolean = false,
    val groqFallbackConfigured: Boolean = false,
    val summary: String
)

object GatewayResponseParsers {
    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeLanguage(raw: String?): AppLanguage {
        val v = raw?.trim()?.lowercase().orEmpty()
        return when {
            v.startsWith("te") || v == "telugu" -> AppLanguage.TELUGU
            v.startsWith("hi") || v == "hindi" -> AppLanguage.HINDI
            v.startsWith("kn") || v == "kannada" -> AppLanguage.KANNADA
            v.startsWith("ml") || v == "malayalam" -> AppLanguage.MALAYALAM
            v.startsWith("ta") || v == "tamil" -> AppLanguage.TAMIL
            else -> AppLanguage.ENGLISH
        }
    }

    fun parseTranscribeJson(raw: String): TranscribeResult? {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            val text = obj["text"]?.jsonPrimitive?.contentOrNull?.trim() ?: return null
            val lang = normalizeLanguage(obj["languageTag"]?.jsonPrimitive?.contentOrNull)
            val provider = obj["provider"]?.jsonPrimitive?.contentOrNull ?: "cloud"
            TranscribeResult(text = text, language = lang, provider = provider)
        } catch (_: Exception) {
            null
        }
    }

    fun parseEmailDraftJson(raw: String): EmailDraft? {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            val subject = obj["subject"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val body = obj["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (subject.isEmpty() || body.isEmpty()) return null
            EmailDraft(
                subject = subject,
                greeting = obj["greeting"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Dear Sir/Madam," },
                body = body,
                signOff = obj["signOff"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Best regards," },
                provider = obj["provider"]?.jsonPrimitive?.contentOrNull ?: "cloud"
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseHealthJson(raw: String): BackendHealthStatus {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            val ok = obj["ok"]?.jsonPrimitive?.booleanOrNull ?: false
            val providers = obj["providers"]?.jsonObject
            val gem = providers?.get("geminiConfigured")?.jsonPrimitive?.booleanOrNull ?: false
            val groq = providers?.get("groqFallbackConfigured")?.jsonPrimitive?.booleanOrNull ?: false
            val summary = when {
                !ok -> "Gateway returned unhealthy status"
                gem && groq -> "Online • Gemini + Groq fallback ready"
                gem -> "Online • Gemini ready (Groq fallback not set)"
                groq -> "Online • Groq ready (Gemini not set)"
                else -> "Online • Add API keys in Cloudflare Worker secrets"
            }
            BackendHealthStatus(ok, gem, groq, summary)
        } catch (_: Exception) {
            BackendHealthStatus(false, summary = "Invalid health response")
        }
    }
}

/**
 * Cloudflare Worker API Gateway client with retries, timeouts, Firebase ID token auth,
 * Gemini primary + Groq Whisper/LLM fallback support, and email drafting.
 * Never embeds any AI API key inside the Android APK.
 */
@Singleton
class GeminiProxyClient @Inject constructor(
    private val authRepository: AuthRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun executePostWithRetry(
        urlStr: String,
        token: String,
        payload: String,
        connectTimeoutMs: Int = 9000,
        readTimeoutMs: Int = 12000,
        maxRetries: Int = 1
    ): Pair<Int, String> {
        var lastEx: Exception? = null
        var currentToken = token
        var refreshedToken = false
        for (attempt in 0..maxRetries) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $currentToken")
                }
                conn.outputStream.bufferedWriter().use { it.write(payload) }
                val code = conn.responseCode
                val body = try {
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                } catch (_: Exception) {
                    ""
                }
                if (code == 401 && !refreshedToken) {
                    refreshedToken = true
                    val fresh = (authRepository.getIdToken(true) as? AuthOutcome.Success)?.value
                    if (!fresh.isNullOrBlank()) {
                        currentToken = fresh
                        continue
                    }
                }
                if (code in setOf(502, 503, 504) && attempt < maxRetries) {
                    delay(250L * (attempt + 1))
                    continue
                }
                return code to body
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastEx = e
                // Only retry on explicit transient gateway codes above; avoid double-charging timed-out POSTs.
                break
            } finally {
                conn?.disconnect()
            }
        }
        throw lastEx ?: IOException("Network request failed")
    }

    suspend fun checkHealth(workerBaseUrl: String): BackendHealthStatus = withContext(Dispatchers.IO) {
        val base = workerBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) {
            return@withContext BackendHealthStatus(
                reachable = false,
                summary = "Gateway URL not configured (set REXX_WORKER_BASE_URL)"
            )
        }
        var conn: HttpURLConnection? = null
        return@withContext try {
            conn = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
            }
            val code = conn.responseCode
            val body = if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
            if (code in 200..299) GatewayResponseParsers.parseHealthJson(body)
            else BackendHealthStatus(false, summary = "Gateway returned HTTP $code")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BackendHealthStatus(false, summary = "Cannot reach gateway (check internet connection)")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun transcribeAudio(
        workerBaseUrl: String,
        audioBytes: ByteArray,
        mimeType: String = "audio/wav"
    ): Result<TranscribeResult> = withContext(Dispatchers.IO) {
        val base = workerBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Cloud STT gateway is not deployed yet."))
        }
        if (audioBytes.isEmpty() || audioBytes.size > 4_500_000) {
            return@withContext Result.failure(IllegalArgumentException("Audio clip is empty or too large."))
        }
        val token = (authRepository.getIdToken(false) as? AuthOutcome.Success)?.value
            ?: return@withContext Result.failure(IllegalStateException("Sign in to use cloud transcription."))
        val b64 = Base64.getEncoder().encodeToString(audioBytes)
        val payload = json.encodeToString(
            buildJsonObject {
                put("audioBase64", b64)
                put("mimeType", mimeType)
            }
        )
        return@withContext try {
            val (code, body) = executePostWithRetry(
                urlStr = "$base/v1/transcribe",
                token = token,
                payload = payload,
                connectTimeoutMs = 10000,
                readTimeoutMs = 15000
            )
            when (code) {
                200 -> GatewayResponseParsers.parseTranscribeJson(body)?.let { Result.success(it) }
                    ?: Result.failure(IllegalStateException("Could not parse transcription response."))
                429 -> Result.failure(IllegalStateException("Free-tier transcription quota reached. Please wait a moment."))
                401 -> Result.failure(IllegalStateException("Session expired or email not verified. Please sign in again."))
                else -> Result.failure(IllegalStateException("Cloud transcription temporarily unavailable."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IOException("No internet connection for transcription."))
        }
    }

    suspend fun draftEmail(
        workerBaseUrl: String,
        concern: String,
        targetLanguage: String = "English",
        recipientName: String = "",
        senderName: String = ""
    ): Result<EmailDraft> = withContext(Dispatchers.IO) {
        val base = workerBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("AI gateway not configured yet."))
        }
        val token = (authRepository.getIdToken(false) as? AuthOutcome.Success)?.value
            ?: return@withContext Result.failure(IllegalStateException("Sign in to draft emails with AI."))
        val safeRecipient = PiiRedactor.redactForAi(recipientName).replace(Regex("[\\r\\n]+"), " ").take(80)
        val safeSender = PiiRedactor.redactForAi(senderName).replace(Regex("[\\r\\n]+"), " ").take(80)
        val payload = json.encodeToString(
            buildJsonObject {
                put("concern", PiiRedactor.redactForAi(concern))
                put("targetLanguage", targetLanguage)
                if (safeRecipient.isNotBlank()) put("recipientName", safeRecipient)
                if (safeSender.isNotBlank()) put("senderName", safeSender)
            }
        )
        return@withContext try {
            val (code, body) = executePostWithRetry("$base/v1/draft-email", token, payload)
            when (code) {
                200 -> GatewayResponseParsers.parseEmailDraftJson(body)?.let { Result.success(it) }
                    ?: Result.failure(IllegalStateException("Invalid email draft returned."))
                429 -> Result.failure(IllegalStateException("Free-tier AI quota exhausted. Try again shortly."))
                else -> Result.failure(IllegalStateException("Could not draft email right now."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IOException("No internet connection."))
        }
    }

    suspend fun classifyFallback(
        workerBaseUrl: String,
        rawText: String,
        language: AppLanguage
    ): AiProxyResult = withContext(Dispatchers.IO) {
        val base = workerBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) {
            return@withContext AiProxyResult.Unavailable(
                "AI gateway isn't deployed yet (set REXX_WORKER_BASE_URL). Local commands still work."
            )
        }
        val token = when (val t = authRepository.getIdToken(false)) {
            is AuthOutcome.Success -> t.value
            AuthOutcome.NotConfigured -> return@withContext AiProxyResult.Unavailable(
                "Sign in with Firebase to use AI fallback."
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
            val (code, body) = executePostWithRetry("$base/v1/intent", token, payload)
            when (code) {
                200 -> {
                    val provider = try {
                        json.parseToJsonElement(body).jsonObject["provider"]?.jsonPrimitive?.contentOrNull ?: "gemini"
                    } catch (_: Exception) {
                        "gemini"
                    }
                    AiProxyResult.Matched(AiCommandSchemaParser.parseStrict(body, rawText), provider)
                }
                429 -> AiProxyResult.QuotaExhausted(
                    "Free-tier AI quota reached. Local commands continue working normally."
                )
                401 -> AiProxyResult.Unavailable("Please sign in and verify your email to use AI fallback.")
                else -> AiProxyResult.Unavailable("AI providers are temporarily unavailable.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AiProxyResult.Unavailable("No internet connection.")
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
            val (code, _) = executePostWithRetry("$base/v1/report", token, payload, 6000, 6000, maxRetries = 0)
            code in 200..299
        } catch (e: CancellationException) {
            throw e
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
