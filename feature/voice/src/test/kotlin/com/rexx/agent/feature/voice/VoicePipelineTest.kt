package com.rexx.agent.feature.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePipelineTest {

    @Test
    fun wavEncoderProducesValidRiffHeaderAndSize() {
        val pcm = ByteArray(3200)
        val wav = WavEncoder.pcm16ToWav(pcm, sampleRate = 16_000, channels = 1)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
    }

    @Test
    fun rmsNormalizesSilenceAndSpeechIntoUnitRange() {
        val silence = ShortArray(256) { 0 }
        assertEquals(0f, WavEncoder.computeNormalizedRms(silence, silence.size), 0.001f)

        val loud = ShortArray(256) { 12_000 }
        val amp = WavEncoder.computeNormalizedRms(loud, loud.size)
        assertTrue(amp in 0.5f..1.0f)
    }

    @Test
    fun vadStopsAfterSilenceFollowingSpeech() {
        val vad = VoiceVadDetector(
            speechThreshold = 0.2f,
            endSilenceTimeoutMs = 1000L,
            initialSilenceTimeoutMs = 4000L
        )
        assertEquals(VoiceVadDetector.Decision.CONTINUE, vad.onFrame(0.05f, 0L))
        assertEquals(VoiceVadDetector.Decision.CONTINUE, vad.onFrame(0.55f, 400L))
        assertTrue(vad.heardSpeech)
        assertEquals(VoiceVadDetector.Decision.CONTINUE, vad.onFrame(0.05f, 900L))
        assertEquals(VoiceVadDetector.Decision.STOP_WITH_SPEECH, vad.onFrame(0.05f, 1450L))
    }

    @Test
    fun vadStopsWithNoSpeechOnInitialTimeout() {
        val vad = VoiceVadDetector(initialSilenceTimeoutMs = 2000L)
        assertEquals(VoiceVadDetector.Decision.CONTINUE, vad.onFrame(0.01f, 0L))
        assertEquals(VoiceVadDetector.Decision.STOP_NO_SPEECH, vad.onFrame(0.01f, 2100L))
        assertFalse(vad.heardSpeech)
    }
}
