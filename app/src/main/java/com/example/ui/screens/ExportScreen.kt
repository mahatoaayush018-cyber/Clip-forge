package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AspectRatioPreset
import com.example.data.ExportResolution
import com.example.data.ExportUiState
import com.example.data.FormatUtils
import com.example.data.SourceType
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.ScoreBadge
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AlertRose
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.HookAmber
import com.example.ui.theme.ScoreEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(
    project: VideoProjectEntity?,
    clips: List<ClipEntity>,
    focusClipId: Long,
    exportState: ExportUiState,
    onExportSingle: (VideoProjectEntity, ClipEntity, ExportResolution) -> Unit,
    onExportAll: (VideoProjectEntity, List<ClipEntity>, ExportResolution) -> Unit,
    onAttachLocalVideo: (Long, Uri) -> Unit,
    onUpdateClipAspect: (ClipEntity, AspectRatioPreset) -> Unit,
    onBuildShareIntent: (ClipEntity) -> Intent?,
    onDeleteClip: (ClipEntity) -> Unit,
    onResetExport: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedResolution by remember { mutableStateOf(ExportResolution.P1080) }
    var selectedAspect by remember { mutableStateOf(AspectRatioPreset.VERTICAL_9_16) }

    val attachLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && project != null) {
            onAttachLocalVideo(project.id, uri)
        }
    }

    val targetClips = remember(clips, focusClipId) {
        if (focusClipId > 0L) {
            clips.filter { it.id == focusClipId }.ifEmpty { clips }
        } else {
            clips
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = "Export MP4",
            subtitle = if (focusClipId > 0L) "Single clip to Phone Gallery" else "Batch export to Movies/ClipForge",
            onBack = onBack
        )

        if (project == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Project not found.", color = TextSecondary)
            }
            return
        }

        val isLocal = project.sourceType == SourceType.LOCAL_VIDEO.name
        val sourceMaxHeight = maxOf(project.widthPx, project.heightPx)
        val supports4k = sourceMaxHeight >= 2160 || sourceMaxHeight == 0

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isLocal) {
                item {
                    StudioCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = HookAmber)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Attach Source Video File", style = MaterialTheme.typography.titleMedium, color = HookAmber)
                            }
                            Text(
                                text = "YouTube URL projects store authorized metadata only. Attach your local MP4 copy to trim and save clips directly to your gallery.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            GradientPrimaryButton(
                                text = "Attach Local Video",
                                icon = Icons.Rounded.VideoLibrary,
                                onClick = {
                                    attachLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                testTag = "export_attach_video_button"
                            )
                        }
                    }
                }
            }

            item {
                StudioCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Export Settings (MP4)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Resolution",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportResolution.entries.forEach { res ->
                                val enabled = res != ExportResolution.UHD_4K || supports4k
                                FilterChip(
                                    selected = selectedResolution == res,
                                    enabled = enabled,
                                    onClick = { selectedResolution = res },
                                    label = {
                                        Text(if (res == ExportResolution.UHD_4K && !supports4k) "4K (N/A)" else res.label)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurpleContainer,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text(
                            text = "Target Format Ratio",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioPreset.entries.forEach { ratio ->
                                FilterChip(
                                    selected = selectedAspect == ratio,
                                    onClick = {
                                        selectedAspect = ratio
                                        targetClips.forEach { onUpdateClipAspect(it, ratio) }
                                    },
                                    label = { Text(ratio.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                        selectedLabelColor = ElectricBlue,
                                        containerColor = StudioSurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text(
                            text = "On-device export uses lossless MediaExtractor + MediaMuxer MP4 trimming directly into Movies/ClipForge with zero fees or watermarks. Source: ${FormatUtils.formatResolution(project.widthPx, project.heightPx)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            when (exportState) {
                is ExportUiState.Exporting -> {
                    item {
                        StudioCard(highlightBorder = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Exporting ${exportState.currentIndex}/${exportState.totalCount}: ${exportState.currentClipTitle}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                LinearProgressIndicator(
                                    progress = { exportState.progress },
                                    color = ElectricBlue,
                                    trackColor = StudioSurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                )
                                Text(
                                    text = "${(exportState.progress * 100).toInt()}% saved to gallery",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue
                                )
                            }
                        }
                    }
                }

                is ExportUiState.Success -> {
                    item {
                        StudioCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ScoreEmerald)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Saved to Gallery", style = MaterialTheme.typography.titleMedium, color = ScoreEmerald)
                                }
                                Text(exportState.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                OutlinedStudioButton(
                                    text = "Done",
                                    onClick = onResetExport,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                is ExportUiState.Error -> {
                    item {
                        StudioCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = AlertRose)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(exportState.message, style = MaterialTheme.typography.bodySmall, color = AlertRose)
                            }
                        }
                    }
                }

                ExportUiState.Idle -> Unit
            }

            if (targetClips.size > 1) {
                item {
                    GradientPrimaryButton(
                        text = "Export All ${targetClips.size} Clips (${selectedResolution.label} MP4)",
                        icon = Icons.Rounded.Download,
                        enabled = isLocal && exportState !is ExportUiState.Exporting,
                        onClick = { onExportAll(project, targetClips, selectedResolution) },
                        testTag = "export_screen_all_button"
                    )
                }
            }

            items(targetClips, key = { it.id }) { clip ->
                StudioCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ScoreBadge(score = clip.totalScore, rank = clip.rank, compact = true)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${FormatUtils.formatRange(clip.startSec, clip.endSec)} · ${clip.aspectRatio}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue
                                )
                                IconButton(onClick = { onDeleteClip(clip) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete clip",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Text(clip.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        if (!clip.exportedUri.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ScoreEmerald, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Saved to Movies/ClipForge (${clip.exportResolution ?: "MP4"})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ScoreEmerald
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradientPrimaryButton(
                                text = if (clip.exportedUri.isNullOrBlank()) "Save to Gallery" else "Re-export",
                                icon = Icons.Rounded.Download,
                                enabled = isLocal && exportState !is ExportUiState.Exporting,
                                onClick = { onExportSingle(project, clip, selectedResolution) },
                                modifier = Modifier.weight(1f),
                                testTag = "export_save_single_${clip.rank}"
                            )
                            if (!clip.exportedFilePath.isNullOrBlank()) {
                                OutlinedStudioButton(
                                    text = "Share",
                                    icon = Icons.Rounded.Share,
                                    onClick = {
                                        val shareIntent = onBuildShareIntent(clip)
                                        if (shareIntent != null) {
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Clip"))
                                        }
                                    },
                                    modifier = Modifier.weight(0.75f),
                                    testTag = "export_share_single_${clip.rank}"
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
