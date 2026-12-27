package com.rexx.agent.feature.voice

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.LanguagePackStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android TextToSpeech wrapper supporting all 6 REXX locales, configurable rate/pitch,
 * immediate cancellation on "Rex stop", and missing voice-pack detection.
 */
@Singleton
class TtsSpeaker @Inject constructor(
    @ApplicationContext private val context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    @Volatile private var ready = false

    init {
        tts = TextToSpeech(context, this)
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
        val engine = tts ?: return
        if (!ready || text.isBlank()) {
            onDone?.invoke()
            return
        }
        val locale = Locale.forLanguageTag(language.tag)
        val avail = engine.isLanguageAvailable(locale)
        if (avail >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = locale
        } else {
            engine.language = Locale.forLanguageTag("en-IN")
        }
        engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.5f))
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { onDone?.invoke() }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { onDone?.invoke() }
        })
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    fun checkLanguagePackStatuses(): List<LanguagePackStatus> {
        val engine = tts
        return AppLanguage.entries.map { lang ->
            val locale = Locale.forLanguageTag(lang.tag)
            val voiceInstalled = ready && engine != null &&
                engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_COUNTRY_AVAILABLE
            LanguagePackStatus(
                language = lang,
                speechPackInstalled = voiceInstalled,
                voicePackInstalled = voiceInstalled
            )
        }
    }

    fun buildInstallVoiceDataIntent(): Intent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
