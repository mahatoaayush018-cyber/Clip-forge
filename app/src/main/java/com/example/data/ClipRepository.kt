package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.ai.ClipAiEngine
import com.example.data.ai.GeneratedHookResult
import com.example.data.firebase.CloudClip
import com.example.data.firebase.CloudVideoProject
import com.example.data.firebase.FirestoreStudioRepository
import com.example.data.local.ClipDao
import com.example.data.local.ClipEntity
import com.example.data.local.ClipForgeDatabase
import com.example.data.local.ProjectDao
import com.example.data.local.SettingsStore
import com.example.data.local.VideoProjectEntity
import com.example.data.media.ExportResult
import com.example.data.media.VideoClipExporter
import com.example.data.media.VideoMetadataService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ClipRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = ClipForgeDatabase.getInstance(appContext)
    private val projectDao: ProjectDao = database.projectDao()
    private val clipDao: ClipDao = database.clipDao()
    private val settingsStore = SettingsStore(appContext)
    private val metadataService = VideoMetadataService(appContext)
    private val exporter = VideoClipExporter(appContext)
    private val aiEngine = ClipAiEngine()
    private val cloudRepo = FirestoreStudioRepository(appContext)

    val allProjects: Flow<List<VideoProjectEntity>> = projectDao.observeAllProjects()
    val allClips: Flow<List<ClipEntity>> = clipDao.observeAllClips()
    val cloudProjects: Flow<List<CloudVideoProject>> = cloudRepo.observeCloudProjects()
    val cloudClips: Flow<List<CloudClip>> = cloudRepo.observeCloudClips()
    val preferences: Flow<StudioPreferences> = settingsStore.preferencesFlow

    fun observeProject(projectId: Long): Flow<VideoProjectEntity?> =
        projectDao.observeProjectById(projectId)

    fun observeClipsForProject(projectId: Long): Flow<List<ClipEntity>> =
        clipDao.observeClipsForProject(projectId)

    fun observeClip(clipId: Long): Flow<ClipEntity?> =
        clipDao.observeClipById(clipId)

    suspend fun getProject(projectId: Long): VideoProjectEntity? =
        projectDao.getProjectById(projectId)

    suspend fun getClipsForProject(projectId: Long): List<ClipEntity> =
        clipDao.getClipsForProject(projectId)

    suspend fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        settingsStore.updatePreferences(transform)
    }

    suspend fun inspectLocalVideo(uri: Uri): Result<ImportedVideoMeta> =
        metadataService.extractLocalVideoMetadata(uri)

    suspend fun inspectYouTubeUrl(url: String): Result<ImportedVideoMeta> =
        metadataService.fetchYouTubeMetadata(url)

    suspend fun createProject(
        meta: ImportedVideoMeta,
        targetDurationSec: Int,
        hookStyle: HookStyle,
        hookMode: HookMode,
        transcriptInput: String
    ): Long {
        val entity = VideoProjectEntity(
            title = meta.title.trim().ifBlank { "Untitled Video" },
            sourceUri = meta.sourceUri,
            sourceType = meta.sourceType.name,
            channelOrSource = meta.channelOrSource,
            thumbnailPath = meta.thumbnailPath,
            durationMs = meta.durationMs,
            widthPx = meta.widthPx,
            heightPx = meta.heightPx,
            fileSizeBytes = meta.fileSizeBytes,
            targetClipDurationSec = targetDurationSec,
            preferredHookStyle = hookStyle.name,
            preferredHookMode = hookMode.name,
            transcriptInput = transcriptInput.trim(),
            status = ProjectStatus.READY.name
        )
        val newId = projectDao.insertProject(entity)
        cloudRepo.syncProject(entity.copy(id = newId))
        return newId
    }

    suspend fun attachLocalVideoToProject(projectId: Long, uri: Uri): Result<ImportedVideoMeta> {
        val result = metadataService.extractLocalVideoMetadata(uri)
        result.onSuccess { meta ->
            projectDao.attachLocalVideo(
                projectId = projectId,
                sourceUri = meta.sourceUri,
                widthPx = meta.widthPx,
                heightPx = meta.heightPx,
                fileSizeBytes = meta.fileSizeBytes,
                durationMs = meta.durationMs
            )
            projectDao.getProjectById(projectId)?.let { cloudRepo.syncProject(it) }
        }
        return result
    }

    suspend fun runFullAiAnalysis(
        projectId: Long,
        onProgress: (AnalysisProgress) -> Unit
    ): Result<List<ClipEntity>> {
        val project = projectDao.getProjectById(projectId)
            ?: return Result.failure(IllegalArgumentException("Project not found."))

        return try {
            projectDao.updateProject(project.copy(status = ProjectStatus.ANALYZING.name, errorMessage = null))
            val prefs = settingsStore.preferencesFlow.first()

            onProgress(
                AnalysisProgress(
                    stageIndex = 1,
                    stageTitle = "Inspecting source media",
                    detail = "Checking duration, framing, and audio readiness",
                    fraction = 0.14f
                )
            )

            val frames = if (project.sourceType == SourceType.LOCAL_VIDEO.name) {
                onProgress(
                    AnalysisProgress(
                        stageIndex = 2,
                        stageTitle = "Sampling timeline keyframes",
                        detail = "Extracting evenly-spaced frames from your video",
                        fraction = 0.30f
                    )
                )
                metadataService.sampleKeyframes(
                    uriString = project.sourceUri,
                    durationMs = project.durationMs,
                    maxFrames = 8
                )
            } else {
                onProgress(
                    AnalysisProgress(
                        stageIndex = 2,
                        stageTitle = "Preparing metadata & transcript",
                        detail = "Using authorized video metadata and supplied captions",
                        fraction = 0.30f
                    )
                )
                emptyList()
            }

            onProgress(
                AnalysisProgress(
                    stageIndex = 3,
                    stageTitle = "Detecting best moments & hooks",
                    detail = "Analyzing context, reactions, pacing, and opening lines",
                    fraction = 0.50f
                )
            )

            val clips = try {
                aiEngine.analyzeAndGenerateClips(
                    project = project,
                    frames = frames,
                    defaultAspectRatio = prefs.defaultAspectRatio,
                    defaultCaptionStyle = prefs.defaultCaptionStyle,
                    autoSilenceRemoval = prefs.autoSilenceRemoval,
                    autoSpeakerTracking = prefs.autoSpeakerTracking,
                    dynamicZoom = prefs.dynamicZoom,
                    smoothTransitions = prefs.smoothTransitions,
                    wordByWordCaptions = prefs.wordByWordCaptions,
                    onStreamChunk = { chars ->
                        val frac = (0.50f + (chars / 3500f).coerceAtMost(0.32f))
                        onProgress(
                            AnalysisProgress(
                                stageIndex = 4,
                                stageTitle = "Scoring & crafting hooks",
                                detail = "Evaluating 7 weighted categories ($chars chars streamed)",
                                fraction = frac
                            )
                        )
                    }
                )
            } finally {
                frames.forEach { frame ->
                    if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
                }
            }

            onProgress(
                AnalysisProgress(
                    stageIndex = 5,
                    stageTitle = "Ranking clips best to worst",
                    detail = "Saving ${clips.size} ranked clips to your studio & cloud",
                    fraction = 0.94f
                )
            )

            clipDao.deleteClipsForProject(projectId)
            clipDao.insertClips(clips)

            val topScore = clips.maxOfOrNull { it.totalScore } ?: 0
            val completedProject = project.copy(
                status = ProjectStatus.COMPLETED.name,
                errorMessage = null,
                clipCount = clips.size,
                topScore = topScore,
                analyzedAtMs = System.currentTimeMillis()
            )
            projectDao.updateProject(completedProject)
            val savedClips = clipDao.getClipsForProject(projectId)
            cloudRepo.syncProjectClips(completedProject, savedClips)

            onProgress(
                AnalysisProgress(
                    stageIndex = 5,
                    stageTitle = "Analysis complete",
                    detail = "${clips.size} clips ranked — Top score $topScore/100",
                    fraction = 1f
                )
            )

            Result.success(clips)
        } catch (e: Exception) {
            val failedProject = project.copy(
                status = ProjectStatus.FAILED.name,
                errorMessage = e.localizedMessage ?: "AI analysis failed."
            )
            projectDao.updateProject(failedProject)
            cloudRepo.syncProject(failedProject)
            Result.failure(e)
        }
    }

    suspend fun regenerateClipHook(clip: ClipEntity, style: HookStyle): Result<GeneratedHookResult> =
        runCatching {
            val generated = aiEngine.regenerateHook(clip, style)
            val updated = clip.copy(
                hookStyle = generated.hookStyle,
                hookTextOverlay = generated.hookTextOverlay,
                originalOpeningQuote = generated.originalOpeningQuote
            )
            clipDao.updateClip(updated)
            syncSingleProjectClipsToCloud(clip.projectId)
            generated
        }

    suspend fun updateClip(clip: ClipEntity) {
        clipDao.updateClip(clip)
        syncSingleProjectClipsToCloud(clip.projectId)
    }

    suspend fun renameClip(clipId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            clipDao.renameClip(clipId, clean)
            clipDao.getClipById(clipId)?.let { syncSingleProjectClipsToCloud(it.projectId) }
        }
    }

    suspend fun deleteClip(clip: ClipEntity) {
        clipDao.deleteClip(clip)
        recalculateProjectStats(clip.projectId)
        syncSingleProjectClipsToCloud(clip.projectId)
    }

    suspend fun renameProject(projectId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            projectDao.renameProject(projectId, clean)
            projectDao.getProjectById(projectId)?.let { cloudRepo.syncProject(it) }
        }
    }

    suspend fun deleteProject(projectId: Long) {
        projectDao.deleteProjectById(projectId)
        cloudRepo.deleteProjectAndClips(projectId)
    }

    suspend fun clearAllHistory() {
        projectDao.deleteAllProjects()
        cloudRepo.clearAllCloudData()
    }

    suspend fun syncAllLocalToCloud(): Result<Int> {
        val projects = projectDao.observeAllProjects().first()
        val clipsMap = projects.associate { it.id to clipDao.getClipsForProject(it.id) }
        return cloudRepo.syncAllFromLocal(projects, clipsMap)
    }

    private suspend fun syncSingleProjectClipsToCloud(projectId: Long) {
        val project = projectDao.getProjectById(projectId) ?: return
        val clips = clipDao.getClipsForProject(projectId)
        cloudRepo.syncProjectClips(project, clips)
    }

    suspend fun exportClip(
        project: VideoProjectEntity,
        clip: ClipEntity,
        resolution: ExportResolution,
        onProgress: (Float) -> Unit
    ): Result<ExportResult> {
        if (project.sourceType != SourceType.LOCAL_VIDEO.name) {
            return Result.failure(
                IllegalStateException(
                    "Attach a local video file to this project to trim and save an MP4 to your gallery. YouTube links are metadata-only."
                )
            )
        }
        val result = exporter.exportClipToGallery(project.sourceUri, clip, resolution, onProgress)
        result.onSuccess { exported ->
            clipDao.markExported(
                clipId = clip.id,
                uri = exported.galleryUri,
                path = exported.shareFilePath,
                timestamp = System.currentTimeMillis(),
                resolution = exported.appliedResolution
            )
            syncSingleProjectClipsToCloud(clip.projectId)
        }
        return result
    }

    fun buildShareIntent(clip: ClipEntity): Intent? = exporter.buildShareIntent(clip)

    private suspend fun recalculateProjectStats(projectId: Long) {
        val project = projectDao.getProjectById(projectId) ?: return
        val remaining = clipDao.getClipsForProject(projectId)
            .sortedWith(compareByDescending<ClipEntity> { it.totalScore }.thenByDescending { it.hookStrengthScore })
        remaining.forEachIndexed { idx, c ->
            if (c.rank != idx + 1) {
                clipDao.updateClip(c.copy(rank = idx + 1))
            }
        }
        projectDao.updateProject(
            project.copy(
                clipCount = remaining.size,
                topScore = remaining.maxOfOrNull { it.totalScore } ?: 0
            )
        )
    }
}
