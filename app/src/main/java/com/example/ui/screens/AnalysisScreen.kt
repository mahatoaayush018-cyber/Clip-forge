package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AnalysisUiState
import com.example.data.local.VideoProjectEntity
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OutlinedStudioButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AlertRose
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ScoreEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.sin

private val PipelineStages = listOf(
    "Inspecting source media",
    "Sampling timeline keyframes",
    "Detecting best moments & hooks",
    "Scoring & crafting hooks",
    "Ranking clips best to worst"
)

@Composable
fun AnalysisScreen(
    projectId: Long,
    project: VideoProjectEntity?,
    analysisState: AnalysisUiState,
    onRetry: (Long) -> Unit,
    onOpenRankedClips: (Long) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(analysisState) {
        if (analysisState is AnalysisUiState.Completed && analysisState.projectId == projectId) {
            onOpenRankedClips(projectId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        StudioTopBar(
            title = "AI Analysis",
            subtitle = project?.title ?: "Processing video",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            when (analysisState) {
                is AnalysisUiState.Running -> {
                    val progress = analysisState.progress
                    AnimatedWaveformOrb(active = true)

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = progress.stageTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = progress.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        color = ElectricBlue,
                        trackColor = StudioSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )

                    StudioCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PipelineStages.forEachIndexed { idx, label ->
                                val stageNum = idx + 1
                                val done = stageNum < progress.stageIndex
                                val active = stageNum == progress.stageIndex
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    when {
                                        done -> Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Complete",
                                            tint = ScoreEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        active -> CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = ElectricBlue,
                                            strokeWidth = 2.2.dp
                                        )
                                        else -> Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, StudioOutline, CircleShape)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = when {
                                            done -> ScoreEmerald
                                            active -> TextPrimary
                                            else -> TextSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                is AnalysisUiState.Completed -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Analysis completed",
                        tint = ScoreEmerald,
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = "${analysisState.clipCount} Ranked Clips Ready",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Top clip scored ${analysisState.topScore}/100 with a grounded opening hook.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    GradientPrimaryButton(
                        text = "View Ranked Clips",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { onOpenRankedClips(projectId) },
                        testTag = "analysis_open_clips_button"
                    )
                }

                is AnalysisUiState.Error -> {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Analysis failed",
                        tint = AlertRose,
                        modifier = Modifier.size(58.dp)
                    )
                    Text(
                        text = "Analysis interrupted",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    StudioCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = analysisState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertRose
                        )
                    }
                    GradientPrimaryButton(
                        text = "Retry AI Analysis",
                        icon = Icons.Rounded.Refresh,
                        onClick = { onRetry(projectId) },
                        testTag = "analysis_retry_button"
                    )
                    OutlinedStudioButton(
                        text = "Back to Studio",
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                AnalysisUiState.Idle -> {
                    AnimatedWaveformOrb(active = false)
                    Text(
                        text = "Ready to analyze this video",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    GradientPrimaryButton(
                        text = "Run Full Analysis",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { onRetry(projectId) },
                        testTag = "analysis_start_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedWaveformOrb(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Box(
        modifier = Modifier
            .size(164.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ElectricPurple.copy(alpha = 0.28f),
                        ElectricBlue.copy(alpha = 0.14f),
                        StudioBackground
                    )
                )
            )
            .border(1.dp, ElectricPurple.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(104.dp)) {
            val barCount = 9
            val gap = 6.dp.toPx()
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            val midY = size.height / 2f
            for (i in 0 until barCount) {
                val wave = if (active) {
                    (0.35f + 0.65f * ((sin(phase + i * 0.75f) + 1f) / 2f))
                } else {
                    0.25f + (i % 3) * 0.12f
                }
                val barHeight = size.height * wave * 0.85f
                val x = i * (barWidth + gap)
                val barColor = if (i % 2 == 0) ElectricPurple else ElectricBlue
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, midY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
