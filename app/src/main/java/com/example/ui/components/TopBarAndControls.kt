package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EnglishAccent
import com.example.model.GermanFormality
import com.example.model.InputMode
import com.example.model.OfflineModelState
import com.example.model.RecordingTarget
import com.example.model.SupportedLanguage
import com.example.ui.theme.BruckeTheme

@Composable
fun BruckeTopBar(
    formality: GermanFormality,
    autoSpeak: Boolean,
    englishAccent: EnglishAccent,
    useOfflineEngine: Boolean,
    offlineModelState: OfflineModelState,
    isDarkTheme: Boolean,
    hasMessages: Boolean,
    onToggleFormality: () -> Unit,
    onToggleFaceToFace: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleAccent: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenOfflineSettings: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BruckeTheme.colors

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mini interlocking bridge emblem echoing app icon
                    Box(modifier = Modifier.size(width = 28.dp, height = 20.dp)) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.CenterStart)
                                .border(3.dp, colors.germanAccent, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.CenterEnd)
                                .border(3.dp, colors.englishAccent, CircleShape)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.brand_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedInk
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FormalityPillToggle(
                        formality = formality,
                        onClick = onToggleFormality,
                        modifier = Modifier.testTag("formality_toggle")
                    )

                    IconButton(
                        onClick = onToggleFaceToFace,
                        modifier = Modifier.testTag("flip_screen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = stringResource(R.string.flip_screen_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    IconButton(
                        onClick = onClearClick,
                        enabled = hasMessages,
                        modifier = Modifier.testTag("clear_conversation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.clear_conversation_cd),
                            tint = if (hasMessages) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Secondary quiet utility strip for Cloud/Offline engine, Auto-Speak & US/UK accent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val engineCd = stringResource(R.string.engine_settings_cd)
                val enginePillBg = if (useOfflineEngine) colors.germanBubble else colors.englishBubble
                val enginePillColor = if (useOfflineEngine) colors.germanAccent else colors.englishAccent
                val engineBorder = if (useOfflineEngine) colors.germanBorder else colors.englishBorder
                val isPackReady = offlineModelState is OfflineModelState.Ready

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = enginePillBg,
                    border = BorderStroke(1.dp, engineBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenOfflineSettings)
                        .semantics { contentDescription = engineCd }
                        .testTag("offline_settings_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (useOfflineEngine) {
                                Icons.Filled.CloudOff
                            } else {
                                Icons.Filled.CloudDone
                            },
                            contentDescription = null,
                            tint = enginePillColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                useOfflineEngine && isPackReady -> stringResource(R.string.engine_offline)
                                useOfflineEngine -> "${stringResource(R.string.engine_offline)} !"
                                else -> stringResource(R.string.engine_cloud)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = enginePillColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val accentCd = stringResource(R.string.accent_toggle_cd)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleAccent)
                            .semantics { contentDescription = accentCd }
                            .testTag("accent_toggle_button")
                    ) {
                        Text(
                            text = "EN·${englishAccent.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.englishAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) {
                                Icons.Filled.LightMode
                            } else {
                                Icons.Filled.DarkMode
                            },
                            contentDescription = if (isDarkTheme) {
                                stringResource(R.string.theme_toggle_light_cd)
                            } else {
                                stringResource(R.string.theme_toggle_dark_cd)
                            },
                            tint = if (isDarkTheme) colors.germanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleAutoSpeak,
                        modifier = Modifier.testTag("auto_speak_button")
                    ) {
                        Icon(
                            imageVector = if (autoSpeak) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = if (autoSpeak) {
                                stringResource(R.string.auto_speak_on_cd)
                            } else {
                                stringResource(R.string.auto_speak_off_cd)
                            },
                            tint = if (autoSpeak) colors.englishAccent else colors.mutedInk,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colors.divider)
        }
    }
}

