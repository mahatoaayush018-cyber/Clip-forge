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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.example.data.BackgroundMusicPreset
import com.example.data.CaptionStyle
import com.example.data.FormatUtils
import com.example.data.HookMode
import com.example.data.HookStyle
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.HookAmber
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    clip: ClipEntity?,
    project: VideoProjectEntity?,
    isRegeneratingHook: Boolean,
    onSaveClip: (ClipEntity) -> Unit,
    onRegenerateHook: (ClipEntity, HookStyle) -> Unit,
    onPreviewClip: (Long) -> Unit,
    onExportClip: (Long, Long) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = "Clip Editor",
            subtitle = clip?.title,
            onBack = onBack
        )

        if (clip == null || project == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Clip not found.", color = TextSecondary)
            }
            return
        }

        val maxSec = ((project.durationMs / 1000L).toInt().takeIf { it > clip.endSec } ?: maxOf(clip.endSec + 60, 120))
            .coerceAtLeast(15)

        var title by remember(clip.id) { mutableStateOf(clip.title) }
        var hookText by remember(clip.id, clip.hookTextOverlay) { mutableStateOf(clip.hookTextOverlay) }
        var hookStyle by remember(clip.id, clip.hookStyle) {
            mutableStateOf(runCatching { HookStyle.valueOf(clip.hookStyle) }.getOrDefault(HookStyle.CURIOSITY))
        }
        var hookMode by remember(clip.id, clip.hookMode) {
            mutableStateOf(runCatching { HookMode.valueOf(clip.hookMode) }.getOrDefault(HookMode.BOTH))
        }
        var captionStyle by remember(clip.id, clip.captionStyle) {
            mutableStateOf(runCatching { CaptionStyle.valueOf(clip.captionStyle) }.getOrDefault(CaptionStyle.STUDIO_POP))
        }
        var aspectRatio by remember(clip.id, clip.aspectRatio) {
            mutableStateOf(runCatching { AspectRatioPreset.valueOf(clip.aspectRatio) }.getOrDefault(AspectRatioPreset.VERTICAL_9_16))
        }
        var musicPreset by remember(clip.id, clip.backgroundMusic) {
            mutableStateOf(runCatching { BackgroundMusicPreset.valueOf(clip.backgroundMusic) }.getOrDefault(BackgroundMusicPreset.NONE))
        }
        var trimRange by remember(clip.id, clip.startSec, clip.endSec) {
            mutableStateOf(clip.startSec.toFloat()..clip.endSec.toFloat())
        }
        var wordByWord by remember(clip.id) { mutableStateOf(clip.wordByWordCaptions) }
        var speakerTracking by remember(clip.id) { mutableStateOf(clip.speakerTracking) }
        var dynamicZoom by remember(clip.id) { mutableStateOf(clip.dynamicZoom) }
        var silenceRemoval by remember(clip.id) { mutableStateOf(clip.silenceRemoval) }
        var smoothTransitions by remember(clip.id) { mutableStateOf(clip.smoothTransitions) }

        fun currentEdited(): ClipEntity = clip.copy(
            title = title.trim().ifBlank { clip.title },
            startSec = trimRange.start.toInt().coerceAtLeast(0),
            endSec = trimRange.endInclusive.toInt().coerceAtLeast(trimRange.start.toInt() + 5),
            hookStyle = hookStyle.name,
            hookMode = hookMode.name,
            hookTextOverlay = hookText.trim().ifBlank { clip.hookTextOverlay },
            captionStyle = captionStyle.name,
            aspectRatio = aspectRatio.name,
            backgroundMusic = musicPreset.name,
            wordByWordCaptions = wordByWord,
            speakerTracking = speakerTracking,
            dynamicZoom = dynamicZoom,
            silenceRemoval = silenceRemoval,
            smoothTransitions = smoothTransitions
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Clip Title & Trim Range
            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Clip Title") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricPurple,
                                unfocusedBorderColor = StudioOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_title_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Trim Range", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "${FormatUtils.formatRange(trimRange.start.toInt(), trimRange.endInclusive.toInt())} (${(trimRange.endInclusive - trimRange.start).toInt()}s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                        }

                        RangeSlider(
                            value = trimRange,
                            onValueChange = { range ->
                                if (range.endInclusive - range.start >= 5f) {
                                    trimRange = range
                                }
                            },
                            valueRange = 0f..maxSec.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricBlue,
                                activeTrackColor = ElectricPurple,
                                inactiveTrackColor = StudioOutline
                            )
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 45, 60, 90).forEach { sec ->
                                FilterChip(
                                    selected = (trimRange.endInclusive - trimRange.start).toInt() == sec,
                                    onClick = {
                                        val s = trimRange.start.toInt()
                                        val e = (s + sec).coerceAtMost(maxSec)
                                        trimRange = s.toFloat()..maxOf(s + 5, e).toFloat()
                                    },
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
                    }
                }
            }

            // Opening Hook Editor + AI Hook Regeneration
            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Opening Hook", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        OutlinedTextField(
                            value = hookText,
                            onValueChange = { hookText = it },
                            label = { Text("Hook Text Overlay") },
                            maxLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = HookAmber,
                                unfocusedBorderColor = StudioOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_hook_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HookStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = hookStyle == style,
                                    onClick = { hookStyle = style },
                                    label = { Text(style.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = HookAmber.copy(alpha = 0.2f),
                                        selectedLabelColor = HookAmber,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HookMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = hookMode == mode,
                                    onClick = { hookMode = mode },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue.copy(alpha = 0.18f),
                                        selectedLabelColor = ElectricBlue,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                        OutlinedStudioButton(
                            text = if (isRegeneratingHook) "Generating Hook…" else "Regenerate Hook with AI",
                            icon = if (isRegeneratingHook) null else Icons.Rounded.AutoAwesome,
                            onClick = {
                                if (!isRegeneratingHook) {
                                    onRegenerateHook(currentEdited(), hookStyle)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "editor_regenerate_hook_button"
                        )
                        if (isRegeneratingHook) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ElectricBlue)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Crafting fresh ${hookStyle.label.lowercase()} hook…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            // Format & Caption Styles
            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Aspect Ratio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioPreset.entries.forEach { ratio ->
                                FilterChip(
                                    selected = aspectRatio == ratio,
                                    onClick = { aspectRatio = ratio },
                                    label = { Text(ratio.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurpleContainer,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text("Animated Caption Style", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CaptionStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = captionStyle == style,
                                    onClick = { captionStyle = style },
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

                        Text("Background Music (Authorized)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BackgroundMusicPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = musicPreset == preset,
                                    onClick = { musicPreset = preset },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurpleContainer,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Auto Editing Toggles
            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Smart Editing Automation", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        EditorToggleRow("Word-by-word caption highlight", wordByWord) { wordByWord = it }
                        EditorToggleRow("Auto speaker tracking & smart crop", speakerTracking) { speakerTracking = it }
                        EditorToggleRow("Dynamic zoom emphasis", dynamicZoom) { dynamicZoom = it }
                        EditorToggleRow("Auto silence removal", silenceRemoval) { silenceRemoval = it }
                        EditorToggleRow("Smooth transitions", smoothTransitions) { smoothTransitions = it }
                    }
                }
            }

            // Save & Export Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientPrimaryButton(
                        text = "Save & Preview",
                        icon = Icons.Rounded.Check,
                        onClick = {
                            onSaveClip(currentEdited())
                            onPreviewClip(clip.id)
                        },
                        testTag = "editor_save_button"
                    )
                    OutlinedStudioButton(
                        text = "Save & Go to Export",
                        icon = Icons.Rounded.Download,
                        onClick = {
                            onSaveClip(currentEdited())
                            onExportClip(project.id, clip.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "editor_export_button"
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun EditorToggleRow(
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
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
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
