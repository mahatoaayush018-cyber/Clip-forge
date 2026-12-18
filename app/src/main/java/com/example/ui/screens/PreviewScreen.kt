package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AspectRatioPreset
import com.example.data.CaptionStyle
import com.example.data.FormatUtils
import com.example.data.HookMode
import com.example.data.SourceType
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.ScoreBadge
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.VideoThumbnailView
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.HookAmber
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreviewScreen(
    clip: ClipEntity?,
    project: VideoProjectEntity?,
    onEdit: (Long) -> Unit,
    onExport: (Long, Long) -> Unit,
    onAttachLocalVideo: (Long, Uri) -> Unit,
    onUpdateHookMode: (ClipEntity, HookMode) -> Unit,
    onBack: () -> Unit
) {
    val attachLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && project != null) {
            onAttachLocalVideo(project.id, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = clip?.title ?: "Clip Preview",
            subtitle = clip?.let { "Rank #${it.rank} · ${FormatUtils.formatRange(it.startSec, it.endSec)}" },
            onBack = onBack
        )

        if (clip == null || project == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Clip not found.", color = TextSecondary)
            }
            return
        }

        val isLocal = project.sourceType == SourceType.LOCAL_VIDEO.name
        val aspectPreset = runCatching { AspectRatioPreset.valueOf(clip.aspectRatio) }
            .getOrDefault(AspectRatioPreset.VERTICAL_9_16)
        val captionPreset = runCatching { CaptionStyle.valueOf(clip.captionStyle) }
            .getOrDefault(CaptionStyle.STUDIO_POP)
        val activeHookMode = runCatching { HookMode.valueOf(clip.hookMode) }
            .getOrDefault(HookMode.BOTH)

        var isPlaying by remember { mutableStateOf(true) }
        var elapsedSec by remember(clip.id) { mutableFloatStateOf(0f) }
        var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

        val words = remember(clip.transcriptExcerpt) {
            clip.transcriptExcerpt.split(Regex("\\s+")).filter { it.isNotBlank() }
        }
        val currentWordIndex = remember(elapsedSec, clip.durationSec, words.size) {
            if (words.isEmpty()) 0
            else ((elapsedSec / clip.durationSec.toFloat()) * words.size)
                .toInt()
                .coerceIn(0, words.lastIndex)
        }

        // Smooth timer syncing animated captions & looping clip bounds
        LaunchedEffect(isPlaying, clip.id, clip.startSec, clip.endSec, isLocal) {
            while (isPlaying) {
                delay(150L)
                val vv = videoViewRef
                if (isLocal && vv != null) {
                    val posMs = runCatching { vv.currentPosition }.getOrDefault(0)
                    val relSec = ((posMs / 1000f) - clip.startSec).coerceAtLeast(0f)
                    if (relSec >= clip.durationSec) {
                        runCatching { vv.seekTo(clip.startSec * 1000) }
                        elapsedSec = 0f
                    } else {
                        elapsedSec = relSec
                    }
                } else {
                    elapsedSec = if (elapsedSec + 0.15f >= clip.durationSec) 0f else elapsedSec + 0.15f
                }
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                runCatching { videoViewRef?.stopPlayback() }
            }
        }

        val dynamicScale by animateFloatAsState(
            targetValue = if (clip.dynamicZoom && (elapsedSec.toInt() % 6) in 3..4) 1.07f else 1.0f,
            animationSpec = tween(600),
            label = "dynamic_zoom"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Vertical/Square/Landscape Frame Preview
            val previewRatio = when (aspectPreset) {
                AspectRatioPreset.VERTICAL_9_16 -> 0.62f
                AspectRatioPreset.SQUARE_1_1 -> 1f
                AspectRatioPreset.LANDSCAPE_16_9 -> 16f / 9f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (aspectPreset == AspectRatioPreset.VERTICAL_9_16) 0.78f else 1f)
                    .aspectRatio(previewRatio)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black)
                    .border(1.5.dp, ElectricPurple.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                    .clickable {
                        isPlaying = !isPlaying
                        videoViewRef?.let { vv ->
                            if (isPlaying) vv.start() else vv.pause()
                        }
                    }
            ) {
                if (isLocal) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.parse(project.sourceUri))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    seekTo(clip.startSec * 1000)
                                    if (isPlaying) start()
                                }
                                videoViewRef = this
                            }
                        },
                        update = { vv ->
                            videoViewRef = vv
                            if (isPlaying && !vv.isPlaying) {
                                runCatching { vv.start() }
                            } else if (!isPlaying && vv.isPlaying) {
                                runCatching { vv.pause() }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(dynamicScale)
                    )
                } else {
                    VideoThumbnailView(
                        thumbnailPath = project.thumbnailPath,
                        contentDescription = "Preview frame for ${clip.title}",
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(dynamicScale)
                    )
                }

                // Subtle bottom readability gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.48f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.76f)
                                )
                            )
                        )
                )

                // Top badges + optional speaker-tracking reticle corner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScoreBadge(score = clip.totalScore, rank = clip.rank, compact = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (clip.speakerTracking) "${aspectPreset.label} · Tracked" else aspectPreset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                    }
                }

                // Animated Opening Hook Overlay (first 4 seconds)
                androidx.compose.animation.AnimatedVisibility(
                    visible = elapsedSec <= 4.0f && activeHookMode != HookMode.ORIGINAL_DIALOGUE,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp, start = 14.dp, end = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(HookAmber)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Hook overlay",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = clip.hookTextOverlay.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                            color = Color.Black,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Live Word-by-Word Animated Captions
                if (words.isNotEmpty()) {
                    val windowStart = (currentWordIndex / 5) * 5
                    val windowWords = words.subList(windowStart, minOf(windowStart + 5, words.size))
                    val captionText = buildAnnotatedString {
                        windowWords.forEachIndexed { localIdx, word ->
                            val globalIdx = windowStart + localIdx
                            val isActive = clip.wordByWordCaptions && globalIdx == currentWordIndex
                            val displayWord = if (captionPreset == CaptionStyle.BOLD_IMPACT) word.uppercase() else word
                            val activeColor = when (captionPreset) {
                                CaptionStyle.NEON_PULSE -> ElectricBlue
                                CaptionStyle.MINIMAL_CLEAN -> Color.White
                                else -> HookAmber
                            }
                            withStyle(
                                SpanStyle(
                                    color = if (isActive) activeColor else Color.White.copy(alpha = if (clip.wordByWordCaptions) 0.72f else 1f),
                                    fontWeight = if (isActive || captionPreset == CaptionStyle.BOLD_IMPACT) FontWeight.Black else FontWeight.Bold
                                )
                            ) {
                                append(displayWord)
                            }
                            if (localIdx < windowWords.lastIndex) append(" ")
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 14.dp, vertical = 22.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = if (captionPreset == CaptionStyle.MINIMAL_CLEAN) 0.45f else 0.72f))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = captionText,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Play/Pause Indicator when paused
                if (!isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play clip preview",
                            tint = TextPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            // Timeline Scrubber & Play/Pause Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(StudioSurfaceElevated)
                        .clickable {
                            isPlaying = !isPlaying
                            videoViewRef?.let { vv ->
                                if (isPlaying) vv.start() else vv.pause()
                            }
                        }
                        .testTag("preview_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = elapsedSec.coerceIn(0f, clip.durationSec.toFloat()),
                        onValueChange = { newSec ->
                            elapsedSec = newSec
                            videoViewRef?.let { vv ->
                                runCatching { vv.seekTo(((clip.startSec + newSec) * 1000).toInt()) }
                            }
                        },
                        valueRange = 0f..clip.durationSec.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricBlue,
                            activeTrackColor = ElectricPurple,
                            inactiveTrackColor = StudioOutline
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = FormatUtils.formatSeconds(elapsedSec.toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = FormatUtils.formatSeconds(clip.durationSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Hook Mode Switcher
            StudioCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hook Display Mode", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HookMode.entries.forEach { mode ->
                            val selected = activeHookMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ElectricPurple.copy(alpha = 0.25f) else StudioSurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (selected) ElectricPurple else StudioOutline,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onUpdateHookMode(clip, mode) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) TextPrimary else TextSecondary
                                )
                            }
                        }
                    }
                    if (activeHookMode != HookMode.AI_TEXT) {
                        Text(
                            text = "Opening quote: \"${clip.originalOpeningQuote}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (!isLocal) {
                OutlinedStudioButton(
                    text = "Attach Local Video for Playback & MP4 Export",
                    icon = Icons.Rounded.VideoLibrary,
                    onClick = {
                        attachLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "attach_local_video_button"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedStudioButton(
                    text = "Edit Clip",
                    icon = Icons.Rounded.Tune,
                    onClick = { onEdit(clip.id) },
                    modifier = Modifier.weight(1f),
                    testTag = "preview_edit_button"
                )
                GradientPrimaryButton(
                    text = "Export MP4",
                    icon = Icons.Rounded.Download,
                    onClick = { onExport(project.id, clip.id) },
                    modifier = Modifier.weight(1f),
                    testTag = "preview_export_button"
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
