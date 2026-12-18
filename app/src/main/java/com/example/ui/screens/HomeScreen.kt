package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FormatUtils
import com.example.data.ProjectStatus
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.example.ui.components.FreePersonalBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.ScoreBadge
import com.example.ui.components.StudioCard
import com.example.ui.components.VideoThumbnailView
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.HookAmber
import com.example.ui.theme.ScoreEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    projects: List<VideoProjectEntity>,
    allClips: List<ClipEntity>,
    onImportVideo: () -> Unit,
    onPasteYouTube: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onPreviewClip: (Long) -> Unit,
    onOpenHistory: () -> Unit
) {
    val topClips = remember(allClips) {
        allClips.sortedByDescending { it.totalScore }.take(5)
    }
    val exportedCount = remember(allClips) {
        allClips.count { !it.exportedUri.isNullOrBlank() }
    }
    val bestScore = remember(allClips) {
        allClips.maxOfOrNull { it.totalScore } ?: 0
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            HeroStudioHeader(
                onImportVideo = onImportVideo,
                onPasteYouTube = onPasteYouTube
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Projects",
                    value = projects.size.toString(),
                    accent = ElectricPurple,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "AI Clips",
                    value = allClips.size.toString(),
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Top Score",
                    value = if (bestScore > 0) "$bestScore" else "—",
                    accent = ScoreEmerald,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Exported",
                    value = exportedCount.toString(),
                    accent = HookAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (projects.isEmpty()) {
            item {
                EmptyStudioOnboarding(
                    onImportVideo = onImportVideo,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            if (topClips.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Top Ranked Clips",
                        actionLabel = null,
                        onAction = null
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(topClips, key = { it.id }) { clip ->
                            TopClipCard(
                                clip = clip,
                                onClick = { onPreviewClip(clip.id) }
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Recent Projects",
                    actionLabel = "History",
                    onAction = onOpenHistory
                )
            }

            items(projects.take(4), key = { it.id }) { project ->
                ProjectRowCard(
                    project = project,
                    onClick = { onOpenProject(project.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item {
            WorkflowPillCard(modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun HeroStudioHeader(
    onImportVideo: () -> Unit,
    onPasteYouTube: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_studio),
            contentDescription = "ClipForge AI video editing studio backdrop",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            StudioBackground.copy(alpha = 0.25f),
                            StudioBackground.copy(alpha = 0.72f),
                            StudioBackground
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            StudioBackground.copy(alpha = 0.90f),
                            StudioBackground.copy(alpha = 0.50f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(listOf(ElectricPurple, ElectricBlue))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = "ClipForge logo",
                            tint = TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ClipForge",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                FreePersonalBadge()
            }

            Column {
                Text(
                    text = "Turn long videos into\nranked vertical clips",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "AI moment detection, punchy hooks, 0–100 scoring, and direct gallery export.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GradientPrimaryButton(
                        text = "Import Video",
                        icon = Icons.Rounded.Add,
                        onClick = onImportVideo,
                        modifier = Modifier.weight(1.15f),
                        testTag = "home_import_video_button"
                    )
                    OutlinedStudioButton(
                        text = "YouTube URL",
                        icon = Icons.Rounded.Link,
                        onClick = onPasteYouTube,
                        modifier = Modifier.weight(1f),
                        testTag = "home_youtube_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyStudioOnboarding(
    onImportVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier,
        highlightBorder = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_clips),
                contentDescription = "No generated clips yet",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Your clipping studio is ready",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pick any video from your gallery or paste a public YouTube link. Every generated clip includes a grounded hook, weighted score breakdown, and vertical editor.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            GradientPrimaryButton(
                text = "Start First Project",
                icon = Icons.Rounded.AutoAwesome,
                onClick = onImportVideo,
                testTag = "empty_start_project_button"
            )
        }
    }
}

@Composable
private fun TopClipCard(
    clip: ClipEntity,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(232.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("home_top_clip_card_${clip.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScoreBadge(score = clip.totalScore, rank = clip.rank, compact = true)
            Text(
                text = "${clip.durationSec}s",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = clip.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(HookAmber.copy(alpha = 0.10f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "Opening hook",
                tint = HookAmber,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = clip.hookTextOverlay,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = FormatUtils.formatRange(clip.startSec, clip.endSec),
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlue
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ElectricPurple.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Preview clip",
                    tint = ElectricPurple,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ProjectRowCard(
    project: VideoProjectEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    val statusColor = when (project.status) {
        ProjectStatus.COMPLETED.name -> ScoreEmerald
        ProjectStatus.ANALYZING.name -> ElectricBlue
        ProjectStatus.FAILED.name -> HookAmber
        else -> TextSecondary
    }
    val statusLabel = runCatching { ProjectStatus.valueOf(project.status).label }.getOrDefault(project.status)

    StudioCard(
        modifier = modifier.testTag("project_row_${project.id}"),
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumbnailView(
                thumbnailPath = project.thumbnailPath,
                contentDescription = "Thumbnail for ${project.title}",
                modifier = Modifier.size(width = 86.dp, height = 60.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (project.durationMs > 0) FormatUtils.formatDurationMs(project.durationMs) else "Metadata",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = " · ${project.clipCount} clips",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    if (project.topScore > 0) {
                        Text(
                            text = " · Best ${project.topScore}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ScoreEmerald
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun WorkflowPillCard(modifier: Modifier = Modifier) {
    val steps = listOf("Import", "AI Scan", "Hooks", "Rank", "Export")
    StudioCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = ElectricBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "FULL PERSONAL PIPELINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlue
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steps.forEachIndexed { index, step ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurfaceElevated)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}. $step",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
