package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudVideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceUri: String = "",
    val sourceType: String = "LOCAL_VIDEO",
    val channelOrSource: String = "",
    val thumbnailUrl: String? = null,
    val durationMs: Long = 0L,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val fileSizeBytes: Long = 0L,
    val targetClipDurationSec: Int = 30,
    val preferredHookStyle: String = "CURIOSITY",
    val preferredHookMode: String = "BOTH",
    val transcriptInput: String = "",
    val status: String = "READY",
    val errorMessage: String? = null,
    val clipCount: Int = 0,
    val topScore: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudClip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val rank: Int = 1,
    val title: String = "",
    val startSec: Int = 0,
    val endSec: Int = 15,
    val category: String = "IMPORTANT",
    val hookStyle: String = "CURIOSITY",
    val hookTextOverlay: String = "",
    val originalOpeningQuote: String = "",
    val hookMode: String = "BOTH",
    val hookStrengthScore: Int = 0,
    val interestingnessScore: Int = 0,
    val entertainmentScore: Int = 0,
    val emotionalImpactScore: Int = 0,
    val contextCompletenessScore: Int = 0,
    val audioVisualQualityScore: Int = 0,
    val endingStrengthScore: Int = 0,
    val totalScore: Int = 0,
    val scoreReason: String = "",
    val transcriptExcerpt: String = "",
    val aspectRatio: String = "VERTICAL_9_16",
    val captionStyle: String = "STUDIO_POP",
    val wordByWordCaptions: Boolean = true,
    val speakerTracking: Boolean = true,
    val dynamicZoom: Boolean = true,
    val silenceRemoval: Boolean = true,
    val smoothTransitions: Boolean = true,
    val backgroundMusic: String = "NONE",
    val exportResolution: String? = null,
    val exportedAtMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
