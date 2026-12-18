package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "video_projects")
data class VideoProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceUri: String,
    val sourceType: String, // LOCAL_VIDEO or YOUTUBE_URL
    val channelOrSource: String,
    val thumbnailPath: String?,
    val durationMs: Long,
    val widthPx: Int,
    val heightPx: Int,
    val fileSizeBytes: Long,
    val targetClipDurationSec: Int,
    val preferredHookStyle: String,
    val preferredHookMode: String,
    val transcriptInput: String,
    val status: String, // READY, ANALYZING, COMPLETED, FAILED
    val errorMessage: String? = null,
    val clipCount: Int = 0,
    val topScore: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val analyzedAtMs: Long? = null
)

@Entity(
    tableName = "generated_clips",
    foreignKeys = [
        ForeignKey(
            entity = VideoProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val rank: Int,
    val title: String,
    val startSec: Int,
    val endSec: Int,
    val category: String,
    // Hook fields
    val hookStyle: String,
    val hookTextOverlay: String,
    val originalOpeningQuote: String,
    val hookMode: String,
    // Weighted 0–100 score breakdown
    val hookStrengthScore: Int,       // /25
    val interestingnessScore: Int,    // /20
    val entertainmentScore: Int,      // /15
    val emotionalImpactScore: Int,    // /15
    val contextCompletenessScore: Int,// /10
    val audioVisualQualityScore: Int, // /10
    val endingStrengthScore: Int,     // /5
    val totalScore: Int,              // /100
    val scoreReason: String,
    val transcriptExcerpt: String,
    // Editing preferences per clip
    val aspectRatio: String,
    val captionStyle: String,
    val wordByWordCaptions: Boolean = true,
    val speakerTracking: Boolean = true,
    val dynamicZoom: Boolean = true,
    val silenceRemoval: Boolean = true,
    val smoothTransitions: Boolean = true,
    val backgroundMusic: String = "NONE",
    // Export tracking
    val exportedUri: String? = null,
    val exportedFilePath: String? = null,
    val exportedAtMs: Long? = null,
    val exportResolution: String? = null
) {
    val durationSec: Int get() = (endSec - startSec).coerceAtLeast(1)
}
