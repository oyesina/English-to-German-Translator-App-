package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.model.SupportedLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "OfflineSpeechRecognizer"

class OfflineSpeechRecognizer(
    private val context: Context,
    private val onFinalResult: (String, SupportedLanguage?) -> Unit,
    private val onError: (String) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeLanguageHint: SupportedLanguage? = null

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(languageHint: SupportedLanguage?): Boolean {
        stopAndCancel()
        if (!isAvailable()) {
            onError("Speech recognition service is unavailable on this device. You can still type offline.")
            return false
        }

        return try {
            activeLanguageHint = languageHint
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _amplitude.value = 0.08f
                }

                override fun onBeginningOfSpeech() {
                    _amplitude.value = 0.25f
                }

                override fun onRmsChanged(rmsdB: Float) {
                    // Android rmsdB typically ranges roughly from -2 to 10
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _amplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _amplitude.value = 0f
                }

                override fun onError(error: Int) {
                    Log.w(TAG, "Offline speech error code=$error")
                    _amplitude.value = 0f
                    _partialText.value = ""
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Didn't catch any speech. Please try again."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Offline speech pack for this language isn't installed on this device. You can still type offline."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Offline speech pack is missing for this language. Install it in Android Speech settings or use typing."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is required for voice input."
                        else ->
                            "Offline speech recognition couldn't finish. Please try again or type instead."
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    _amplitude.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim().orEmpty()
                    _partialText.value = ""
                    if (spoken.isNotBlank()) {
                        onFinalResult(spoken, activeLanguageHint)
                    } else {
                        onError("Didn't catch any speech. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    _partialText.value = partial
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val languageTag = when (languageHint) {
                SupportedLanguage.ENGLISH -> Locale.US.toLanguageTag()
                SupportedLanguage.GERMAN -> Locale.GERMANY.toLanguageTag()
                null -> Locale.getDefault().toLanguageTag()
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            recognizer.startListening(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start offline SpeechRecognizer", e)
            stopAndCancel()
            onError("Could not start offline speech recognition on this device.")
            false
        }
    }

    fun finishListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
    }

    fun stopAndCancel() {
        _amplitude.value = 0f
        _partialText.value = ""
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }
}
