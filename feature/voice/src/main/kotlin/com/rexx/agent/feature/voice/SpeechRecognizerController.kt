package com.rexx.agent.feature.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.rexx.agent.core.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SpeechEvent {
    data object Idle : SpeechEvent
    data object Listening : SpeechEvent
    data class Partial(val text: String) : SpeechEvent
    data class FinalResult(val text: String, val confidence: Float) : SpeechEvent
    data class Error(val message: String, val isLanguagePackMissing: Boolean = false) : SpeechEvent
}

/**
 * Wraps Android SpeechRecognizer with on-device preference on API 31+ where available,
 * zero audio recording persistence, and polite error mapping.
 */
@Singleton
class SpeechRecognizerController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var recognizer: SpeechRecognizer? = null
    private val _events = MutableStateFlow<SpeechEvent>(SpeechEvent.Idle)
    val events: StateFlow<SpeechEvent> = _events.asStateFlow()

    val isUsingOnDevice: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun startListening(language: AppLanguage, onResult: (String) -> Unit, onError: (String, Boolean) -> Unit) {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context) && !isUsingOnDevice) {
            val msg = "Speech recognition is not available on this device."
            _events.value = SpeechEvent.Error(msg)
            onError(msg, false)
            return
        }

        val sr = try {
            if (isUsingOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (_: Exception) {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer = sr

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _events.value = SpeechEvent.Listening
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit // Never stored to disk
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                val (msg, missingPack) = mapSpeechError(error, language)
                _events.value = SpeechEvent.Error(msg, missingPack)
                onError(msg, missingPack)
                destroy()
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                val best = matches.firstOrNull().orEmpty().trim()
                val conf = scores?.firstOrNull() ?: 1.0f
                if (best.isBlank()) {
                    val msg = "I didn't catch that. Please try speaking again."
                    _events.value = SpeechEvent.Error(msg)
                    onError(msg, false)
                } else {
                    _events.value = SpeechEvent.FinalResult(best, conf)
                    onResult(best)
                }
                destroy()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _events.value = SpeechEvent.Partial(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && isUsingOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        try {
            sr.startListening(intent)
        } catch (_: Exception) {
            val msg = "Couldn't start microphone. Check Microphone permission and try again."
            _events.value = SpeechEvent.Error(msg)
            onError(msg, false)
            destroy()
        }
    }

    fun stop() {
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
            // Safe cleanup
        }
        destroy()
        _events.value = SpeechEvent.Idle
    }

    private fun destroy() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
            // Safe cleanup
        }
        recognizer = null
    }

    private fun mapSpeechError(code: Int, language: AppLanguage): Pair<String, Boolean> = when (code) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Microphone permission is needed to listen." to false
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "No network connection for speech recognition. Install the offline ${language.englishName} pack for offline use." to false
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "I didn't catch anything. Tap the orb and try again." to false
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Offline speech pack for ${language.englishName} is missing." to true
        SpeechRecognizer.ERROR_AUDIO ->
            "Audio input is busy. Another app or call may be using the microphone." to false
        else ->
            "Speech recognition paused temporarily. Please try again." to false
    }
}
