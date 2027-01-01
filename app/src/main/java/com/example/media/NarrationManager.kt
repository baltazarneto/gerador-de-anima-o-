package com.example.media

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class NarrationManager(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var lastSpokenKey: String? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val ptBr = Locale.forLanguageTag("pt-BR")
                val result = tts?.setLanguage(ptBr)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
                tts?.setSpeechRate(1.02f)
                tts?.setPitch(1.0f)
                isReady = true
            }
        }
    }

    fun speakForScene(sceneKey: String, text: String, enabled: Boolean) {
        if (!enabled) {
            stop()
            return
        }
        if (!isReady || text.isBlank() || sceneKey == lastSpokenKey) return
        lastSpokenKey = sceneKey
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, sceneKey)
    }

    fun resetKey() {
        lastSpokenKey = null
    }

    fun stop() {
        lastSpokenKey = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            isReady = false
        }
    }
}
