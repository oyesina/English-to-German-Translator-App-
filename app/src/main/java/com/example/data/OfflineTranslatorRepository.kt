package com.example.data

import android.util.Log
import com.example.model.OfflineModelState
import com.example.model.SupportedLanguage
import com.example.model.TranslationResult
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "OfflineTranslatorRepo"

class OfflineTranslatorRepository {

    private val modelManager = RemoteModelManager.getInstance()
    private val germanModel = TranslateRemoteModel.Builder(TranslateLanguage.GERMAN).build()
    private val englishModel = TranslateRemoteModel.Builder(TranslateLanguage.ENGLISH).build()

    private val languageIdentifier by lazy {
        LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder()
                .setConfidenceThreshold(0.45f)
                .build()
        )
    }

    private val enToDeTranslator: Translator by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.GERMAN)
                .build()
        )
    }

    private val deToEnTranslator: Translator by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.GERMAN)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
        )
    }

    private val _modelState = MutableStateFlow<OfflineModelState>(OfflineModelState.Checking)
    val modelState: StateFlow<OfflineModelState> = _modelState.asStateFlow()

    suspend fun refreshModelStatus() {
        _modelState.value = OfflineModelState.Checking
        try {
            val germanReady = modelManager.isModelDownloaded(germanModel).awaitResult()
            val englishReady = modelManager.isModelDownloaded(englishModel).awaitResult()
            _modelState.value = if (germanReady && englishReady) {
                OfflineModelState.Ready
            } else {
                OfflineModelState.NotDownloaded
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check offline model status", e)
            _modelState.value = OfflineModelState.NotDownloaded
        }
    }

    suspend fun downloadModels(): Boolean {
        _modelState.value = OfflineModelState.Downloading
        return try {
            val conditions = DownloadConditions.Builder().build()
            modelManager.download(germanModel, conditions).awaitResult()
            modelManager.download(englishModel, conditions).awaitResult()
            _modelState.value = OfflineModelState.Ready
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download offline language packs", e)
            _modelState.value = OfflineModelState.Error(
                e.localizedMessage ?: "Failed to download offline pack. Check internet connection."
            )
            false
        }
    }

    suspend fun deleteModels() {
        try {
            modelManager.deleteDownloadedModel(germanModel).awaitResult()
            modelManager.deleteDownloadedModel(englishModel).awaitResult()
            _modelState.value = OfflineModelState.NotDownloaded
        } catch (e: Exception) {
            Log.e(TAG, "Failed to remove offline language packs", e)
            _modelState.value = OfflineModelState.Error(
                e.localizedMessage ?: "Could not remove offline pack."
            )
        }
    }

    suspend fun isReady(): Boolean {
        return try {
            val germanReady = modelManager.isModelDownloaded(germanModel).awaitResult()
            val englishReady = modelManager.isModelDownloaded(englishModel).awaitResult()
            val ready = germanReady && englishReady
            if (ready && _modelState.value !is OfflineModelState.Ready) {
                _modelState.value = OfflineModelState.Ready
            }
            ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not verify downloaded models", e)
            false
        }
    }

    suspend fun translateOffline(
        sourceText: String,
        sourceHint: SupportedLanguage?
    ): TranslationResult {
        val cleaned = sourceText.trim()
        if (cleaned.isEmpty()) {
            throw UserFacingException("Nothing to translate.")
        }

        if (!isReady()) {
            throw UserFacingException(
                "Offline English ⇄ German pack is not downloaded yet. Connect once and download it from Offline settings."
            )
        }

        val detected = sourceHint ?: detectLanguageOnDevice(cleaned)
        val target = detected.opposite()

        val translator = when (detected) {
            SupportedLanguage.ENGLISH -> enToDeTranslator
            SupportedLanguage.GERMAN -> deToEnTranslator
        }

        val translated = translator.translate(cleaned).awaitResult().trim()
        if (translated.isBlank()) {
            throw UserFacingException("On-device translator returned an empty result.")
        }

        return TranslationResult(
            detectedLanguage = detected,
            targetLanguage = target,
            originalText = cleaned,
            translatedText = translated
        )
    }

    private suspend fun detectLanguageOnDevice(text: String): SupportedLanguage {
        return try {
            val code = languageIdentifier.identifyLanguage(text).awaitResult()
            when {
                code.equals("de", ignoreCase = true) -> SupportedLanguage.GERMAN
                code.equals("en", ignoreCase = true) -> SupportedLanguage.ENGLISH
                else -> heuristicEnglishOrGerman(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "On-device language ID fell back to heuristic", e)
            heuristicEnglishOrGerman(text)
        }
    }

    private fun heuristicEnglishOrGerman(text: String): SupportedLanguage {
        val lower = text.lowercase()
        if (lower.any { it in "äöüß" }) return SupportedLanguage.GERMAN
        val germanTokens = setOf(
            "ich", "du", "sie", "ist", "und", "oder", "nicht", "bitte", "danke",
            "hallo", "guten", "wie", "wo", "wann", "warum", "ein", "eine", "der", "die", "das"
        )
        val words = lower.split(Regex("\\W+")).filter { it.isNotBlank() }
        val deMatches = words.count { it in germanTokens }
        return if (deMatches > 0) SupportedLanguage.GERMAN else SupportedLanguage.ENGLISH
    }

    fun close() {
        try {
            enToDeTranslator.close()
        } catch (_: Exception) {
        }
        try {
            deToEnTranslator.close()
        } catch (_: Exception) {
        }
        try {
            languageIdentifier.close()
        } catch (_: Exception) {
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            // Report this as a failure: cancelling here would leave the screen stuck on "Translating…".
            if (cont.isActive) cont.resumeWithException(IllegalStateException("ML Kit task was cancelled"))
        }
    }
}
