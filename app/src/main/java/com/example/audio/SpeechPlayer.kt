package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.EnglishAccent
import com.example.model.SupportedLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.Executors

private const val TAG = "SpeechPlayer"

/**
 * Speaks translations aloud. Calls into the speech engine can block, so they run in order on a
 * background thread. [onUnavailable] may be called from that thread.
 */
class SpeechPlayer(
    context: Context,
    private val onUnavailable: (SupportedLanguage) -> Unit = {}
) {
    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var isReady = false

    private val engineThread = Executors.newSingleThreadExecutor { task ->
        Thread(task, "speech-player")
    }

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _playingMessageId.value = utteranceId
                    }

                    override fun onDone(utteranceId: String?) {
                        if (_playingMessageId.value == utteranceId) {
                            _playingMessageId.value = null
                        }
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        if (_playingMessageId.value == utteranceId) {
                            _playingMessageId.value = null
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (_playingMessageId.value == utteranceId) {
                            _playingMessageId.value = null
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        Log.w(TAG, "TTS error code=$errorCode for utterance=$utteranceId")
                        if (_playingMessageId.value == utteranceId) {
                            _playingMessageId.value = null
                        }
                    }
                })
            } else {
                Log.e(TAG, "TextToSpeech init failed with status=$status")
                isReady = false
            }
        }
    }

    fun speak(
        messageId: String,
        text: String,
        language: SupportedLanguage,
        englishAccent: EnglishAccent = EnglishAccent.US
    ) {
        val engine = tts
        if (!isReady || engine == null || text.isBlank()) {
            onUnavailable(language)
            return
        }

        // Toggle off if tapping the currently playing message
        if (_playingMessageId.value == messageId) {
            stop()
            return
        }

        engineThread.execute { speakOnEngineThread(engine, messageId, text, language, englishAccent) }
    }

    private fun speakOnEngineThread(
        engine: TextToSpeech,
        messageId: String,
        text: String,
        language: SupportedLanguage,
        englishAccent: EnglishAccent
    ) {
        val targetLocale = when (language) {
            SupportedLanguage.ENGLISH -> if (englishAccent == EnglishAccent.UK) Locale.UK else Locale.US
            SupportedLanguage.GERMAN -> Locale.GERMANY
        }

        val langResult = engine.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Try broader language fallback (e.g., Locale.GERMAN or Locale.ENGLISH)
            val fallbackLocale = when (language) {
                SupportedLanguage.ENGLISH -> Locale.ENGLISH
                SupportedLanguage.GERMAN -> Locale.GERMAN
            }
            val fallbackResult = engine.setLanguage(fallbackLocale)
            if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w(TAG, "TTS language unavailable for $language")
                onUnavailable(language)
                return
            }
        }

        engine.setSpeechRate(0.96f)
        _playingMessageId.value = messageId
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, messageId)
    }

    fun stop() {
        _playingMessageId.value = null
        engineThread.execute {
            tts?.stop()
            // A speak() queued just before this may have marked itself as playing.
            _playingMessageId.value = null
        }
    }

    fun release() {
        isReady = false
        stop()
        engineThread.execute {
            tts?.shutdown()
            tts = null
        }
        engineThread.shutdown() // Work already queued still runs.
    }
}
