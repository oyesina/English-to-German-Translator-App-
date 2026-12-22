package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.OfflineSpeechRecognizer
import com.example.audio.SpeechPlayer
import com.example.audio.VoiceRecorder
import com.example.data.ConnectivityMonitor
import com.example.data.GeminiTranslatorRepository
import com.example.data.OfflineTranslatorRepository
import com.example.model.EnglishAccent
import com.example.model.GermanFormality
import com.example.model.InputMode
import com.example.model.OfflineModelState
import com.example.model.RecordingTarget
import com.example.model.SupportedLanguage
import com.example.model.ThemeMode
import com.example.model.TranslationMessage
import com.example.model.TranslationProgressState
import com.example.model.TranslatorUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TranslatorViewModel"
private const val PREFS_NAME = "brucke_prefs"
private const val KEY_THEME_MODE = "theme_mode"
const val MAX_INPUT_CHARS = 1500

class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cloudRepository = GeminiTranslatorRepository()
    private val offlineRepository = OfflineTranslatorRepository()
    private val connectivityMonitor = ConnectivityMonitor(application.applicationContext)
    private val voiceRecorder = VoiceRecorder(
        context = application.applicationContext,
        onMaxDurationReached = {
            handleMaxRecordingDurationReached()
        }
    )
    private val speechPlayer = SpeechPlayer(
        context = application.applicationContext,
        onUnavailable = {
            _uiState.update { state ->
                state.copy(
                    infoBannerMessage = getApplication<Application>().getString(R.string.tts_unavailable)
                )
            }
        }
    )

    private val offlineSpeechRecognizer = OfflineSpeechRecognizer(
        context = application.applicationContext,
        onFinalResult = { spokenText, hint ->
            _uiState.update {
                it.copy(activeRecording = null, liveTranscript = "", recordingAmplitude = 0f)
            }
            submitTextTranslation(
                text = spokenText,
                sourceHint = hint,
                formality = _uiState.value.formality,
                forceOffline = true
            )
        },
        onError = { message ->
            _uiState.update {
                it.copy(
                    activeRecording = null,
                    liveTranscript = "",
                    recordingAmplitude = 0f,
                    infoBannerMessage = message
                )
            }
        }
    )

    private val _uiState = MutableStateFlow(
        TranslatorUiState(themeMode = loadSavedThemeMode())
    )
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    private var lastFailedAction: (() -> Unit)? = null
    private var recordingUsesOfflineRecognizer = false

    init {
        viewModelScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            offlineRepository.modelState.collect { modelState ->
                _uiState.update { it.copy(offlineModelState = modelState) }
            }
        }
        viewModelScope.launch {
            offlineRepository.refreshModelStatus()
        }
        viewModelScope.launch {
            voiceRecorder.amplitude.collect { level ->
                if (!recordingUsesOfflineRecognizer) {
                    _uiState.update { it.copy(recordingAmplitude = level) }
                }
            }
        }
        viewModelScope.launch {
            voiceRecorder.elapsedMs.collect { elapsed ->
                if (!recordingUsesOfflineRecognizer) {
                    _uiState.update { it.copy(recordingElapsedMs = elapsed) }
                }
            }
        }
        viewModelScope.launch {
            offlineSpeechRecognizer.amplitude.collect { level ->
                if (recordingUsesOfflineRecognizer) {
                    _uiState.update { it.copy(recordingAmplitude = level) }
                }
            }
        }
        viewModelScope.launch {
            offlineSpeechRecognizer.partialText.collect { partial ->
                if (recordingUsesOfflineRecognizer) {
                    _uiState.update { it.copy(liveTranscript = partial) }
                }
            }
        }
        viewModelScope.launch {
            speechPlayer.playingMessageId.collect { id ->
                _uiState.update { it.copy(playingMessageId = id) }
            }
        }
    }

    fun toggleFormality() {
        _uiState.update { state ->
            val next = if (state.formality == GermanFormality.CASUAL) {
                GermanFormality.FORMAL
            } else {
                GermanFormality.CASUAL
            }
            state.copy(formality = next)
        }
    }

    fun setInputMode(mode: InputMode) {
        cancelRecording()
        _uiState.update { it.copy(inputMode = mode) }
    }

    fun toggleFaceToFaceMode() {
        cancelRecording()
        _uiState.update { state ->
            state.copy(
                isFaceToFaceMode = !state.isFaceToFaceMode,
                isComposerVisible = false
            )
        }
    }

    fun exitFaceToFaceMode() {
        cancelRecording()
        _uiState.update { it.copy(isFaceToFaceMode = false) }
    }

    fun toggleAutoSpeak() {
        _uiState.update { state ->
            val enabled = !state.autoSpeak
            if (!enabled) {
                speechPlayer.stop()
            }
            state.copy(autoSpeak = enabled)
        }
    }

    fun toggleEnglishAccent() {
        _uiState.update { state ->
            val next = if (state.englishAccent == EnglishAccent.US) {
                EnglishAccent.UK
            } else {
                EnglishAccent.US
            }
            state.copy(englishAccent = next)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun toggleLightDark(isCurrentlyDark: Boolean) {
        val next = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    private fun loadSavedThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    fun openOfflineSheet() {
        _uiState.update { it.copy(showOfflineSheet = true) }
        viewModelScope.launch {
            offlineRepository.refreshModelStatus()
        }
    }

    fun closeOfflineSheet() {
        _uiState.update { it.copy(showOfflineSheet = false) }
    }

    fun setOfflineModeForced(forced: Boolean) {
        cancelRecording()
        _uiState.update { it.copy(isOfflineModeForced = forced) }
        if (forced && _uiState.value.offlineModelState !is OfflineModelState.Ready) {
            _uiState.update {
                it.copy(
                    infoBannerMessage = getApplication<Application>().getString(R.string.offline_pack_needed_error)
                )
            }
        }
    }

    fun downloadOfflineModels() {
        viewModelScope.launch {
            offlineRepository.downloadModels()
        }
    }

    fun deleteOfflineModels() {
        viewModelScope.launch {
            offlineRepository.deleteModels()
        }
    }

    fun openComposer(languageHint: SupportedLanguage? = null) {
        cancelRecording()
        _uiState.update {
            it.copy(
                isComposerVisible = true,
                composerLanguageHint = languageHint
            )
        }
    }

    fun closeComposer() {
        _uiState.update {
            it.copy(
                isComposerVisible = false,
                composerLanguageHint = null
            )
        }
    }

    fun updateTextInput(value: String) {
        _uiState.update { it.copy(textInput = value.take(MAX_INPUT_CHARS)) }
    }

    private fun handleMaxRecordingDurationReached() {
        val active = _uiState.value.activeRecording ?: return
        stopAndTranslateRecording(active)
        _uiState.update {
            it.copy(
                infoBannerMessage = getApplication<Application>().getString(R.string.max_recording_reached)
            )
        }
    }

    fun onMicButtonPressed(target: RecordingTarget) {
        val currentTarget = _uiState.value.activeRecording
        if (currentTarget == target) {
            stopAndTranslateRecording(target)
        } else if (currentTarget != null) {
            cancelRecording()
            startRecording(target)
        } else {
            startRecording(target)
        }
    }

    private fun startRecording(target: RecordingTarget) {
        speechPlayer.stop()
        clearTransientMessages()

        val useOffline = _uiState.value.useOfflineEngine
        if (useOffline) {
            if (_uiState.value.offlineModelState !is OfflineModelState.Ready) {
                _uiState.update {
                    it.copy(
                        showOfflineSheet = true,
                        infoBannerMessage = getApplication<Application>().getString(
                            R.string.offline_pack_needed_error
                        )
                    )
                }
                return
            }
            recordingUsesOfflineRecognizer = true
            val started = offlineSpeechRecognizer.start(target.toLanguageHint())
            if (started) {
                _uiState.update {
                    it.copy(
                        activeRecording = target,
                        isComposerVisible = false,
                        liveTranscript = "",
                        recordingElapsedMs = 0L,
                        progressState = TranslationProgressState.Idle
                    )
                }
            }
        } else {
            recordingUsesOfflineRecognizer = false
            val started = voiceRecorder.start(viewModelScope)
            if (started) {
                _uiState.update {
                    it.copy(
                        activeRecording = target,
                        isComposerVisible = false,
                        liveTranscript = "",
                        progressState = TranslationProgressState.Idle
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        activeRecording = null,
                        progressState = TranslationProgressState.Error(
                            getApplication<Application>().getString(R.string.recording_error)
                        )
                    )
                }
            }
        }
    }

    private fun stopAndTranslateRecording(target: RecordingTarget) {
        if (recordingUsesOfflineRecognizer) {
            offlineSpeechRecognizer.finishListening()
            _uiState.update { it.copy(activeRecording = null) }
            return
        }

        val recorded = voiceRecorder.stop()
        _uiState.update { it.copy(activeRecording = null) }

        if (recorded == null) {
            _uiState.update {
                it.copy(
                    infoBannerMessage = getApplication<Application>().getString(R.string.recording_too_short)
                )
            }
            return
        }

        val sourceHint = target.toLanguageHint()
        val formality = _uiState.value.formality
        val action: () -> Unit = {
            performAudioTranslation(recorded.bytes, recorded.mimeType, sourceHint, formality)
        }
        lastFailedAction = action
        action()
    }

    fun cancelRecording() {
        voiceRecorder.cancel()
        offlineSpeechRecognizer.stopAndCancel()
        recordingUsesOfflineRecognizer = false
        _uiState.update {
            it.copy(
                activeRecording = null,
                liveTranscript = "",
                recordingAmplitude = 0f,
                recordingElapsedMs = 0L
            )
        }
    }

    private fun performAudioTranslation(
        bytes: ByteArray,
        mimeType: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    progressState = TranslationProgressState.Translating,
                    infoBannerMessage = null
                )
            }
            try {
                val result = cloudRepository.translateAudio(
                    audioBytes = bytes,
                    mimeType = mimeType,
                    sourceHint = sourceHint,
                    formality = formality
                )
                lastFailedAction = null
                val message = TranslationMessage(
                    detectedLanguage = result.detectedLanguage,
                    targetLanguage = result.targetLanguage,
                    originalText = result.originalText,
                    translatedText = result.translatedText,
                    formalityUsed = formality,
                    translatedOffline = false
                )
                appendMessageAndSpeak(message)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Audio translation timed out", e)
                _uiState.update {
                    it.copy(
                        progressState = TranslationProgressState.Error(
                            "Cloud translation timed out. Check connection or switch to Offline mode."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio translation failed", e)
                _uiState.update {
                    it.copy(
                        progressState = TranslationProgressState.Error(
                            e.localizedMessage ?: "Could not translate audio. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun sendTypedText() {
        val trimmed = _uiState.value.textInput.trim()
        if (trimmed.isEmpty()) return
        val hint = _uiState.value.composerLanguageHint
        val formality = _uiState.value.formality

        _uiState.update { it.copy(textInput = "") }
        submitTextTranslation(trimmed, hint, formality, forceOffline = _uiState.value.useOfflineEngine)
    }

    fun translateSamplePhrase(phrase: String, sourceHint: SupportedLanguage) {
        val formality = _uiState.value.formality
        submitTextTranslation(phrase, sourceHint, formality, forceOffline = _uiState.value.useOfflineEngine)
    }

    private fun submitTextTranslation(
        text: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality,
        forceOffline: Boolean
    ) {
        val action: () -> Unit = {
            if (forceOffline) {
                performOfflineTextTranslation(text, sourceHint, formality)
            } else {
                performCloudTextTranslation(text, sourceHint, formality)
            }
        }
        lastFailedAction = action
        action()
    }

    private fun performOfflineTextTranslation(
        text: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        speechPlayer.stop()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    progressState = TranslationProgressState.Translating,
                    infoBannerMessage = null
                )
            }
            try {
                val result = offlineRepository.translateOffline(
                    sourceText = text,
                    sourceHint = sourceHint
                )
                lastFailedAction = null
                val message = TranslationMessage(
                    detectedLanguage = result.detectedLanguage,
                    targetLanguage = result.targetLanguage,
                    originalText = result.originalText,
                    translatedText = result.translatedText,
                    formalityUsed = formality,
                    translatedOffline = true
                )
                appendMessageAndSpeak(message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Offline text translation failed", e)
                _uiState.update {
                    it.copy(
                        progressState = TranslationProgressState.Error(
                            e.localizedMessage
                                ?: getApplication<Application>().getString(R.string.offline_pack_needed_error)
                        )
                    )
                }
            }
        }
    }

    private fun performCloudTextTranslation(
        text: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        speechPlayer.stop()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    progressState = TranslationProgressState.Translating,
                    infoBannerMessage = null
                )
            }
            try {
                val result = cloudRepository.translateText(
                    sourceText = text,
                    sourceHint = sourceHint,
                    formality = formality
                )
                lastFailedAction = null
                val message = TranslationMessage(
                    detectedLanguage = result.detectedLanguage,
                    targetLanguage = result.targetLanguage,
                    originalText = result.originalText,
                    translatedText = result.translatedText,
                    formalityUsed = formality,
                    translatedOffline = false
                )
                appendMessageAndSpeak(message)
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Cloud text translation timed out; attempting offline fallback", e)
                if (offlineRepository.isReady()) {
                    performOfflineTextTranslation(text, sourceHint, formality)
                } else {
                    _uiState.update {
                        it.copy(
                            progressState = TranslationProgressState.Error(
                                "Translation timed out. Download the offline pack for uninterrupted translation."
                            )
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cloud text translation failed", e)
                if (!_uiState.value.isOnline && offlineRepository.isReady()) {
                    performOfflineTextTranslation(text, sourceHint, formality)
                } else {
                    _uiState.update {
                        it.copy(
                            progressState = TranslationProgressState.Error(
                                e.localizedMessage ?: "Translation failed. Please try again."
                            )
                        )
                    }
                }
            }
        }
    }

    private fun appendMessageAndSpeak(message: TranslationMessage) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages + message,
                progressState = TranslationProgressState.Idle
            )
        }
        if (_uiState.value.autoSpeak) {
            speechPlayer.speak(
                messageId = message.id,
                text = message.translatedText,
                language = message.targetLanguage,
                englishAccent = _uiState.value.englishAccent
            )
        }
    }

    fun replayMessage(message: TranslationMessage) {
        speechPlayer.speak(
            messageId = message.id,
            text = message.translatedText,
            language = message.targetLanguage,
            englishAccent = _uiState.value.englishAccent
        )
    }

    fun retryLastTranslation() {
        lastFailedAction?.invoke()
    }

    fun dismissError() {
        _uiState.update { it.copy(progressState = TranslationProgressState.Idle) }
    }

    fun dismissInfoBanner() {
        _uiState.update { it.copy(infoBannerMessage = null) }
    }

    fun onMicPermissionDenied() {
        _uiState.update {
            it.copy(
                showMicPermissionRationale = true,
                activeRecording = null
            )
        }
    }

    fun dismissMicPermissionRationale() {
        _uiState.update { it.copy(showMicPermissionRationale = false) }
    }

    fun requestClearConversation() {
        if (_uiState.value.messages.isEmpty()) return
        _uiState.update { it.copy(showClearConfirmDialog = true) }
    }

    fun dismissClearDialog() {
        _uiState.update { it.copy(showClearConfirmDialog = false) }
    }

    fun confirmClearConversation() {
        speechPlayer.stop()
        cancelRecording()
        lastFailedAction = null
        _uiState.update {
            it.copy(
                messages = emptyList(),
                progressState = TranslationProgressState.Idle,
                showClearConfirmDialog = false,
                infoBannerMessage = null
            )
        }
    }

    private fun clearTransientMessages() {
        _uiState.update {
            it.copy(
                infoBannerMessage = null,
                progressState = if (it.progressState is TranslationProgressState.Error) {
                    TranslationProgressState.Idle
                } else {
                    it.progressState
                }
            )
        }
    }

    private fun RecordingTarget.toLanguageHint(): SupportedLanguage? = when (this) {
        RecordingTarget.AUTO -> null
        RecordingTarget.ENGLISH -> SupportedLanguage.ENGLISH
        RecordingTarget.GERMAN -> SupportedLanguage.GERMAN
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder.cancel()
        offlineSpeechRecognizer.stopAndCancel()
        speechPlayer.release()
        offlineRepository.close()
        connectivityMonitor.release()
    }
}
