package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChapterReadingProgress
import com.example.ui.ArabicAudioUiState
import com.example.ui.ArabicAudioStatus

@Composable
fun ChapterScrollProgressBar(
    progress: ChapterReadingProgress,
    modifier: Modifier = Modifier
) {
    val animatedFraction by animateFloatAsState(
        targetValue = progress.chapterFraction,
        animationSpec = tween(durationMillis = 160),
        label = "chapter_scroll_progress"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chapter_scroll_progress_container")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.chapter_progress_label,
                            progress.currentPageInChapter,
                            progress.totalPagesInChapter
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "${progress.percentageInt} %",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("chapter_scroll_progress_percent")
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedFraction },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .testTag("chapter_scroll_progress_bar")
            )
        }
    }
}

@Composable
fun ArabicAudioCompanionBar(
    audioState: ArabicAudioUiState,
    currentPage: Int,
    onPlayOrPause: () -> Unit,
    onStop: () -> Unit,
    onSelectSpeechRate: (Float) -> Unit,
    onOpenTtsSettings: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = audioState.status
    val isThisPageActive = audioState.activePageNumber == currentPage
    val showExpandedBar = status !is ArabicAudioStatus.Idle || audioState.hasCachedArabicForCurrentPage

    if (!showExpandedBar) return

    val containerColor = if (status is ArabicAudioStatus.Error) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (status is ArabicAudioStatus.Error) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (status is ArabicAudioStatus.Speaking && isThisPageActive) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("arabic_audio_companion_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (status is ArabicAudioStatus.PreparingArabic) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (status is ArabicAudioStatus.Speaking) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.Default.RecordVoiceOver
                            },
                            contentDescription = null,
                            tint = if (status is ArabicAudioStatus.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val titleText = when (status) {
                            is ArabicAudioStatus.PreparingArabic ->
                                stringResource(R.string.audio_extracting_arabic, status.pageNumber)
                            is ArabicAudioStatus.Speaking ->
                                stringResource(
                                    R.string.audio_speaking_page,
                                    status.pageNumber,
                                    status.chunkIndex + 1,
                                    status.totalChunks.coerceAtLeast(1)
                                )
                            is ArabicAudioStatus.Paused ->
                                stringResource(
                                    R.string.audio_paused_page,
                                    status.pageNumber,
                                    status.chunkIndex + 1,
                                    status.totalChunks.coerceAtLeast(1)
                                )
                            is ArabicAudioStatus.Error -> status.message
                            ArabicAudioStatus.Idle -> stringResource(R.string.audio_ready_cached, currentPage)
                        }
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (status is ArabicAudioStatus.Error) {
                        if (status.isMissingArabicVoice) {
                            TextButton(
                                onClick = onOpenTtsSettings,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("audio_open_tts_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.audio_install_voice))
                            }
                        }
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.testTag("audio_dismiss_error_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = contentColor
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onPlayOrPause,
                            enabled = status !is ArabicAudioStatus.PreparingArabic,
                            modifier = Modifier.testTag("audio_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (status is ArabicAudioStatus.Speaking && isThisPageActive) {
                                    Icons.Default.Pause
                                } else {
                                    Icons.Default.PlayArrow
                                },
                                contentDescription = stringResource(
                                    if (status is ArabicAudioStatus.Speaking && isThisPageActive) {
                                        R.string.audio_pause
                                    } else {
                                        R.string.audio_listen_arabic
                                    }
                                ),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (status is ArabicAudioStatus.Speaking || status is ArabicAudioStatus.Paused || status is ArabicAudioStatus.PreparingArabic) {
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier.testTag("audio_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = stringResource(R.string.audio_stop),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (status !is ArabicAudioStatus.Error) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audio_speed_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val speedOptions = listOf(
                        0.5f to "0.5x",
                        1.0f to "1x",
                        1.5f to "1.5x"
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_speed_selector")
                    ) {
                        speedOptions.forEachIndexed { index, (rate, label) ->
                            val selected = kotlin.math.abs(audioState.speechRate - rate) < 0.05f
                            SegmentedButton(
                                selected = selected,
                                onClick = { onSelectSpeechRate(rate) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = speedOptions.size
                                ),
                                modifier = Modifier.testTag(
                                    "audio_rate_${label.replace('.', '_')}"
                                )
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