@Composable
fun FormalityPillToggle(
    formality: GermanFormality,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BruckeTheme.colors
    val toggleCd = stringResource(R.string.formality_toggle_cd)
    val thumbOffset by animateDpAsState(
        targetValue = if (formality == GermanFormality.CASUAL) 2.dp else 40.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "formality_thumb"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = toggleCd },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(78.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, colors.divider, RoundedCornerShape(17.dp))
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset, y = 2.dp)
                    .width(36.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.germanButton)
            )
            Row(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.formality_du),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (formality == GermanFormality.CASUAL) {
                            colors.onGermanButton
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.formality_sie),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (formality == GermanFormality.FORMAL) {
                            colors.onGermanButton
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun TranslatorBottomDock(
    inputMode: InputMode,
    startingRecording: RecordingTarget?,
    activeRecording: RecordingTarget?,
    amplitude: Float,
    elapsedMs: Long,
    liveTranscript: String,
    isTranslating: Boolean,
    isComposerVisible: Boolean,
    composerLanguageHint: SupportedLanguage?,
    textInput: String,
    onModeSelected: (InputMode) -> Unit,
    onMicClick: (RecordingTarget) -> Unit,
    onCancelRecording: () -> Unit,
    onOpenComposer: () -> Unit,
    onCloseComposer: () -> Unit,
    onTextInputChange: (String) -> Unit,
    onSendText: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BruckeTheme.colors

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.dockSurface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 1.dp, color = colors.divider)

            AnimatedVisibility(
                visible = liveTranscript.isNotBlank() && activeRecording != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, colors.divider)
                ) {
                    Text(
                        text = liveTranscript,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedVisibility(
                visible = isComposerVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                TextComposerBar(
                    textInput = textInput,
                    languageHint = composerLanguageHint,
                    isTranslating = isTranslating,
                    onTextChange = onTextInputChange,
                    onSend = onSendText,
                    onClose = onCloseComposer
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mode switch + keyboard fallback button row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ModeSegmentedControl(
                        inputMode = inputMode,
                        onModeSelected = onModeSelected
                    )

                    if (activeRecording != null) {
                        val seconds = (elapsedMs / 1000L).toInt()
                        val mins = seconds / 60
                        val rem = seconds % 60
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.recordingActive)
                            )
                            if (elapsedMs > 0L) {
                                Text(
                                    text = String.format("%d:%02d", mins, rem),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.recordingActive
                                )
                            }
                            IconButton(
                                onClick = onCancelRecording,
                                modifier = Modifier.testTag("cancel_recording_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cancel),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (isComposerVisible) onCloseComposer() else onOpenComposer()
                            },
                            modifier = Modifier.testTag("keyboard_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isComposerVisible) {
                                    Icons.Filled.Close
                                } else {
                                    Icons.Filled.Keyboard
                                },
                                contentDescription = if (isComposerVisible) {
                                    stringResource(R.string.close_keyboard_cd)
                                } else {
                                    stringResource(R.string.open_keyboard_cd)
                                },
                                tint = if (isComposerVisible) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Active Microphone Controls
                when (inputMode) {
                    InputMode.AUTO_DETECT -> {
                        val isRecording = activeRecording == RecordingTarget.AUTO
                        AutoDetectMicButton(
                            isStarting = startingRecording != null,
                            isRecording = isRecording,
                            isTranslating = isTranslating,
                            amplitude = amplitude,
                            onClick = { onMicClick(RecordingTarget.AUTO) }
                        )
                    }

                    InputMode.SPLIT_CONVERSATION -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SplitMicButton(
                                label = when (RecordingTarget.ENGLISH) {
                                    startingRecording -> stringResource(R.string.mic_starting)
                                    activeRecording -> stringResource(R.string.listening_english)
                                    else -> stringResource(R.string.speak_english)
                                },
                                codeBadge = "EN",
                                isRecording = activeRecording == RecordingTarget.ENGLISH,
                                containerColor = colors.englishButton,
                                contentColor = colors.onEnglishButton,
                                enabled = !isTranslating,
                                amplitude = if (activeRecording == RecordingTarget.ENGLISH) amplitude else 0f,
                                onClick = { onMicClick(RecordingTarget.ENGLISH) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("speak_english_button")
                            )

                            SplitMicButton(
                                label = when (RecordingTarget.GERMAN) {
                                    startingRecording -> stringResource(R.string.mic_starting)
                                    activeRecording -> stringResource(R.string.listening_german)
                                    else -> stringResource(R.string.speak_german)
                                },
                                codeBadge = "DE",
                                isRecording = activeRecording == RecordingTarget.GERMAN,
                                containerColor = colors.germanButton,
                                contentColor = colors.onGermanButton,
                                enabled = !isTranslating,
                                amplitude = if (activeRecording == RecordingTarget.GERMAN) amplitude else 0f,
                                onClick = { onMicClick(RecordingTarget.GERMAN) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("speak_german_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentedControl(
    inputMode: InputMode,
    onModeSelected: (InputMode) -> Unit
) {
    val colors = BruckeTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, colors.divider)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                InputMode.AUTO_DETECT to stringResource(R.string.mode_auto),
                InputMode.SPLIT_CONVERSATION to stringResource(R.string.mode_split)
            ).forEach { (mode, label) ->
                val selected = inputMode == mode
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    label = "mode_bg"
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(bg)
                        .clickable { onModeSelected(mode) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag(if (mode == InputMode.AUTO_DETECT) "mode_auto_chip" else "mode_split_chip"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoDetectMicButton(
    isStarting: Boolean,
    isRecording: Boolean,
    isTranslating: Boolean,
    amplitude: Float,
    onClick: () -> Unit
) {
    val colors = BruckeTheme.colors
    val targetScale = if (isRecording) 1f + (amplitude * 0.22f) else 1f
    val ringScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "mic_ring_scale"
    )
    val buttonColor by animateColorAsState(
        targetValue = when {
            isRecording -> colors.recordingActive
            isStarting || isTranslating -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else -> MaterialTheme.colorScheme.primary
        },
        label = "auto_mic_color"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(86.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .background(colors.recordingActive.copy(alpha = 0.22f))
                )
            } else {
                // Dual-accent subtle halo echoing English + German bridge
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(2.dp, colors.englishAccent.copy(alpha = 0.35f), CircleShape)
                )
            }

            Surface(
                shape = CircleShape,
                color = buttonColor,
                shadowElevation = if (isRecording) 8.dp else 4.dp,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isTranslating, onClick = onClick)
                    .testTag("auto_mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isRecording) {
                            stringResource(R.string.listening_auto)
                        } else {
                            stringResource(R.string.speak_auto)
                        },
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        Text(
            text = when {
                isStarting -> stringResource(R.string.mic_starting)
                isRecording -> stringResource(R.string.listening_auto)
                isTranslating -> stringResource(R.string.translating_label)
                else -> stringResource(R.string.speak_auto)
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (isRecording) colors.recordingActive else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SplitMicButton(
    label: String,
    codeBadge: String,
    isRecording: Boolean,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BruckeTheme.colors
    val activeBg by animateColorAsState(
        targetValue = if (isRecording) colors.recordingActive else containerColor,
        label = "split_mic_bg"
    )
    val activeFg by animateColorAsState(
        targetValue = if (isRecording) Color.White else contentColor,
        label = "split_mic_fg"
    )
    val pulseScale by animateFloatAsState(
        targetValue = if (isRecording) 1f + (amplitude * 0.05f) else 1f,
        label = "split_mic_scale"
    )

    Surface(
        modifier = modifier
            .heightIn(min = 66.dp)
            .scale(pulseScale)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (enabled) activeBg else activeBg.copy(alpha = 0.45f),
        shadowElevation = if (isRecording) 6.dp else 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(activeFg.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = null,
                    tint = activeFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = codeBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = activeFg.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = activeFg,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TextComposerBar(
    textInput: String,
    languageHint: SupportedLanguage?,
    isTranslating: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit
) {
    val placeholderRes = when (languageHint) {
        SupportedLanguage.ENGLISH -> R.string.type_english_placeholder
        SupportedLanguage.GERMAN -> R.string.type_german_placeholder
        null -> R.string.type_placeholder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = textInput,
            onValueChange = onTextChange,
            modifier = Modifier
                .weight(1f)
                .testTag("text_input_field"),
            placeholder = {
                Text(
                    text = stringResource(placeholderRes),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            supportingText = if (textInput.length >= 1100) {
                {
                    Text(
                        text = "${textInput.length} / ${com.example.ui.MAX_INPUT_CHARS}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (textInput.length >= com.example.ui.MAX_INPUT_CHARS) {
                            MaterialTheme.colorScheme.error
                        } else {
                            BruckeTheme.colors.mutedInk
                        }
                    )
                }
            } else {
                null
            },
            shape = RoundedCornerShape(18.dp),
            singleLine = false,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (textInput.isNotBlank() && !isTranslating) onSend() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = BruckeTheme.colors.divider,
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background
            )
        )

        val canSend = textInput.isNotBlank() && !isTranslating
        IconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.testTag("send_text_button")
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSend) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.send_cd),
                    tint = if (canSend) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
