package com.medtech.quietloop.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.medtech.quietloop.QuietLoopApplication
import com.medtech.quietloop.ads.AdMobHelper
import com.medtech.quietloop.audio.MixerController
import com.medtech.quietloop.data.model.MixerUiState
import com.medtech.quietloop.data.model.SoundCatalog
import com.medtech.quietloop.data.model.SoundCategory
import com.medtech.quietloop.data.model.SoundTrack
import com.medtech.quietloop.data.model.UserSettings
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MixerScreen(
    app: QuietLoopApplication,
    mixerState: MixerUiState,
    settings: UserSettings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf<SoundCategory?>(null) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var customTimerMinutes by remember { mutableStateOf("45") }
    var unlockPromptTrack by remember { mutableStateOf<SoundTrack?>(null) }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }

    val hasPremium = settings.hasPremiumAccess()
    val filteredSounds = remember(selectedCategory) {
        if (selectedCategory == null) SoundCatalog.ALL_SOUNDS
        else SoundCatalog.ALL_SOUNDS.filter { it.category == selectedCategory }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Category Filter Bar
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (${SoundCatalog.ALL_SOUNDS.size})") }
            )
            SoundCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.displayName) }
                )
            }
        }

        snackbarMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredSounds, key = { it.id }) { track ->
                val volume = mixerState.activeTracks[track.id]
                val isActive = volume != null
                val isLocked = track.isPremium && !hasPremium

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isLocked) {
                                unlockPromptTrack = track
                            } else if (!isActive && mixerState.activeTracks.size >= SoundCatalog.MAX_SIMULTANEOUS_TRACKS) {
                                snackbarMessage = "Max ${SoundCatalog.MAX_SIMULTANEOUS_TRACKS} simultaneous sounds reached."
                            } else {
                                snackbarMessage = null
                                MixerController.toggleSound(context, track.id)
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = if (isActive) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    } else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = track.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = track.category.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Premium",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else if (isActive) {
                                Text(
                                    text = "${(volume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (isActive && volume != null) {
                            Slider(
                                value = volume,
                                onValueChange = { MixerController.setVolume(context, track.id, it) },
                                valueRange = 0.05f..1f
                            )
                        }
                    }
                }
            }
        }

        // Persistent Bottom Control Bar
        Surface(
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${mixerState.activeTracks.size}/${SoundCatalog.MAX_SIMULTANEOUS_TRACKS} active",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val timerText = mixerState.timerRemainingSeconds?.let { sec ->
                        String.format(Locale.US, "Sleep in %02d:%02d", sec / 60, sec % 60)
                    } ?: "No timer set"
                    Text(
                        text = timerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showTimerDialog = true }) {
                        Icon(Icons.Default.Timer, contentDescription = "Sleep Timer")
                    }
                    IconButton(
                        onClick = { MixerController.togglePlayPause(context) },
                        enabled = mixerState.activeTracks.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = if (mixerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause"
                        )
                    }
                    IconButton(
                        onClick = { MixerController.stopAll(context) },
                        enabled = mixerState.activeTracks.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop All")
                    }
                }
            }
        }
    }

    // Sleep Timer Dialog
    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            title = { Text("Sleep Timer (Fade-out: ${settings.fadeOutSeconds}s)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h", 120 to "2h").forEach { (mins, label) ->
                            OutlinedButton(onClick = {
                                MixerController.startTimer(context, mins, settings.fadeOutSeconds)
                                showTimerDialog = false
                            }) {
                                Text(label)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customTimerMinutes,
                        onValueChange = { customTimerMinutes = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Custom minutes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val mins = customTimerMinutes.toIntOrNull()?.coerceIn(1, 600) ?: 30
                            MixerController.startTimer(context, mins, settings.fadeOutSeconds)
                            showTimerDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Start Custom Timer")
                    }
                }
            },
            confirmButton = {
                if (mixerState.timerRemainingSeconds != null) {
                    TextButton(onClick = {
                        MixerController.cancelTimer(context)
                        showTimerDialog = false
                    }) { Text("Cancel Timer") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimerDialog = false }) { Text("Close") }
            }
        )
    }

    // 24h Rewarded Video Unlock Dialog
    unlockPromptTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { unlockPromptTrack = null },
            title = { Text("Unlock ${track.name}") },
            text = {
                Text("Watch a short video ad to unlock all premium sounds for 24 hours, or upgrade to QuietLoop Pro in Settings.")
            },
            confirmButton = {
                Button(onClick = {
                    val activity = context as? Activity
                    unlockPromptTrack = null
                    if (activity != null) {
                        AdMobHelper.showRewardedAd(
                            activity = activity,
                            onRewardEarned = {
                                scope.launch {
                                    app.settingsRepository.grant24HourRewardedUnlock()
                                    snackbarMessage = "All premium sounds unlocked for 24h!"
                                }
                            },
                            onFailed = { err ->
                                snackbarMessage = "Ad unavailable ($err). Try again later."
                            }
                        )
                    }
                }) {
                    Text("Watch Video (24h)")
                }
            },
            dismissButton = {
                TextButton(onClick = { unlockPromptTrack = null }) { Text("Later") }
            }
        )
    }
}
