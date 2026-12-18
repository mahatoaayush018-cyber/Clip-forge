package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClipFilter
import com.example.data.FormatUtils
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.example.ui.components.ClipForgeSubtleGlowGradient
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HookPill
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.ScoreBadge
import com.example.ui.components.ScoreBreakdownBar
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AlertRose
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.HookAmber
import com.example.ui.theme.ScoreEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RankedClipsScreen(
    project: VideoProjectEntity?,
    clips: List<ClipEntity>,
    selectedFilter: ClipFilter,
    onSelectFilter: (ClipFilter) -> Unit,
    onPreviewClip: (Long) -> Unit,
    onEditClip: (Long) -> Unit,
    onExportClip: (Long) -> Unit,
    onExportAll: () -> Unit,
    onRenameClip: (Long, String) -> Unit,
    onDeleteClip: (ClipEntity) -> Unit,
    onReanalyze: () -> Unit,
    onBack: () -> Unit
) {
    var clipToRename by remember { mutableStateOf<ClipEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var clipToDelete by remember { mutableStateOf<ClipEntity?>(null) }

    val filteredClips = remember(clips, selectedFilter) {
        val base = when (selectedFilter) {
            ClipFilter.ALL -> clips
            ClipFilter.BEST -> clips.filter { it.totalScore >= 82 }
            ClipFilter.HIGHEST_HOOK -> clips.sortedByDescending { it.hookStrengthScore }
            ClipFilter.FUNNIEST -> clips.filter { it.category.equals("FUNNY", true) || it.hookStyle.equals("FUNNY", true) }
            ClipFilter.EMOTIONAL -> clips.filter { it.category.equals("EMOTIONAL", true) || it.hookStyle.equals("EMOTIONAL", true) }
            ClipFilter.SURPRISING -> clips.filter {
                it.category.equals("SURPRISING", true) ||
                    it.category.equals("TWIST", true) ||
                    it.category.equals("REACTION", true)
            }
        }
        if (selectedFilter == ClipFilter.HIGHEST_HOOK) base else base.sortedByDescending { it.totalScore }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = "Ranked Clips",
            subtitle = project?.let { "${it.title} · ${clips.size} clips" } ?: "${clips.size} clips",
            onBack = onBack,
            trailing = {
                if (clips.isNotEmpty()) {
                    IconButton(
                        onClick = onExportAll,
                        modifier = Modifier.testTag("ranked_export_all_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Export all clips",
                            tint = ElectricBlue
                        )
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClipFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricPurpleContainer,
                        selectedLabelColor = TextPrimary,
                        containerColor = StudioSurfaceElevated,
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        if (filteredClips.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (clips.isEmpty()) "No clips generated yet" else "No clips match this filter",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = if (clips.isEmpty()) {
                            "Run AI analysis to detect the strongest moments and rank them automatically."
                        } else {
                            "Try switching to All Clips to inspect every ranked moment."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    if (clips.isEmpty()) {
                        GradientPrimaryButton(
                            text = "Analyze Video",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onReanalyze
                        )
                    } else {
                        OutlinedStudioButton(
                            text = "Show All Clips",
                            onClick = { onSelectFilter(ClipFilter.ALL) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filteredClips, key = { it.id }) { clip ->
                    RankedClipCard(
                        clip = clip,
                        isHeroBest = clip.rank == 1 && selectedFilter == ClipFilter.ALL,
                        onPreview = { onPreviewClip(clip.id) },
                        onEdit = { onEditClip(clip.id) },
                        onExport = { onExportClip(clip.id) },
                        onRename = {
                            renameText = clip.title
                            clipToRename = clip
                        },
                        onDelete = { clipToDelete = clip }
                    )
                }

                item {
                    GradientPrimaryButton(
                        text = "Export All ${clips.size} Clips",
                        icon = Icons.Rounded.Download,
                        onClick = onExportAll,
                        testTag = "export_all_clips_button"
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (clipToRename != null) {
        val target = clipToRename!!
        AlertDialog(
            onDismissRequest = { clipToRename = null },
            title = { Text("Rename Clip") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Clip Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameClip(target.id, renameText)
                        clipToRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { clipToRename = null }) { Text("Cancel") }
            }
        )
    }

    if (clipToDelete != null) {
        val target = clipToDelete!!
        AlertDialog(
            onDismissRequest = { clipToDelete = null },
            title = { Text("Delete Clip?") },
            text = { Text("Remove '${target.title}'? Remaining clips will be re-ranked automatically.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteClip(target)
                        clipToDelete = null
                    }
                ) { Text("Delete", color = AlertRose) }
            },
            dismissButton = {
                TextButton(onClick = { clipToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RankedClipCard(
    clip: ClipEntity,
    isHeroBest: Boolean,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var showBreakdown by remember { mutableStateOf(isHeroBest) }

    StudioCard(
        highlightBorder = isHeroBest,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("ranked_clip_card_${clip.rank}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isHeroBest) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ClipForgeSubtleGlowGradient)
                        .border(1.dp, ElectricPurple.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "RANK #1 – BEST CLIP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricBlue
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScoreBadge(score = clip.totalScore, rank = clip.rank)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${FormatUtils.formatRange(clip.startSec, clip.endSec)} (${clip.durationSec}s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlue
                    )
                    IconButton(onClick = onRename) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename clip",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete clip",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = clip.title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TagChip(text = clip.category, color = ElectricPurple)
                TagChip(text = FormatUtils.scoreTierLabel(clip.totalScore), color = ScoreEmerald)
                if (!clip.exportedUri.isNullOrBlank()) {
                    TagChip(text = "EXPORTED", color = ElectricBlue)
                }
            }

            HookPill(
                text = clip.hookTextOverlay,
                styleLabel = clip.hookStyle
            )

            Text(
                text = clip.scoreReason,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showBreakdown = !showBreakdown }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Score breakdown (7 weighted criteria)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlue
                )
                Icon(
                    imageVector = if (showBreakdown) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showBreakdown) "Collapse breakdown" else "Expand breakdown",
                    tint = ElectricBlue
                )
            }

            AnimatedVisibility(visible = showBreakdown) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioSurfaceElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoreBreakdownBar("Hook strength", clip.hookStrengthScore, 25, HookAmber)
                    ScoreBreakdownBar("Interestingness", clip.interestingnessScore, 20, ElectricPurple)
                    ScoreBreakdownBar("Entertainment value", clip.entertainmentScore, 15, ElectricBlue)
                    ScoreBreakdownBar("Emotional impact", clip.emotionalImpactScore, 15, ScoreEmerald)
                    ScoreBreakdownBar("Context completeness", clip.contextCompletenessScore, 10, ElectricBlue)
                    ScoreBreakdownBar("Audio & visual quality", clip.audioVisualQualityScore, 10, ElectricPurple)
                    ScoreBreakdownBar("Ending strength", clip.endingStrengthScore, 5, HookAmber)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradientPrimaryButton(
                    text = "Preview",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onPreview,
                    modifier = Modifier.weight(1f),
                    testTag = "preview_clip_${clip.rank}"
                )
                OutlinedStudioButton(
                    text = "Edit",
                    icon = Icons.Rounded.Tune,
                    onClick = onEdit,
                    modifier = Modifier.weight(0.9f),
                    testTag = "edit_clip_${clip.rank}"
                )
                OutlinedStudioButton(
                    text = "Export",
                    icon = Icons.Rounded.Download,
                    onClick = onExport,
                    modifier = Modifier.weight(0.95f),
                    testTag = "export_clip_${clip.rank}"
                )
            }
        }
    }
}

@Composable
private fun TagChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}
