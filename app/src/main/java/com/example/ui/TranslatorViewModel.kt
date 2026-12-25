package com.example.ui

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.OfflineSpeechRecognizer
import com.example.audio.SpeechPlayer
import com.example.audio.RecordedAudio
import com.example.audio.VoiceRecorder
import com.example.data.ConnectivityMonitor
import com.example.data.GeminiTranslatorRepository
import com.example.data.OfflineTranslatorRepository
import com.example.data.UserFacingException
import com.example.data.logFailure
import com.example.model.EnglishAccent
import com.example.model.GermanFormality
import com.example.model.InputMode
import com.example.model.OfflineModelState
import com.example.model.RecordingTarget
import com.example.model.SupportedLanguage
import com.example.model.ThemeMode
import com.example.model.TranslationMessage
import com.example.model.TranslationProgressState
import com.example.model.TranslationResult
import com.example.model.TranslatorUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "TranslatorViewModel"
private const val PREFS_NAME = "brucke_prefs"
private const val KEY_THEME_MODE = "theme_mode"
const val MAX_INPUT_CHARS = 1500

// A second tap this soon after recording starts is an impatient double tap, not "stop".
private const val MIN_STOP_TAP_MS = 700L
private const val OFFLINE_TIMEOUT_MS = 15_000L
private const val OFFLINE_READY_CHECK_MS = 3_000L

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
                    infoBannerMessage = string(R.string.tts_unavailable)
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
                alwaysOffline = true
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
    private var recordingStartedAtMs = 0L
    private var startJob: Job? = null
    private var translationJob: Job? = null
    private var pendingTypedText: String? = null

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
                    infoBannerMessage = string(R.string.offline_pack_needed_error)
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
                infoBannerMessage = string(R.string.max_recording_reached)
            )
        }
    }

    fun onMicButtonPressed(target: RecordingTarget) {
        val state = _uiState.value
        if (state.startingRecording != null ||
            state.progressState is TranslationProgressState.Translating
        ) {
            return
        }
        when (state.activeRecording) {
            null -> startRecording(target)
            target -> {
                val recordedForMs = SystemClock.elapsedRealtime() - recordingStartedAtMs
                if (recordedForMs >= MIN_STOP_TAP_MS) {
                    stopAndTranslateRecording(target)
                }
            }
            else -> {
                cancelRecording()
                startRecording(target)
            }
        }
    }

    private fun startRecording(target: RecordingTarget) {
        speechPlayer.stop()
        clearTransientMessages()

        if (_uiState.value.useOfflineEngine) {
            startOfflineRecording(target)
            return
        }

        recordingUsesOfflineRecognizer = false
        // Show "Starting…" straight away; opening the microphone can take a moment.
        _uiState.update {
            it.copy(startingRecording = target, isComposerVisible = false, liveTranscript = "")
        }
        startJob = viewModelScope.launch {
            val started = voiceRecorder.start()
            recordingStartedAtMs = SystemClock.elapsedRealtime()
            _uiState.update {
                it.copy(
                    startingRecording = null,
                    activeRecording = if (started) target else null,
                    progressState = if (started) {
                        TranslationProgressState.Idle
                    } else {
                        TranslationProgressState.Error(string(R.string.recording_error))
                    }
                )
            }
        }
    }

    private fun startOfflineRecording(target: RecordingTarget) {
        if (_uiState.value.offlineModelState !is OfflineModelState.Ready) {
            _uiState.update {
                it.copy(
                    showOfflineSheet = true,
                    infoBannerMessage = string(R.string.offline_pack_needed_error)
                )
            }
            return
        }
        recordingUsesOfflineRecognizer = true
        val started = offlineSpeechRecognizer.start(
            languageHint = target.toLanguageHint(),
            requireOnDevice = _uiState.value.isOfflineModeForced
        )
        if (started) {
            recordingStartedAtMs = SystemClock.elapsedRealtime()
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
    }

    private fun stopAndTranslateRecording(target: RecordingTarget) {
        if (recordingUsesOfflineRecognizer) {
            offlineSpeechRecognizer.finishListening()
            _uiState.update { it.copy(activeRecording = null) }
            return
        }

        val sourceHint = target.toLanguageHint()
        val formality = _uiState.value.formality
        _uiState.update { it.copy(activeRecording = null) }
        launchTranslation {
            val recorded = voiceRecorder.stop()
            if (recorded == null) {
                _uiState.update {
                    it.copy(
                        progressState = TranslationProgressState.Idle,
                        infoBannerMessage = string(R.string.recording_too_short)
                    )
                }
            } else {
                lastFailedAction = { retryAudioTranslation(recorded, sourceHint, formality) }
                translateRecording(recorded, sourceHint, formality)
            }
        }
    }

    /** Called when the user leaves the app: never keep listening, or send anything, from the background. */
    fun onAppHidden() {
        val state = _uiState.value
        if (state.activeRecording == null && state.startingRecording == null) return
        cancelRecording()
        _uiState.update { it.copy(infoBannerMessage = string(R.string.recording_stopped_app_hidden)) }
    }

    fun cancelRecording() {
        startJob?.cancel()
        voiceRecorder.cancel()
        offlineSpeechRecognizer.stopAndCancel()
        recordingUsesOfflineRecognizer = false
        _uiState.update {
            it.copy(
                startingRecording = null,
                activeRecording = null,
                liveTranscript = "",
                recordingAmplitude = 0f,
                recordingElapsedMs = 0L
            )
        }
    }

    /** Runs one translation at a time and always leaves the "Translating…" state when it ends. */
    private fun launchTranslation(work: suspend () -> Unit) {
        translationJob?.cancel()
        pendingTypedText = null
        _uiState.update {
            it.copy(
                progressState = TranslationProgressState.Translating,
                infoBannerMessage = null
            )
        }
        translationJob = viewModelScope.launch {
            try {
                work()
            } catch (e: TimeoutCancellationException) {
                logFailure(TAG, "Translation timed out", e)
                showError(string(R.string.translation_timed_out))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailure(TAG, "Translation failed", e)
                // Only show messages we wrote; library errors can quote the conversation.
                showError((e as? UserFacingException)?.message ?: string(R.string.translation_failed))
            }
        }
    }

    fun cancelTranslation() {
        if (_uiState.value.progressState !is TranslationProgressState.Translating) return
        translationJob?.cancel()
        voiceRecorder.cancel() // In case the clip was still being finalized.
        val typedText = pendingTypedText
        pendingTypedText = null
        _uiState.update {
            it.copy(
                progressState = TranslationProgressState.Idle,
                textInput = if (it.textInput.isBlank() && typedText != null) typedText else it.textInput
            )
        }
    }

    private fun showError(message: String) {
        _uiState.update { it.copy(progressState = TranslationProgressState.Error(message)) }
    }

    private fun retryAudioTranslation(
        recorded: RecordedAudio,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        if (_uiState.value.isOfflineModeForced) {
            // Recordings can only be translated in the cloud, which the user has since turned off.
            showError(string(R.string.retry_needs_cloud))
            return
        }
        launchTranslation { translateRecording(recorded, sourceHint, formality) }
    }

    private suspend fun translateRecording(
        recorded: RecordedAudio,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        val result = cloudRepository.translateAudio(
            audioBytes = recorded.bytes,
            mimeType = recorded.mimeType,
            sourceHint = sourceHint,
            formality = formality
        )
        showResult(result, formality, translatedOffline = false)
    }

    fun sendTypedText() {
        val state = _uiState.value
        val trimmed = state.textInput.trim()
        if (trimmed.isEmpty() || state.progressState is TranslationProgressState.Translating) return

        _uiState.update { it.copy(textInput = "") }
        submitTextTranslation(trimmed, state.composerLanguageHint, state.formality)
        pendingTypedText = trimmed
    }

    fun translateSamplePhrase(phrase: String, sourceHint: SupportedLanguage) {
        submitTextTranslation(phrase, sourceHint, _uiState.value.formality)
    }

    private fun submitTextTranslation(
        text: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality,
        alwaysOffline: Boolean = false
    ) {
        // The engine is chosen on every attempt, so Retry respects Offline-Only Mode.
        val action: () -> Unit = {
            val offline = alwaysOffline || _uiState.value.useOfflineEngine
            speechPlayer.stop()
            launchTranslation {
                if (offline) {
                    translateTextOffline(text, sourceHint, formality)
                } else {
                    translateTextInCloud(text, sourceHint, formality)
                }
            }
        }
        lastFailedAction = action
        action()
    }

    private suspend fun translateTextOffline(
        text: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        val result = withTimeout(OFFLINE_TIMEOUT_MS) {
            offlineRepository.translateOffline(sourceText = text, sourceHint = sourceHint)
        }
        showResult(result, formality, translatedOffline = true)
    }

    private suspend fun translateTextInCloud(
        text: String,
        sourceHint: SupportedLanguage?,
        formality: GermanFormality
    ) {
        val result = try {
            cloudRepository.translateText(
                sourceText = text,
                sourceHint = sourceHint,
                formality = formality
            )
        } catch (e: Exception) {
            val timedOut = e is TimeoutCancellationException
            if (e is CancellationException && !timedOut) throw e
            val canUseOffline = (timedOut || !_uiState.value.isOnline) &&
                withTimeoutOrNull(OFFLINE_READY_CHECK_MS) { offlineRepository.isReady() } == true
            if (!canUseOffline) throw e
            logFailure(TAG, "Cloud translation failed; using the offline pack", e)
            translateTextOffline(text, sourceHint, formality)
            return
        }
        showResult(result, formality, translatedOffline = false)
    }

    private fun showResult(
        result: TranslationResult,
        formality: GermanFormality,
        translatedOffline: Boolean
    ) {
        lastFailedAction = null
        appendMessageAndSpeak(
            TranslationMessage(
                detectedLanguage = result.detectedLanguage,
                targetLanguage = result.targetLanguage,
                originalText = result.originalText,
                translatedText = result.translatedText,
                formalityUsed = formality,
                translatedOffline = translatedOffline
            )
        )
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
        translationJob?.cancel()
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

    private fun string(@StringRes id: Int): String = getApplication<Application>().getString(id)

    private fun RecordingTarget.toLanguageHint(): SupportedLanguage? = when (this) {
        RecordingTarget.AUTO -> null
        RecordingTarget.ENGLISH -> SupportedLanguage.ENGLISH
        RecordingTarget.GERMAN -> SupportedLanguage.GERMAN
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder.release()
        offlineSpeechRecognizer.stopAndCancel()
        speechPlayer.release()
        offlineRepository.close()
        connectivityMonitor.release()
    }
}
