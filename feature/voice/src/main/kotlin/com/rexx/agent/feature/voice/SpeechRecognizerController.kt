package com.rexx.agent.feature.voice

import android.content.Context
import android.content.Intent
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
    data class Error(val message: String) : SpeechEvent
}

/**
 * Backup Android SpeechRecognizer wrapper used ONLY when cloud STT gateway
 * URL is not yet configured. Never prompts users to download offline packs.
 */
@Singleton
class SpeechRecognizerController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val _events = MutableStateFlow<SpeechEvent>(SpeechEvent.Idle)
    val events: StateFlow<SpeechEvent> = _events.asStateFlow()

    fun startListening(language: AppLanguage, onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            mainHandler.post { startListening(language, onResult, onError) }
            return
        }
        stopOnMain()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            val msg = "Speech recognition is temporarily unavailable on this device."
            _events.value = SpeechEvent.Error(msg)
            onError(msg)
            return
        }

        val sr = try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (_: Exception) {
            val msg = "Speech recognition could not be initialized on this device."
            _events.value = SpeechEvent.Error(msg)
            onError(msg)
            return
        }
        recognizer = sr

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (recognizer !== sr) return
                _events.value = SpeechEvent.Listening
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (recognizer !== sr) return
                val msg = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is needed to listen."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "No internet connection. Connect and try again."
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "I didn't catch anything. Tap the circle and speak again."
                    SpeechRecognizer.ERROR_AUDIO ->
                        "Microphone is busy. Another app or call may be using it."
                    else ->
                        "Voice input paused temporarily. Please try again."
                }
                _events.value = SpeechEvent.Error(msg)
                destroyOnMain()
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== sr) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull().orEmpty().trim()
                destroyOnMain()
                if (best.isBlank()) {
                    val msg = "I didn't catch that. Please try speaking again."
                    _events.value = SpeechEvent.Error(msg)
                    onError(msg)
                } else {
                    _events.value = SpeechEvent.FinalResult(best, 1.0f)
                    onResult(best)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== sr) return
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
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            sr.startListening(intent)
        } catch (_: Exception) {
            val msg = "Couldn't start microphone. Check Microphone permission and try again."
            _events.value = SpeechEvent.Error(msg)
            destroyOnMain()
            onError(msg)
        }
    }

    fun stop() {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            mainHandler.post { stopOnMain() }
            return
        }
        stopOnMain()
    }

    private fun stopOnMain() {
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        destroyOnMain()
        _events.value = SpeechEvent.Idle
    }

    private fun destroyOnMain() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }
}
