package com.rexx.agent.feature.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.rexx.agent.core.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android TextToSpeech wrapper that automatically picks the best natural installed
 * voice for each detected language without forcing manual voice-pack downloads.
 */
@Singleton
class TtsSpeaker @Inject constructor(
    @ApplicationContext private val context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var activeUtteranceId: String? = null
    @Volatile private var activeOnDone: (() -> Unit)? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    init {
        tts = TextToSpeech(context, this)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = completeUtterance(utteranceId)
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = completeUtterance(utteranceId)
            override fun onStop(utteranceId: String?, interrupted: Boolean) = completeUtterance(utteranceId)
        })
    }

    private fun completeUtterance(utteranceId: String?) {
        if (utteranceId == null || utteranceId != activeUtteranceId) return
        val cb = activeOnDone
        activeUtteranceId = null
        activeOnDone = null
        if (cb != null) mainHandler.post(cb)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
    }

    fun speak(
        text: String,
        language: AppLanguage,
        rate: Float = 1.0f,
        pitch: Float = 1.0f,
        onDone: (() -> Unit)? = null
    ) {
        val engine = tts ?: run {
            onDone?.let { mainHandler.post(it) }
            return
        }
        if (!ready || text.isBlank()) {
            onDone?.let { mainHandler.post(it) }
            return
        }

        val targetLocale = Locale.forLanguageTag(language.tag)
        runCatching {
            val bestVoice = pickBestNaturalVoice(engine.voices, targetLocale)
            if (bestVoice != null) {
                engine.voice = bestVoice
            } else {
                val avail = engine.isLanguageAvailable(targetLocale)
                engine.language = if (avail >= TextToSpeech.LANG_AVAILABLE) {
                    targetLocale
                } else {
                    Locale.forLanguageTag("en-IN")
                }
            }
        }

        val utteranceId = UUID.randomUUID().toString()
        activeUtteranceId = utteranceId
        activeOnDone = onDone
        runCatching {
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
            engine.setPitch(pitch.coerceIn(0.7f, 1.5f))
        }
        val result = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            completeUtterance(utteranceId)
        }
    }

    fun stop() {
        activeUtteranceId = null
        activeOnDone = null
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    private fun pickBestNaturalVoice(voices: Set<Voice>?, target: Locale): Voice? {
        if (voices.isNullOrEmpty()) return null
        val exactLang = voices.filter { v ->
            v.locale.language.equals(target.language, ignoreCase = true) &&
                (v.locale.country.equals(target.country, ignoreCase = true) || v.locale.country.isBlank())
        }
        val pool = exactLang.ifEmpty {
            voices.filter { v -> v.locale.language.equals(target.language, ignoreCase = true) }
        }
        if (pool.isEmpty()) return null
        return pool.maxByOrNull { voice ->
            var score = voice.quality
            if (voice.name.contains("natural", ignoreCase = true) ||
                voice.name.contains("neural", ignoreCase = true) ||
                voice.name.contains("wavenet", ignoreCase = true)
            ) score += 200
            if (voice.locale.country.equals("IN", ignoreCase = true)) score += 100
            if (!voice.isNetworkConnectionRequired) score += 10
            score
        }
    }
}
