package com.example.data

import java.util.Locale

enum class SourceType(val label: String) {
    LOCAL_VIDEO("Local File"),
    YOUTUBE_URL("YouTube URL")
}

enum class ProjectStatus(val label: String) {
    READY("Ready to Analyze"),
    ANALYZING("Analyzing"),
    COMPLETED("Clips Ready"),
    FAILED("Needs Retry")
}

enum class HookMode(val label: String, val shortLabel: String) {
    BOTH("Original + AI Text", "Both"),
    ORIGINAL_DIALOGUE("Original Dialogue", "Original"),
    AI_TEXT("AI Text Overlay", "AI Text")
}

enum class HookStyle(val label: String) {
    CURIOSITY("Curiosity"),
    UNEXPECTED("Unexpected"),
    QUESTION("Question"),
    FUNNY("Funny"),
    CONTROVERSIAL("Controversial"),
    EMOTIONAL("Emotional"),
    SURPRISING("Surprising"),
    STORYTELLING("Storytelling")
}

enum class CaptionStyle(val label: String, val description: String) {
    STUDIO_POP("Studio Pop", "Bold white with violet active highlight"),
    NEON_PULSE("Neon Pulse", "Crisp cyan word glow & dark pill"),
    MINIMAL_CLEAN("Minimal Clean", "Clean editorial subtitle strip"),
    BOLD_IMPACT("Bold Impact", "High-contrast creator uppercase")
}

enum class AspectRatioPreset(val label: String, val ratio: Float) {
    VERTICAL_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    LANDSCAPE_16_9("16:9", 16f / 9f)
}

enum class ExportResolution(val label: String, val minHeightPx: Int) {
    P720("720p", 720),
    P1080("1080p", 1080),
    UHD_4K("4K", 2160)
}

enum class BackgroundMusicPreset(val label: String) {
    NONE("No Music"),
    LOFI_PULSE("Soft Lo-Fi Beat"),
    AMBIENT_PAD("Warm Ambient Pad"),
    ACOUSTIC_DRIVE("Upbeat Acoustic")
}

enum class ClipCategory(val label: String) {
    FUNNY("Funny"),
    CONVERSATION("Conversation"),
    REACTION("Reaction"),
    CONTROVERSIAL("Controversial"),
    SURPRISING("Surprising"),
    EMOTIONAL("Emotional"),
    EDUCATIONAL("Educational"),
    IMPORTANT("Important"),
    STORY("Story"),
    TWIST("Twist")
}

enum class ClipFilter(val label: String) {
    ALL("All Clips"),
    BEST("Best Clips"),
    HIGHEST_HOOK("Highest Hook"),
    FUNNIEST("Funniest"),
    EMOTIONAL("Most Emotional"),
    SURPRISING("Most Surprising")
}

data class StudioPreferences(
    val defaultDurationSec: Int = 30,
    val defaultAspectRatio: AspectRatioPreset = AspectRatioPreset.VERTICAL_9_16,
    val defaultHookMode: HookMode = HookMode.BOTH,
    val defaultHookStyle: HookStyle = HookStyle.CURIOSITY,
    val defaultCaptionStyle: CaptionStyle = CaptionStyle.STUDIO_POP,
    val autoSilenceRemoval: Boolean = true,
    val autoSpeakerTracking: Boolean = true,
    val dynamicZoom: Boolean = true,
    val smoothTransitions: Boolean = true,
    val wordByWordCaptions: Boolean = true,
    val selfHostedBackendUrl: String = ""
)

data class ImportedVideoMeta(
    val title: String,
    val channelOrSource: String,
    val durationMs: Long,
    val widthPx: Int,
    val heightPx: Int,
    val thumbnailPath: String?,
    val sourceUri: String,
    val sourceType: SourceType,
    val fileSizeBytes: Long
)

data class AnalysisProgress(
    val stageIndex: Int,
    val totalStages: Int = 5,
    val stageTitle: String,
    val detail: String,
    val fraction: Float
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Running(val progress: AnalysisProgress) : AnalysisUiState
    data class Completed(val projectId: Long, val clipCount: Int, val topScore: Int) : AnalysisUiState
    data class Error(val message: String, val projectId: Long? = null) : AnalysisUiState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(
        val currentClipTitle: String,
        val currentIndex: Int,
        val totalCount: Int,
        val progress: Float
    ) : ExportUiState
    data class Success(val exportedCount: Int, val lastSavedUri: String, val message: String) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

object FormatUtils {
    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        return formatSeconds(totalSec.toInt())
    }

    fun formatSeconds(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatRange(startSec: Int, endSec: Int): String =
        "${formatSeconds(startSec)} – ${formatSeconds(endSec)}"

    fun formatResolution(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "Source"
        val maxDim = maxOf(width, height)
        val minDim = minOf(width, height)
        return when {
            maxDim >= 3840 || minDim >= 2160 -> "4K (${width}×${height})"
            maxDim >= 1920 || minDim >= 1080 -> "1080p (${width}×${height})"
            maxDim >= 1280 || minDim >= 720 -> "720p (${width}×${height})"
            else -> "${width}×${height}"
        }
    }

    fun scoreTierLabel(score: Int): String = when {
        score >= 92 -> "Extremely strong"
        score >= 85 -> "Very strong"
        score >= 76 -> "Strong"
        score >= 65 -> "Good"
        else -> "Solid"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "External"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun isValidYouTubeUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.contains("youtube.com/watch", ignoreCase = true) ||
            trimmed.contains("youtu.be/", ignoreCase = true) ||
            trimmed.contains("youtube.com/shorts/", ignoreCase = true) ||
            trimmed.contains("youtube.com/live/", ignoreCase = true)
    }

    fun sanitizeFileName(name: String): String =
        name.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .take(48)
            .ifBlank { "clipforge_clip" }
}
