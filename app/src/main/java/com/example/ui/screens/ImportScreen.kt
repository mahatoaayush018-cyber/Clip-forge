package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FormatUtils
import com.example.data.HookMode
import com.example.data.HookStyle
import com.example.data.ImportedVideoMeta
import com.example.data.SourceType
import com.example.data.StudioPreferences
import com.example.ui.ImportPreviewState
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.VideoThumbnailView
import com.example.ui.theme.AlertRose
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.HookAmber
import com.example.ui.theme.ScoreEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportScreen(
    importState: ImportPreviewState,
    preferences: StudioPreferences,
    onPickLocalVideo: (Uri) -> Unit,
    onFetchYouTubeUrl: (String) -> Unit,
    onResetImport: () -> Unit,
    onStartAnalysis: (
        meta: ImportedVideoMeta,
        targetDurationSec: Int,
        hookStyle: HookStyle,
        hookMode: HookMode,
        transcriptInput: String
    ) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Gallery/File, 1 = YouTube URL
    var youtubeUrl by remember { mutableStateOf("") }
    var transcriptInput by remember { mutableStateOf("") }
    var targetDurationSec by remember(preferences.defaultDurationSec) {
        mutableIntStateOf(preferences.defaultDurationSec)
    }
    var selectedHookStyle by remember(preferences.defaultHookStyle) {
        mutableStateOf(preferences.defaultHookStyle)
    }
    var selectedHookMode by remember(preferences.defaultHookMode) {
        mutableStateOf(preferences.defaultHookMode)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickLocalVideo(uri)
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickLocalVideo(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = "Import Video",
            subtitle = "Zero-permission gallery picker or YouTube link",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_import_banner),
                        contentDescription = "Wide video morphing into 9:16 vertical clips",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(StudioBackground.copy(alpha = 0.85f), StudioBackground.copy(alpha = 0.25f))
                                )
                            )
                            .padding(16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column {
                            Text(
                                text = "Auto 9:16 Reframing",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Find moments, build hooks, rank & export.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioOutline, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    SourceSegmentTab(
                        label = "Gallery & Files",
                        icon = Icons.Rounded.VideoLibrary,
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f),
                        testTag = "import_tab_gallery"
                    )
                    SourceSegmentTab(
                        label = "YouTube URL",
                        icon = Icons.Rounded.Link,
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f),
                        testTag = "import_tab_youtube"
                    )
                }
            }

            item {
                if (selectedTab == 0) {
                    StudioCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Choose a video on your device",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Uses Android's zero-permission Photo Picker for private access. Real frames are sampled locally for AI analysis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GradientPrimaryButton(
                                    text = "Pick from Gallery",
                                    icon = Icons.Rounded.VideoLibrary,
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1.2f),
                                    testTag = "pick_gallery_button"
                                )
                                OutlinedStudioButton(
                                    text = "Browse",
                                    icon = Icons.Rounded.FolderOpen,
                                    onClick = { documentLauncher.launch(arrayOf("video/*")) },
                                    modifier = Modifier.weight(0.8f),
                                    testTag = "browse_files_button"
                                )
                            }
                        }
                    }
                } else {
                    StudioCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Paste a public YouTube link",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            OutlinedTextField(
                                value = youtubeUrl,
                                onValueChange = { youtubeUrl = it },
                                label = { Text("YouTube URL") },
                                placeholder = { Text("https://www.youtube.com/watch?v=...") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricBlue,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedLabelColor = ElectricBlue,
                                    unfocusedLabelColor = TextSecondary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("youtube_url_input")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ElectricBlue.copy(alpha = 0.08f))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Platform policy note",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ClipForge respects YouTube platform restrictions and only fetches authorized public metadata (title, creator & thumbnail). Attach a local MP4 later for direct gallery export.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            GradientPrimaryButton(
                                text = "Fetch Video Details",
                                icon = Icons.Rounded.Link,
                                enabled = youtubeUrl.isNotBlank(),
                                onClick = { onFetchYouTubeUrl(youtubeUrl) },
                                testTag = "fetch_youtube_button"
                            )
                        }
                    }
                }
            }

            when (importState) {
                is ImportPreviewState.Loading -> {
                    item {
                        StudioCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = ElectricBlue,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = importState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                is ImportPreviewState.Error -> {
                    item {
                        StudioCard(
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Import error",
                                    tint = AlertRose,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = importState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlertRose,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is ImportPreviewState.Ready -> {
                    val meta = importState.meta
                    item {
                        StudioCard(highlightBorder = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VideoThumbnailView(
                                        thumbnailPath = meta.thumbnailPath,
                                        contentDescription = "Imported video thumbnail",
                                        modifier = Modifier.size(width = 104.dp, height = 70.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Video ready",
                                                tint = ScoreEmerald,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "READY TO ANALYZE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ScoreEmerald
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = meta.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        val durationText = if (meta.durationMs > 0) {
                                            FormatUtils.formatDurationMs(meta.durationMs)
                                        } else {
                                            "Public link"
                                        }
                                        Text(
                                            text = "$durationText · ${FormatUtils.formatResolution(meta.widthPx, meta.heightPx)} · ${FormatUtils.formatFileSize(meta.fileSizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(onClick = onResetImport) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear selected video",
                                            tint = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        StudioCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    text = "Clip Length Target",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(15, 30, 45, 60, 90).forEach { sec ->
                                        FilterChip(
                                            selected = targetDurationSec == sec,
                                            onClick = { targetDurationSec = sec },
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

                                Text(
                                    text = "Preferred Hook Style",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    HookStyle.entries.forEach { style ->
                                        FilterChip(
                                            selected = selectedHookStyle == style,
                                            onClick = { selectedHookStyle = style },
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

                                Text(
                                    text = "Opening Hook Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    HookMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = selectedHookMode == mode,
                                            onClick = { selectedHookMode = mode },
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

                                OutlinedTextField(
                                    value = transcriptInput,
                                    onValueChange = { transcriptInput = it },
                                    label = {
                                        Text(
                                            if (meta.sourceType == SourceType.YOUTUBE_URL) {
                                                "Transcript / captions (recommended for URL)"
                                            } else {
                                                "Optional transcript or context notes"
                                            }
                                        )
                                    },
                                    placeholder = { Text("Paste dialogue or notes so hooks match exact quotes…") },
                                    minLines = 3,
                                    maxLines = 6,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ElectricPurple,
                                        unfocusedBorderColor = StudioOutline,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                        focusedLabelColor = ElectricPurple,
                                        unfocusedLabelColor = TextSecondary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("transcript_input")
                                )

                                GradientPrimaryButton(
                                    text = "Analyze & Generate Ranked Clips",
                                    icon = Icons.Rounded.AutoAwesome,
                                    onClick = {
                                        onStartAnalysis(
                                            meta,
                                            targetDurationSec,
                                            selectedHookStyle,
                                            selectedHookMode,
                                            transcriptInput
                                        )
                                    },
                                    testTag = "start_ai_analysis_button"
                                )
                            }
                        }
                    }
                }

                ImportPreviewState.Idle -> Unit
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SourceSegmentTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) StudioSurfaceElevated else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) ElectricBlue else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) TextPrimary else TextSecondary
        )
    }
}
