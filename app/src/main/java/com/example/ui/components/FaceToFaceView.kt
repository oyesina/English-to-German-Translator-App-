package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.GermanFormality
import com.example.model.RecordingTarget
import com.example.model.SupportedLanguage
import com.example.model.TranslationMessage
import com.example.model.TranslationProgressState
import com.example.ui.theme.BruckeTheme

@Composable
fun FaceToFaceView(
    latestMessage: TranslationMessage?,
    formality: GermanFormality,
    startingRecording: RecordingTarget?,
    activeRecording: RecordingTarget?,
    progressState: TranslationProgressState,
    playingMessageId: String?,
    hasMessages: Boolean,
    onMicClick: (RecordingTarget) -> Unit,
    onReplayClick: (TranslationMessage) -> Unit,
    onToggleFormality: () -> Unit,
    onClearClick: () -> Unit,
    onCancelTranslation: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    notices: @Composable () -> Unit = {}
) {
    BackHandler(onBack = onExit)

    val colors = BruckeTheme.colors
    val isTranslating = progressState is TranslationProgressState.Translating

    // Partner sees the German side (rotated 180° at top)
    val partnerMainText = when {
        latestMessage == null -> stringResource(R.string.face_to_face_waiting_de)
        latestMessage.targetLanguage == SupportedLanguage.GERMAN -> latestMessage.translatedText
        else -> latestMessage.originalText
    }
    val partnerSubText = when {
        latestMessage == null -> null
        latestMessage.targetLanguage == SupportedLanguage.GERMAN -> latestMessage.originalText
        else -> latestMessage.translatedText
    }

    // You see the English side (upright at bottom)
    val userMainText = when {
        latestMessage == null -> stringResource(R.string.face_to_face_waiting)
        latestMessage.targetLanguage == SupportedLanguage.ENGLISH -> latestMessage.translatedText
        else -> latestMessage.originalText
    }
    val userSubText = when {
        latestMessage == null -> null
        latestMessage.targetLanguage == SupportedLanguage.ENGLISH -> latestMessage.originalText
        else -> latestMessage.translatedText
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // TOP HALF — Rotated 180° for the person sitting across the table (German side)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.germanBubble.copy(alpha = 0.55f))
                .statusBarsPadding()
                .graphicsLayer { rotationZ = 180f }
        ) {
            FaceToFaceHalfPane(
                languageBadge = "DE · ${stringResource(R.string.lang_german)}",
                roleHint = stringResource(R.string.face_to_face_partner_hint),
                mainText = partnerMainText,
                subText = partnerSubText,
                hasContent = latestMessage != null,
                isTranslating = isTranslating,
                isPlaying = latestMessage != null && playingMessageId == latestMessage.id,
                isRecording = activeRecording == RecordingTarget.GERMAN,
                buttonLabel = when (RecordingTarget.GERMAN) {
                    startingRecording -> stringResource(R.string.mic_starting)
                    activeRecording -> stringResource(R.string.listening_german)
                    else -> stringResource(R.string.speak_german)
                },
                accentColor = colors.germanAccent,
                onBubbleColor = colors.germanOnBubble,
                buttonColor = colors.germanButton,
                onButtonColor = colors.onGermanButton,
                borderColor = colors.germanBorder,
                onMicClick = { onMicClick(RecordingTarget.GERMAN) },
                onReplayClick = { latestMessage?.let(onReplayClick) },
                onCancelTranslation = onCancelTranslation,
                micTestTag = "f2f_german_mic_button"
            )
        }

        // CENTER BRIDGE BAR — Slim shared controls between both sides
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, colors.divider)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("exit_flip_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.exit_flip_cd),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.face_to_face_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FormalityPillToggle(
                        formality = formality,
                        onClick = onToggleFormality,
                        modifier = Modifier.testTag("f2f_formality_toggle")
                    )
                }

                IconButton(
                    onClick = onClearClick,
                    enabled = hasMessages,
                    modifier = Modifier.testTag("f2f_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.clear_conversation_cd),
                        tint = if (hasMessages) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        }
                    )
                }
            }
        }

        // BOTTOM HALF — Upright for you (English side), including errors and notices
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.englishBubble.copy(alpha = 0.55f))
                .navigationBarsPadding()
        ) {
            notices()
            FaceToFaceHalfPane(
                languageBadge = "EN · ${stringResource(R.string.lang_english)}",
                roleHint = stringResource(R.string.face_to_face_you_hint),
                mainText = userMainText,
                subText = userSubText,
                hasContent = latestMessage != null,
                isTranslating = isTranslating,
                isPlaying = latestMessage != null && playingMessageId == latestMessage.id,
                isRecording = activeRecording == RecordingTarget.ENGLISH,
                buttonLabel = when (RecordingTarget.ENGLISH) {
                    startingRecording -> stringResource(R.string.mic_starting)
                    activeRecording -> stringResource(R.string.listening_english)
                    else -> stringResource(R.string.speak_english)
                },
                accentColor = colors.englishAccent,
                onBubbleColor = colors.englishOnBubble,
                buttonColor = colors.englishButton,
                onButtonColor = colors.onEnglishButton,
                borderColor = colors.englishBorder,
                onMicClick = { onMicClick(RecordingTarget.ENGLISH) },
                onReplayClick = { latestMessage?.let(onReplayClick) },
                onCancelTranslation = onCancelTranslation,
                micTestTag = "f2f_english_mic_button"
            )
        }
    }
}

@Composable
private fun FaceToFaceHalfPane(
    languageBadge: String,
    roleHint: String,
    mainText: String,
    subText: String?,
    hasContent: Boolean,
    isTranslating: Boolean,
    isPlaying: Boolean,
    isRecording: Boolean,
    buttonLabel: String,
    accentColor: Color,
    onBubbleColor: Color,
    buttonColor: Color,
    onButtonColor: Color,
    borderColor: Color,
    onMicClick: () -> Unit,
    onReplayClick: () -> Unit,
    onCancelTranslation: () -> Unit,
    micTestTag: String
) {
    val colors = BruckeTheme.colors
    val activeBg by animateColorAsState(
        targetValue = if (isRecording) colors.recordingActive else buttonColor,
        label = "f2f_mic_bg"
    )
    val activeFg by animateColorAsState(
        targetValue = if (isRecording) Color.White else onButtonColor,
        label = "f2f_mic_fg"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Text(
                    text = languageBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = roleHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = onBubbleColor.copy(alpha = 0.65f)
                )
                if (hasContent) {
                    IconButton(onClick = onReplayClick) {
                        Icon(
                            imageVector = if (isPlaying) {
                                Icons.Filled.Stop
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = if (isPlaying) {
                                stringResource(R.string.stop_audio_cd)
                            } else {
                                stringResource(R.string.replay_audio_cd)
                            },
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isTranslating) {
                TranslatingIndicatorBubble(onCancel = onCancelTranslation)
            } else {
                Text(
                    text = mainText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = if (hasContent) 28.sp else 20.sp,
                        lineHeight = if (hasContent) 34.sp else 26.sp
                    ),
                    color = if (hasContent) onBubbleColor else onBubbleColor.copy(alpha = 0.55f),
                    textAlign = TextAlign.Center
                )

                if (!subText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onBubbleColor.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = !isTranslating, onClick = onMicClick)
                .testTag(micTestTag),
            shape = RoundedCornerShape(20.dp),
            color = if (isTranslating) activeBg.copy(alpha = 0.45f) else activeBg,
            shadowElevation = if (isRecording) 6.dp else 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(activeFg.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = null,
                        tint = activeFg,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = activeFg,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
