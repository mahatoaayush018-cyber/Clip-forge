package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_SOURCE_TYPES = setOf("LOCAL_VIDEO", "YOUTUBE_URL")
private val VALID_PROJECT_STATUSES = setOf("READY", "ANALYZING", "COMPLETED", "FAILED")
private val VALID_HOOK_MODES = setOf("BOTH", "ORIGINAL_DIALOGUE", "AI_TEXT")
private val VALID_HOOK_STYLES = setOf(
    "CURIOSITY", "UNEXPECTED", "QUESTION", "FUNNY",
    "CONTROVERSIAL", "EMOTIONAL", "SURPRISING", "STORYTELLING"
)
private val VALID_ASPECT_RATIOS = setOf("VERTICAL_9_16", "SQUARE_1_1", "LANDSCAPE_16_9")
private val VALID_CAPTION_STYLES = setOf("STUDIO_POP", "NEON_PULSE", "MINIMAL_CLEAN", "BOLD_IMPACT")
private val VALID_MUSIC_PRESETS = setOf("NONE", "LOFI_PULSE", "AMBIENT_PAD", "ACOUSTIC_DRIVE")

class FirestoreStudioRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before syncing to Firestore.")
    }

    private fun projectsRef(uid: String) =
        db.collection("users").document(uid).collection("projects")

    private fun clipsRef(uid: String) =
        db.collection("users").document(uid).collection("clips")

    fun observeCloudProjects(): Flow<List<CloudVideoProject>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/projects"
        emitAll(
            projectsRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudVideoProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudClips(): Flow<List<CloudClip>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/clips"
        emitAll(
            clipsRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudClip::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<CloudClip> { it.totalScore }.thenByDescending { it.hookStrengthScore })
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncProject(localProject: VideoProjectEntity): Result<String> {
        val docId = "proj_${localProject.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$docId"
        return try {
            val uid = requireUserId()
            val ref = projectsRef(uid).document(docId)
            docPath = ref.path
            val safeStatus = localProject.status.takeIf { it in VALID_PROJECT_STATUSES } ?: "READY"
            val safeSourceType = localProject.sourceType.takeIf { it in VALID_SOURCE_TYPES } ?: "LOCAL_VIDEO"
            val safeHookStyle = localProject.preferredHookStyle.takeIf { it in VALID_HOOK_STYLES } ?: "CURIOSITY"
            val safeHookMode = localProject.preferredHookMode.takeIf { it in VALID_HOOK_MODES } ?: "BOTH"
            val remoteThumb = localProject.thumbnailPath
                ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?.take(1000)

            val existing = ref.get().await()
            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("title", localProject.title.trim().ifBlank { "Untitled Video" }.take(140))
                    put("sourceUri", localProject.sourceUri.ifBlank { "local://video" }.take(1000))
                    put("sourceType", safeSourceType)
                    put("channelOrSource", localProject.channelOrSource.take(120))
                    if (remoteThumb != null) put("thumbnailUrl", remoteThumb)
                    put("durationMs", localProject.durationMs.coerceIn(0L, 86_400_000L))
                    put("widthPx", localProject.widthPx.coerceIn(0, 16_384))
                    put("heightPx", localProject.heightPx.coerceIn(0, 16_384))
                    put("fileSizeBytes", localProject.fileSizeBytes.coerceAtLeast(0L))
                    put("targetClipDurationSec", localProject.targetClipDurationSec.coerceIn(15, 90))
                    put("preferredHookStyle", safeHookStyle)
                    put("preferredHookMode", safeHookMode)
                    put("transcriptInput", localProject.transcriptInput.take(20_000))
                    put("status", safeStatus)
                    localProject.errorMessage?.takeIf { it.isNotBlank() }?.let { put("errorMessage", it.take(500)) }
                    put("clipCount", localProject.clipCount.coerceIn(0, 200))
                    put("topScore", localProject.topScore.coerceIn(0, 100))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.update(updatePayload).await()
            } else {
                val createPayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to localProject.title.trim().ifBlank { "Untitled Video" }.take(140),
                    "sourceUri" to localProject.sourceUri.ifBlank { "local://video" }.take(1000),
                    "sourceType" to safeSourceType,
                    "channelOrSource" to localProject.channelOrSource.take(120),
                    "thumbnailUrl" to remoteThumb,
                    "durationMs" to localProject.durationMs.coerceIn(0L, 86_400_000L),
                    "widthPx" to localProject.widthPx.coerceIn(0, 16_384),
                    "heightPx" to localProject.heightPx.coerceIn(0, 16_384),
                    "fileSizeBytes" to localProject.fileSizeBytes.coerceAtLeast(0L),
                    "targetClipDurationSec" to localProject.targetClipDurationSec.coerceIn(15, 90),
                    "preferredHookStyle" to safeHookStyle,
                    "preferredHookMode" to safeHookMode,
                    "transcriptInput" to localProject.transcriptInput.take(20_000),
                    "status" to safeStatus,
                    "errorMessage" to localProject.errorMessage?.takeIf { it.isNotBlank() }?.take(500),
                    "clipCount" to localProject.clipCount.coerceIn(0, 200),
                    "topScore" to localProject.topScore.coerceIn(0, 100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createPayload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncProjectClips(
        localProject: VideoProjectEntity,
        clips: List<ClipEntity>
    ): Result<Unit> {
        val projectDocId = "proj_${localProject.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clips"
        return try {
            val uid = requireUserId()
            // Ensure parent project exists first (satisfies parent gate in firestore.rules)
            syncProject(localProject).getOrThrow()

            // Remove old synced clips for this project before writing fresh ranked batch
            val oldClips = clipsRef(uid).whereEqualTo("projectId", projectDocId).get().await()
            for (doc in oldClips.documents) {
                doc.reference.delete().await()
            }

            clips.forEachIndexed { idx, clip ->
                val clipDocId = "clip_${localProject.id}_${idx + 1}"
                val ref = clipsRef(uid).document(clipDocId)
                docPath = ref.path
                val safeEnd = maxOf(clip.startSec + 1, clip.endSec).coerceAtMost(86_400)
                val safeStart = clip.startSec.coerceIn(0, safeEnd - 1)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "projectId" to projectDocId,
                    "rank" to clip.rank.coerceIn(1, 500),
                    "title" to clip.title.trim().ifBlank { "Highlight ${idx + 1}" }.take(140),
                    "startSec" to safeStart,
                    "endSec" to safeEnd,
                    "category" to clip.category.trim().ifBlank { "IMPORTANT" }.take(40),
                    "hookStyle" to clip.hookStyle.trim().ifBlank { "CURIOSITY" }.take(40),
                    "hookTextOverlay" to clip.hookTextOverlay.trim().ifBlank { "Watch this moment" }.take(160),
                    "originalOpeningQuote" to clip.originalOpeningQuote.take(400),
                    "hookMode" to (clip.hookMode.takeIf { it in VALID_HOOK_MODES } ?: "BOTH"),
                    "hookStrengthScore" to clip.hookStrengthScore.coerceIn(0, 25),
                    "interestingnessScore" to clip.interestingnessScore.coerceIn(0, 20),
                    "entertainmentScore" to clip.entertainmentScore.coerceIn(0, 15),
                    "emotionalImpactScore" to clip.emotionalImpactScore.coerceIn(0, 15),
                    "contextCompletenessScore" to clip.contextCompletenessScore.coerceIn(0, 10),
                    "audioVisualQualityScore" to clip.audioVisualQualityScore.coerceIn(0, 10),
                    "endingStrengthScore" to clip.endingStrengthScore.coerceIn(0, 5),
                    "totalScore" to clip.totalScore.coerceIn(0, 100),
                    "scoreReason" to clip.scoreReason.take(500),
                    "transcriptExcerpt" to clip.transcriptExcerpt.take(4000),
                    "aspectRatio" to (clip.aspectRatio.takeIf { it in VALID_ASPECT_RATIOS } ?: "VERTICAL_9_16"),
                    "captionStyle" to (clip.captionStyle.takeIf { it in VALID_CAPTION_STYLES } ?: "STUDIO_POP"),
                    "wordByWordCaptions" to clip.wordByWordCaptions,
                    "speakerTracking" to clip.speakerTracking,
                    "dynamicZoom" to clip.dynamicZoom,
                    "silenceRemoval" to clip.silenceRemoval,
                    "smoothTransitions" to clip.smoothTransitions,
                    "backgroundMusic" to (clip.backgroundMusic.takeIf { it in VALID_MUSIC_PRESETS } ?: "NONE"),
                    "exportResolution" to clip.exportResolution?.take(20),
                    "exportedAtMs" to clip.exportedAtMs?.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectAndClips(localProjectId: Long): Result<Unit> {
        val projectDocId = "proj_$localProjectId"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectDocId"
        return try {
            val uid = requireUserId()
            val clipDocs = clipsRef(uid).whereEqualTo("projectId", projectDocId).get().await()
            for (doc in clipDocs.documents) {
                docPath = doc.reference.path
                doc.reference.delete().await()
            }
            docPath = projectsRef(uid).document(projectDocId).path
            projectsRef(uid).document(projectDocId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncAllFromLocal(
        projects: List<VideoProjectEntity>,
        clipsByProject: Map<Long, List<ClipEntity>>
    ): Result<Int> {
        return try {
            var count = 0
            for (project in projects) {
                val clips = clipsByProject[project.id].orEmpty()
                if (clips.isNotEmpty()) {
                    syncProjectClips(project, clips).getOrThrow()
                } else {
                    syncProject(project).getOrThrow()
                }
                count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/projects")
            Result.failure(e)
        }
    }

    suspend fun clearAllCloudData(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val clips = clipsRef(uid).get().await()
            for (doc in clips.documents) {
                docPath = doc.reference.path
                doc.reference.delete().await()
            }
            val projects = projectsRef(uid).get().await()
            for (doc in projects.documents) {
                docPath = doc.reference.path
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
