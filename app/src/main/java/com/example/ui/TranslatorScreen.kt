package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.RecordingTarget
import com.example.model.TranslationProgressState
import com.example.ui.components.BruckeTopBar
import com.example.ui.components.FaceToFaceView
import com.example.ui.components.OfflineSettingsSheet
import com.example.ui.components.TranslatingIndicatorBubble
import com.example.ui.components.TranslationMessageBubble
import com.example.ui.components.TranslatorBottomDock
import com.example.ui.components.WelcomeEmptyState
import kotlinx.coroutines.launch

@Composable
fun TranslatorScreen(
    isDarkTheme: Boolean,
    viewModel: TranslatorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val copiedLabel = stringResource(R.string.copied_snackbar)

    var pendingRecordingTarget by remember { mutableStateOf<RecordingTarget?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingRecordingTarget
        pendingRecordingTarget = null
        if (granted && pending != null) {
            viewModel.onMicButtonPressed(pending)
        } else if (!granted) {
            viewModel.onMicPermissionDenied()
        }
    }

    val handleMicRequest: (RecordingTarget) -> Unit = { target ->
        if (uiState.activeRecording != null) {
            viewModel.onMicButtonPressed(target)
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                viewModel.onMicButtonPressed(target)
            } else {
                pendingRecordingTarget = target
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Brücke translation", text))
        scope.launch {
            snackbarHostState.showSnackbar(copiedLabel)
        }
    }

    // Auto-scroll to latest message when a translation arrives or begins
    LaunchedEffect(uiState.messages.size, uiState.progressState) {
        val totalItems = uiState.messages.size +
            if (uiState.progressState is TranslationProgressState.Translating) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    // Shown in both the normal and the face-to-face layout
    val notices: @Composable () -> Unit = {
        AnimatedVisibility(visible = uiState.progressState is TranslationProgressState.Error) {
            val errorMsg = (uiState.progressState as? TranslationProgressState.Error)?.message
                .orEmpty()
            ErrorBanner(
                message = errorMsg,
                onRetry = viewModel::retryLastTranslation,
                onDismiss = viewModel::dismissError
            )
        }

        AnimatedVisibility(visible = !uiState.infoBannerMessage.isNullOrBlank()) {
            InfoBanner(
                message = uiState.infoBannerMessage.orEmpty(),
                onDismiss = viewModel::dismissInfoBanner
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AnimatedContent(
            targetState = uiState.isFaceToFaceMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "face_to_face_transition"
        ) { faceToFace ->
            if (faceToFace) {
                FaceToFaceView(
                    latestMessage = uiState.messages.lastOrNull(),
                    formality = uiState.formality,
                    startingRecording = uiState.startingRecording,
                    activeRecording = uiState.activeRecording,
                    progressState = uiState.progressState,
                    playingMessageId = uiState.playingMessageId,
                    hasMessages = uiState.messages.isNotEmpty(),
                    onMicClick = handleMicRequest,
                    onReplayClick = viewModel::replayMessage,
                    onToggleFormality = viewModel::toggleFormality,
                    onClearClick = viewModel::requestClearConversation,
                    onCancelTranslation = viewModel::cancelTranslation,
                    onExit = viewModel::exitFaceToFaceMode,
                    notices = notices
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                ) {
                    BruckeTopBar(
                        formality = uiState.formality,
                        autoSpeak = uiState.autoSpeak,
                        englishAccent = uiState.englishAccent,
                        useOfflineEngine = uiState.useOfflineEngine,
                        offlineModelState = uiState.offlineModelState,
                        isDarkTheme = isDarkTheme,
                        hasMessages = uiState.messages.isNotEmpty(),
                        onToggleFormality = viewModel::toggleFormality,
                        onToggleFaceToFace = viewModel::toggleFaceToFaceMode,
                        onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                        onToggleAccent = viewModel::toggleEnglishAccent,
                        onToggleTheme = { viewModel.toggleLightDark(isDarkTheme) },
                        onOpenOfflineSettings = viewModel::openOfflineSheet,
                        onClearClick = viewModel::requestClearConversation
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 680.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            notices()

                            if (uiState.messages.isEmpty() &&
                                uiState.progressState !is TranslationProgressState.Translating
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WelcomeEmptyState(
                                        onSamplePhraseClick = viewModel::translateSamplePhrase
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .testTag("conversation_list"),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = uiState.messages,
                                        key = { it.id }
                                    ) { message ->
                                        TranslationMessageBubble(
                                            message = message,
                                            isPlaying = uiState.playingMessageId == message.id,
                                            onReplayClick = { viewModel.replayMessage(message) },
                                            onCopyClick = { copyToClipboard(message.translatedText) }
                                        )
                                    }

                                    if (uiState.progressState is TranslationProgressState.Translating) {
                                        item(key = "translating_indicator") {
                                            TranslatingIndicatorBubble(onCancel = viewModel::cancelTranslation)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TranslatorBottomDock(
                        inputMode = uiState.inputMode,
                        startingRecording = uiState.startingRecording,
                        activeRecording = uiState.activeRecording,
                        amplitude = uiState.recordingAmplitude,
                        elapsedMs = uiState.recordingElapsedMs,
                        liveTranscript = uiState.liveTranscript,
                        isTranslating = uiState.progressState is TranslationProgressState.Translating,
                        isComposerVisible = uiState.isComposerVisible,
                        composerLanguageHint = uiState.composerLanguageHint,
                        textInput = uiState.textInput,
                        onModeSelected = viewModel::setInputMode,
                        onMicClick = handleMicRequest,
                        onCancelRecording = viewModel::cancelRecording,
                        onOpenComposer = { viewModel.openComposer(null) },
                        onCloseComposer = viewModel::closeComposer,
                        onTextInputChange = viewModel::updateTextInput,
                        onSendText = viewModel::sendTypedText
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 140.dp)
        )
    }

    if (uiState.showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissClearDialog,
            title = { Text(stringResource(R.string.clear_dialog_title)) },
            text = { Text(stringResource(R.string.clear_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmClearConversation,
                    modifier = Modifier.testTag("confirm_clear_button")
                ) {
                    Text(
                        text = stringResource(R.string.clear_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissClearDialog) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (uiState.showMicPermissionRationale) {
        AlertDialog(
            onDismissRequest = viewModel::dismissMicPermissionRationale,
            title = { Text(stringResource(R.string.mic_permission_title)) },
            text = { Text(stringResource(R.string.mic_permission_denied)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissMicPermissionRationale()
                    viewModel.openComposer(null)
                }) {
                    Text(stringResource(R.string.open_keyboard_cd))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissMicPermissionRationale) {
                    Text(stringResource(R.string.dismiss))
                }
            }
        )
    }

    if (uiState.showOfflineSheet) {
        OfflineSettingsSheet(
            isOnline = uiState.isOnline,
            isOfflineModeForced = uiState.isOfflineModeForced,
            modelState = uiState.offlineModelState,
            themeMode = uiState.themeMode,
            onSelectThemeMode = viewModel::setThemeMode,
            onToggleOfflineModeForced = viewModel::setOfflineModeForced,
            onDownloadClick = viewModel::downloadOfflineModels,
            onRemoveClick = viewModel::deleteOfflineModels,
            onDismiss = viewModel::closeOfflineSheet
        )
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("error_banner"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(R.string.retry_label),
                    color = MaterialTheme.colorScheme.error
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.dismiss),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun InfoBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.dismiss),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
