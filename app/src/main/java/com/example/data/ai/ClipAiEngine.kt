package com.example.data.ai

import android.util.Log
import com.example.data.AspectRatioPreset
import com.example.data.CaptionStyle
import com.example.data.HookMode
import com.example.data.HookStyle
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.example.data.media.SampledFrame
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ClipAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedHookResult(
    val hookStyle: String,
    val hookTextOverlay: String,
    val originalOpeningQuote: String
)

class ClipAiEngine {

    private val clipsSchema = Schema.obj(
        properties = mapOf(
            "clips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Concise punchy clip title"),
                        "startSec" to Schema.integer(description = "Clip start time in whole seconds"),
                        "endSec" to Schema.integer(description = "Clip end time in whole seconds"),
                        "category" to Schema.enumeration(
                            values = listOf(
                                "FUNNY", "CONVERSATION", "REACTION", "CONTROVERSIAL",
                                "SURPRISING", "EMOTIONAL", "EDUCATIONAL", "IMPORTANT",
                                "STORY", "TWIST"
                            ),
                            description = "Dominant moment category"
                        ),
                        "hookStyle" to Schema.enumeration(
                            values = listOf(
                                "CURIOSITY", "UNEXPECTED", "QUESTION", "FUNNY",
                                "CONTROVERSIAL", "EMOTIONAL", "SURPRISING", "STORYTELLING"
                            ),
                            description = "Opening hook style"
                        ),
                        "hookTextOverlay" to Schema.string(
                            description = "Short high-impact hook overlay (max 8 words) grounded in actual content"
                        ),
                        "originalOpeningQuote" to Schema.string(
                            description = "Opening line or faithful paraphrase grounded in source content"
                        ),
                        "hookStrength" to Schema.integer(description = "0 to 25"),
                        "interestingness" to Schema.integer(description = "0 to 20"),
                        "entertainment" to Schema.integer(description = "0 to 15"),
                        "emotionalImpact" to Schema.integer(description = "0 to 15"),
                        "contextCompleteness" to Schema.integer(description = "0 to 10"),
                        "audioVisualQuality" to Schema.integer(description = "0 to 10"),
                        "endingStrength" to Schema.integer(description = "0 to 5"),
                        "scoreReason" to Schema.string(
                            description = "Honest 1-sentence reason for this score without promising virality"
                        ),
                        "transcriptExcerpt" to Schema.string(
                            description = "Clean short-form subtitle text for animated word-by-word captions"
                        )
                    )
                ),
                description = "Ranked list of non-overlapping high-value clips"
            )
        )
    )

    private val hookSchema = Schema.obj(
        properties = mapOf(
            "hookStyle" to Schema.enumeration(
                values = listOf(
                    "CURIOSITY", "UNEXPECTED", "QUESTION", "FUNNY",
                    "CONTROVERSIAL", "EMOTIONAL", "SURPRISING", "STORYTELLING"
                )
            ),
            "hookTextOverlay" to Schema.string(description = "Short opening hook overlay, max 8 words"),
            "originalOpeningQuote" to Schema.string(description = "Grounded opening quote or lead-in")
        )
    )

    private fun buildClipConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = clipsSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildHookConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = hookSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryClipModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildClipConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackClipModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildClipConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryHookModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildHookConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackHookModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildHookConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeAndGenerateClips(
        project: VideoProjectEntity,
        frames: List<SampledFrame>,
        defaultAspectRatio: AspectRatioPreset,
        defaultCaptionStyle: CaptionStyle,
        autoSilenceRemoval: Boolean,
        autoSpeakerTracking: Boolean,
        dynamicZoom: Boolean,
        smoothTransitions: Boolean,
        wordByWordCaptions: Boolean,
        onStreamChunk: (charsReceived: Int) -> Unit
    ): List<ClipEntity> {
        val totalDurationSec = when {
            project.durationMs >= 1_000L -> (project.durationMs / 1000L).toInt()
            else -> 180
        }.coerceAtLeast(15)

        val targetLen = project.targetClipDurationSec.coerceIn(15, 90)
        val recommendedMax = (totalDurationSec / targetLen.coerceAtLeast(15)).coerceIn(1, 8)
        val desiredRangeText = if (totalDurationSec <= 45) {
            "1 to 2 distinct non-overlapping clips"
        } else {
            "up to $recommendedMax genuinely strong, non-overlapping clips (do NOT add filler clips)"
        }

        val transcriptSection = project.transcriptInput.trim().let {
            if (it.isNotEmpty()) {
                "User-provided transcript / notes:\n$it"
            } else {
                "No transcript text was supplied. Base clip boundaries, visual beats, and hook phrasing strictly on the sampled video frames, video title, channel context, and duration."
            }
        }

        val instruction = buildString {
            appendLine("You are ClipForge, a senior short-form video editor and moment-detection engine.")
            appendLine("Analyze this full video carefully and extract $desiredRangeText.")
            appendLine()
            appendLine("Video metadata:")
            appendLine("- Title: ${project.title}")
            appendLine("- Source / Creator: ${project.channelOrSource}")
            appendLine("- Source Type: ${project.sourceType}")
            appendLine("- Total Duration: $totalDurationSec seconds")
            appendLine("- Resolution: ${project.widthPx}x${project.heightPx}")
            appendLine("- Target Clip Length: ~$targetLen seconds (each clip must stay inside 0..$totalDurationSec)")
            appendLine("- Preferred Opening Hook Style: ${project.preferredHookStyle}")
            appendLine()
            appendLine(transcriptSection)
            if (frames.isNotEmpty()) {
                appendLine()
                appendLine("Attached keyframes represent real frames sampled across the timeline at seconds: ${frames.joinToString { "${it.timestampSec}s" }}.")
            }
            appendLine()
            appendLine("STRICT RULES:")
            appendLine("1. Every clip MUST have a clear beginning, interesting middle, and satisfying ending.")
            appendLine("2. Every clip MUST have a strong, accurate opening hook grounded in the actual content. Never invent misleading claims or fake quotes.")
            appendLine("3. Never cut thoughts halfway. Keep startSec >= 0 and endSec <= $totalDurationSec, with endSec > startSec.")
            appendLine("4. Score EVERY clip honestly without inflating scores or promising virality:")
            appendLine("   - hookStrength (0–25)")
            appendLine("   - interestingness (0–20)")
            appendLine("   - entertainment (0–15)")
            appendLine("   - emotionalImpact (0–15)")
            appendLine("   - contextCompleteness (0–10)")
            appendLine("   - audioVisualQuality (0–10)")
            appendLine("   - endingStrength (0–5)")
            appendLine("5. Keep transcriptExcerpt concise and readable for word-by-word animated captions.")
            appendLine("6. Return valid JSON strictly matching the response schema.")
        }

        val promptContent = content {
            text(instruction)
            for (frame in frames) {
                text("Frame at ${frame.timestampSec}s:")
                image(frame.bitmap)
            }
        }

        val jsonString = runWithFallback(primaryClipModel, fallbackClipModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamChunk(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI analysis returned an empty response. Please try again.")
        }

        val root = JSONObject(jsonString)
        val array = root.optJSONArray("clips")
            ?: throw IllegalStateException("AI analysis did not return any structured clips.")

        if (array.length() == 0) {
            throw IllegalStateException("No strong clip moments were detected for this source.")
        }

        val rawClips = mutableListOf<ClipEntity>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val start = obj.optInt("startSec", 0).coerceIn(0, (totalDurationSec - 5).coerceAtLeast(0))
            val end = obj.optInt("endSec", start + targetLen).coerceIn(start + 5, totalDurationSec)

            val hookStrength = obj.optInt("hookStrength", 18).coerceIn(0, 25)
            val interestingness = obj.optInt("interestingness", 14).coerceIn(0, 20)
            val entertainment = obj.optInt("entertainment", 10).coerceIn(0, 15)
            val emotionalImpact = obj.optInt("emotionalImpact", 10).coerceIn(0, 15)
            val contextCompleteness = obj.optInt("contextCompleteness", 7).coerceIn(0, 10)
            val audioVisualQuality = obj.optInt("audioVisualQuality", 7).coerceIn(0, 10)
            val endingStrength = obj.optInt("endingStrength", 3).coerceIn(0, 5)
            val computedTotal = (
                hookStrength + interestingness + entertainment +
                    emotionalImpact + contextCompleteness + audioVisualQuality + endingStrength
                ).coerceIn(0, 100)

            rawClips.add(
                ClipEntity(
                    projectId = project.id,
                    rank = 0, // Assigned after sorting descending
                    title = obj.optString("title").ifBlank { "Highlight ${i + 1}" },
                    startSec = start,
                    endSec = end,
                    category = obj.optString("category").ifBlank { "IMPORTANT" },
                    hookStyle = obj.optString("hookStyle").ifBlank { project.preferredHookStyle },
                    hookTextOverlay = obj.optString("hookTextOverlay").ifBlank { "Wait for this moment" },
                    originalOpeningQuote = obj.optString("originalOpeningQuote").ifBlank { obj.optString("transcriptExcerpt").take(90) },
                    hookMode = project.preferredHookMode.ifBlank { HookMode.BOTH.name },
                    hookStrengthScore = hookStrength,
                    interestingnessScore = interestingness,
                    entertainmentScore = entertainment,
                    emotionalImpactScore = emotionalImpact,
                    contextCompletenessScore = contextCompleteness,
                    audioVisualQualityScore = audioVisualQuality,
                    endingStrengthScore = endingStrength,
                    totalScore = computedTotal,
                    scoreReason = obj.optString("scoreReason").ifBlank { "Strong context and engaging pacing." },
                    transcriptExcerpt = obj.optString("transcriptExcerpt").ifBlank { obj.optString("hookTextOverlay") },
                    aspectRatio = defaultAspectRatio.name,
                    captionStyle = defaultCaptionStyle.name,
                    wordByWordCaptions = wordByWordCaptions,
                    speakerTracking = autoSpeakerTracking,
                    dynamicZoom = dynamicZoom,
                    silenceRemoval = autoSilenceRemoval,
                    smoothTransitions = smoothTransitions
                )
            )
        }

        // Always rank strictly from BEST (highest score) to WORST (lowest score).
        return rawClips
            .sortedWith(compareByDescending<ClipEntity> { it.totalScore }.thenByDescending { it.hookStrengthScore })
            .mapIndexed { index, clip -> clip.copy(rank = index + 1) }
    }

    suspend fun regenerateHook(
        clip: ClipEntity,
        style: HookStyle
    ): GeneratedHookResult {
        val prompt = """
            Generate ONE punchy, honest opening hook for this video clip using the ${style.label} hook style.
            Clip title: ${clip.title}
            Category: ${clip.category}
            Duration: ${clip.durationSec}s
            Transcript/excerpt: ${clip.transcriptExcerpt}
            Current overlay: ${clip.hookTextOverlay}
            Rules: Never invent false claims or change speaker meaning. Keep hookTextOverlay to 8 words max.
        """.trimIndent()

        val jsonString = runWithFallback(primaryHookModel, fallbackHookModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        val json = JSONObject(jsonString)
        return GeneratedHookResult(
            hookStyle = json.optString("hookStyle", style.name),
            hookTextOverlay = json.optString("hookTextOverlay", clip.hookTextOverlay),
            originalOpeningQuote = json.optString("originalOpeningQuote", clip.originalOpeningQuote)
        )
    }
}
