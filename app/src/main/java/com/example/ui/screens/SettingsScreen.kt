package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AspectRatioPreset
import com.example.data.CaptionStyle
import com.example.data.HookMode
import com.example.data.StudioPreferences
import com.example.ui.components.FreePersonalBadge
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AlertRose
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.ScoreEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: StudioPreferences,
    userEmail: String?,
    cloudProjectCount: Int,
    cloudClipCount: Int,
    isSyncingCloud: Boolean,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onUpdatePreferences: ((StudioPreferences) -> StudioPreferences) -> Unit,
    onClearAllHistory: () -> Unit
) {
    var backendUrlDraft by remember(preferences.selfHostedBackendUrl) {
        mutableStateOf(preferences.selfHostedBackendUrl)
    }
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = "Settings",
            subtitle = "Free personal studio & cloud sync"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudioCard(highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Google Cloud Sync", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Text(
                            text = userEmail ?: "Signed in with Google",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricBlue
                        )
                        Text(
                            text = "$cloudProjectCount projects · $cloudClipCount ranked clips synced privately in Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedStudioButton(
                                text = if (isSyncingCloud) "Syncing…" else "Sync Now",
                                icon = Icons.Rounded.Sync,
                                onClick = { if (!isSyncingCloud) onSyncNow() },
                                modifier = Modifier.weight(1f),
                                testTag = "settings_sync_now_button"
                            )
                            OutlinedStudioButton(
                                text = "Sign Out",
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                onClick = onSignOut,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_sign_out_button"
                            )
                        }
                    }
                }
            }

            item {
                StudioCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = ScoreEmerald, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Personal Edition — Always Free", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        FreePersonalBadge()
                        Text(
                            text = "No Pro tier, no subscriptions, no credit system, no ads, and no locked features. Every clipping, hook, scoring, and export capability is unlocked for personal use.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Default Clip Settings", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

                        Text("Target Clip Duration", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 45, 60, 90).forEach { sec ->
                                FilterChip(
                                    selected = preferences.defaultDurationSec == sec,
                                    onClick = { onUpdatePreferences { it.copy(defaultDurationSec = sec) } },
                                    label = { Text("${sec}s") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurpleContainer,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text("Default Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioPreset.entries.forEach { ratio ->
                                FilterChip(
                                    selected = preferences.defaultAspectRatio == ratio,
                                    onClick = { onUpdatePreferences { it.copy(defaultAspectRatio = ratio) } },
                                    label = { Text(ratio.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue.copy(alpha = 0.18f),
                                        selectedLabelColor = ElectricBlue,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text("Default Hook Mode", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HookMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.defaultHookMode == mode,
                                    onClick = { onUpdatePreferences { it.copy(defaultHookMode = mode) } },
                                    label = { Text(mode.shortLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurpleContainer,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text("Default Caption Style", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CaptionStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = preferences.defaultCaptionStyle == style,
                                    onClick = { onUpdatePreferences { it.copy(defaultCaptionStyle = style) } },
                                    label = { Text(style.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue.copy(alpha = 0.18f),
                                        selectedLabelColor = ElectricBlue,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Automation Defaults", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        SettingsSwitchRow("Auto speaker tracking", preferences.autoSpeakerTracking) { v ->
                            onUpdatePreferences { it.copy(autoSpeakerTracking = v) }
                        }
                        SettingsSwitchRow("Auto silence removal", preferences.autoSilenceRemoval) { v ->
                            onUpdatePreferences { it.copy(autoSilenceRemoval = v) }
                        }
                        SettingsSwitchRow("Dynamic zoom", preferences.dynamicZoom) { v ->
                            onUpdatePreferences { it.copy(dynamicZoom = v) }
                        }
                        SettingsSwitchRow("Word-by-word captions", preferences.wordByWordCaptions) { v ->
                            onUpdatePreferences { it.copy(wordByWordCaptions = v) }
                        }
                        SettingsSwitchRow("Smooth transitions", preferences.smoothTransitions) { v ->
                            onUpdatePreferences { it.copy(smoothTransitions = v) }
                        }
                    }
                }
            }

            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = ElectricBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Optional Self-Hosted Stack & Hardware", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "On-device processing handles metadata, frame sampling, MP4 trimming, and local SQLite storage with zero cost. For heavy 4K face-tracked subtitle burn-in or full Whisper transcription of multi-hour videos, connect an optional self-hosted Python FastAPI + FFmpeg + Whisper + OpenCV server on your own machine (8–16 GB RAM recommended; optional NVIDIA GPU speeds up Whisper & encoding).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = backendUrlDraft,
                            onValueChange = { backendUrlDraft = it },
                            label = { Text("Self-hosted FastAPI URL (optional)") },
                            placeholder = { Text("http://192.168.1.10:8000") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = StudioOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_backend_url_input")
                        )
                        OutlinedStudioButton(
                            text = "Save Server URL",
                            onClick = { onUpdatePreferences { it.copy(selfHostedBackendUrl = backendUrlDraft) } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Local Storage", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "All projects, clip timestamps, hooks, and scores are stored privately on this device via Room (SQLite).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedStudioButton(
                            text = "Clear All Local History",
                            icon = Icons.Rounded.DeleteForever,
                            onClick = { confirmClear = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "settings_clear_history_button"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all projects?") },
            text = { Text("This deletes every local project and clip record from ClipForge. Files already saved to your phone gallery will not be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        confirmClear = false
                    }
                ) { Text("Clear All", color = AlertRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = ElectricPurple,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = StudioSurfaceElevated
            )
        )
    }
}
