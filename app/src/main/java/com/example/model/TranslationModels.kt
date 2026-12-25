package com.example.model

import java.util.UUID

enum class SupportedLanguage(val displayName: String, val code: String) {
    ENGLISH("English", "EN"),
    GERMAN("German", "DE");

    fun opposite(): SupportedLanguage = when (this) {
        ENGLISH -> GERMAN
        GERMAN -> ENGLISH
    }

    companion object {
        fun fromGeminiValue(raw: String): SupportedLanguage {
            return if (raw.trim().equals("German", ignoreCase = true) ||
                raw.trim().equals("de", ignoreCase = true) ||
                raw.trim().equals("Deutsch", ignoreCase = true)
            ) {
                GERMAN
            } else {
                ENGLISH
            }
        }
    }
}

enum class GermanFormality(val chipLabel: String, val promptInstruction: String) {
    CASUAL(
        chipLabel = "Du",
        promptInstruction = "Use casual, friendly German addressing the listener with 'du/dir/dich/dein' (informal)."
    ),
    FORMAL(
        chipLabel = "Sie",
        promptInstruction = "Use polite, formal German addressing the listener with 'Sie/Ihnen/Ihr' (formal)."
    )
}

enum class EnglishAccent(val shortLabel: String) {
    US("US"),
    UK("UK")
}

enum class InputMode {
    AUTO_DETECT,
    SPLIT_CONVERSATION
}

enum class RecordingTarget {
    AUTO,
    ENGLISH,
    GERMAN
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class TranslationResult(
    val detectedLanguage: SupportedLanguage,
    val targetLanguage: SupportedLanguage,
    val originalText: String,
    val translatedText: String
)

data class TranslationMessage(
    val id: String = UUID.randomUUID().toString(),
    val detectedLanguage: SupportedLanguage,
    val targetLanguage: SupportedLanguage,
    val originalText: String,
    val translatedText: String,
    val formalityUsed: GermanFormality,
    val translatedOffline: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface OfflineModelState {
    data object Checking : OfflineModelState
    data object NotDownloaded : OfflineModelState
    data object Downloading : OfflineModelState
    data object Ready : OfflineModelState
    data class Error(val message: String) : OfflineModelState
}

sealed interface TranslationProgressState {
    data object Idle : TranslationProgressState
    data object Translating : TranslationProgressState
    data class Error(val message: String) : TranslationProgressState
}

data class TranslatorUiState(
    val messages: List<TranslationMessage> = emptyList(),
    val formality: GermanFormality = GermanFormality.CASUAL,
    val inputMode: InputMode = InputMode.AUTO_DETECT,
    val isFaceToFaceMode: Boolean = false,
    val autoSpeak: Boolean = true,
    val englishAccent: EnglishAccent = EnglishAccent.US,
    val startingRecording: RecordingTarget? = null,
    val activeRecording: RecordingTarget? = null,
    val recordingAmplitude: Float = 0f,
    val recordingElapsedMs: Long = 0L,
    val liveTranscript: String = "",
    val isComposerVisible: Boolean = false,
    val composerLanguageHint: SupportedLanguage? = null,
    val textInput: String = "",
    val progressState: TranslationProgressState = TranslationProgressState.Idle,
    val playingMessageId: String? = null,
    val showClearConfirmDialog: Boolean = false,
    val showMicPermissionRationale: Boolean = false,
    val showOfflineSheet: Boolean = false,
    val isOnline: Boolean = true,
    val isOfflineModeForced: Boolean = false,
    val offlineModelState: OfflineModelState = OfflineModelState.Checking,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val infoBannerMessage: String? = null
) {
    val useOfflineEngine: Boolean
        get() = isOfflineModeForced || !isOnline
}
