package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnalysisProgress
import com.example.data.AnalysisUiState
import com.example.data.ClipFilter
import com.example.data.ClipRepository
import com.example.data.ExportResolution
import com.example.data.ExportUiState
import com.example.data.HookMode
import com.example.data.HookStyle
import com.example.data.ImportedVideoMeta
import com.example.data.StudioPreferences
import com.example.data.local.ClipEntity
import com.example.data.local.VideoProjectEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudioViewModel"

sealed interface ImportPreviewState {
    data object Idle : ImportPreviewState
    data class Loading(val message: String) : ImportPreviewState
    data class Ready(val meta: ImportedVideoMeta) : ImportPreviewState
    data class Error(val message: String) : ImportPreviewState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClipRepository(application.applicationContext)

    val allProjects: StateFlow<List<VideoProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allClips: StateFlow<List<ClipEntity>> = repository.allClips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudProjectCount: StateFlow<Int> = repository.cloudProjects
        .map { it.size }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val cloudClipCount: StateFlow<Int> = repository.cloudClips
        .map { it.size }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val preferences: StateFlow<StudioPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    private val _importState = MutableStateFlow<ImportPreviewState>(ImportPreviewState.Idle)
    val importState: StateFlow<ImportPreviewState> = _importState.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _selectedClipFilter = MutableStateFlow(ClipFilter.ALL)
    val selectedClipFilter: StateFlow<ClipFilter> = _selectedClipFilter.asStateFlow()

    private val _isRegeneratingHook = MutableStateFlow(false)
    val isRegeneratingHook: StateFlow<Boolean> = _isRegeneratingHook.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    fun observeProject(projectId: Long): Flow<VideoProjectEntity?> =
        repository.observeProject(projectId)

    fun observeClipsForProject(projectId: Long): Flow<List<ClipEntity>> =
        repository.observeClipsForProject(projectId)

    fun observeClip(clipId: Long): Flow<ClipEntity?> =
        repository.observeClip(clipId)

    fun setClipFilter(filter: ClipFilter) {
        _selectedClipFilter.value = filter
    }

    fun clearStatusBanner() {
        _statusBannerMessage.value = null
    }

    fun resetImportState() {
        _importState.value = ImportPreviewState.Idle
    }

    fun resetAnalysisState() {
        _analysisState.value = AnalysisUiState.Idle
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun inspectLocalVideo(uri: Uri) {
        viewModelScope.launch {
            _importState.value = ImportPreviewState.Loading("Reading video duration, resolution & thumbnail…")
            try {
                val result = repository.inspectLocalVideo(uri)
                result.onSuccess { meta ->
                    _importState.value = ImportPreviewState.Ready(meta)
                }.onFailure { err ->
                    _importState.value = ImportPreviewState.Error(
                        err.localizedMessage ?: "Unable to read the selected video file."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local video inspection error", e)
                _importState.value = ImportPreviewState.Error(
                    e.localizedMessage ?: "Failed to inspect local video."
                )
            }
        }
    }

    fun inspectYouTubeUrl(url: String) {
        viewModelScope.launch {
            _importState.value = ImportPreviewState.Loading("Fetching public YouTube video metadata…")
            try {
                val result = repository.inspectYouTubeUrl(url)
                result.onSuccess { meta ->
                    _importState.value = ImportPreviewState.Ready(meta)
                }.onFailure { err ->
                    _importState.value = ImportPreviewState.Error(
                        err.localizedMessage ?: "Could not fetch YouTube video metadata."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "YouTube metadata fetch error", e)
                _importState.value = ImportPreviewState.Error(
                    e.localizedMessage ?: "Failed to load YouTube URL."
                )
            }
        }
    }

    fun createProjectAndAnalyze(
        meta: ImportedVideoMeta,
        targetDurationSec: Int,
        hookStyle: HookStyle,
        hookMode: HookMode,
        transcriptInput: String,
        onProjectCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val projectId = repository.createProject(
                    meta = meta,
                    targetDurationSec = targetDurationSec,
                    hookStyle = hookStyle,
                    hookMode = hookMode,
                    transcriptInput = transcriptInput
                )
                _importState.value = ImportPreviewState.Idle
                onProjectCreated(projectId)
                startAnalysis(projectId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create project", e)
                _importState.value = ImportPreviewState.Error(
                    e.localizedMessage ?: "Could not create project."
                )
            }
        }
    }

    fun startAnalysis(projectId: Long) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Running(
                AnalysisProgress(
                    stageIndex = 1,
                    stageTitle = "Starting AI Studio pipeline",
                    detail = "Preparing your video for complete analysis",
                    fraction = 0.08f
                )
            )
            try {
                val result = repository.runFullAiAnalysis(projectId) { progress ->
                    _analysisState.value = AnalysisUiState.Running(progress)
                }
                result.onSuccess { clips ->
                    val top = clips.maxOfOrNull { it.totalScore } ?: 0
                    _analysisState.value = AnalysisUiState.Completed(
                        projectId = projectId,
                        clipCount = clips.size,
                        topScore = top
                    )
                }.onFailure { err ->
                    Log.e(TAG, "Analysis failed", err)
                    _analysisState.value = AnalysisUiState.Error(
                        message = err.localizedMessage ?: "AI analysis failed. Check your connection and retry.",
                        projectId = projectId
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected analysis failure", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = e.localizedMessage ?: "Unexpected error during analysis.",
                    projectId = projectId
                )
            }
        }
    }

    fun attachLocalVideoToProject(projectId: Long, uri: Uri) {
        viewModelScope.launch {
            val result = repository.attachLocalVideoToProject(projectId, uri)
            result.onSuccess {
                _statusBannerMessage.value = "Local video attached — playback & MP4 export unlocked."
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to attach local video."
            }
        }
    }

    fun updateClip(clip: ClipEntity) {
        viewModelScope.launch {
            repository.updateClip(clip)
        }
    }

    fun renameClip(clipId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameClip(clipId, newTitle)
            _statusBannerMessage.value = "Clip renamed."
        }
    }

    fun deleteClip(clip: ClipEntity) {
        viewModelScope.launch {
            repository.deleteClip(clip)
            _statusBannerMessage.value = "Clip deleted and remaining clips re-ranked."
        }
    }

    fun regenerateHook(clip: ClipEntity, style: HookStyle) {
        viewModelScope.launch {
            _isRegeneratingHook.value = true
            try {
                val result = repository.regenerateClipHook(clip, style)
                result.onSuccess {
                    _statusBannerMessage.value = "Generated a fresh ${style.label.lowercase()} hook."
                }.onFailure { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Could not regenerate hook."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isRegeneratingHook.value = false
            }
        }
    }

    fun renameProject(projectId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newTitle)
            _statusBannerMessage.value = "Project renamed."
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            _statusBannerMessage.value = "Project removed from history."
        }
    }

    fun exportSingleClip(
        project: VideoProjectEntity,
        clip: ClipEntity,
        resolution: ExportResolution
    ) {
        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(
                currentClipTitle = clip.title,
                currentIndex = 1,
                totalCount = 1,
                progress = 0.05f
            )
            try {
                val result = repository.exportClip(project, clip, resolution) { frac ->
                    _exportState.value = ExportUiState.Exporting(
                        currentClipTitle = clip.title,
                        currentIndex = 1,
                        totalCount = 1,
                        progress = frac
                    )
                }
                result.onSuccess { exported ->
                    _exportState.value = ExportUiState.Success(
                        exportedCount = 1,
                        lastSavedUri = exported.galleryUri,
                        message = "Saved '${clip.title}' (${resolution.label} MP4) to Movies/ClipForge."
                    )
                }.onFailure { err ->
                    _exportState.value = ExportUiState.Error(
                        err.localizedMessage ?: "Failed to export clip."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun exportAllClips(
        project: VideoProjectEntity,
        clips: List<ClipEntity>,
        resolution: ExportResolution
    ) {
        if (clips.isEmpty()) return
        viewModelScope.launch {
            var exportedCount = 0
            var lastUri = ""
            try {
                clips.forEachIndexed { index, clip ->
                    _exportState.value = ExportUiState.Exporting(
                        currentClipTitle = clip.title,
                        currentIndex = index + 1,
                        totalCount = clips.size,
                        progress = (index.toFloat() / clips.size.toFloat())
                    )
                    val result = repository.exportClip(project, clip, resolution) { innerFrac ->
                        val overall = (index + innerFrac) / clips.size.toFloat()
                        _exportState.value = ExportUiState.Exporting(
                            currentClipTitle = clip.title,
                            currentIndex = index + 1,
                            totalCount = clips.size,
                            progress = overall
                        )
                    }
                    result.onSuccess {
                        exportedCount++
                        lastUri = it.galleryUri
                    }.onFailure { err ->
                        _exportState.value = ExportUiState.Error(
                            "Export stopped on '${clip.title}': ${err.localizedMessage ?: "Unknown error"}"
                        )
                        return@launch
                    }
                }
                _exportState.value = ExportUiState.Success(
                    exportedCount = exportedCount,
                    lastSavedUri = lastUri,
                    message = "Exported all $exportedCount clips (${resolution.label} MP4) to Movies/ClipForge."
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun buildShareIntent(clip: ClipEntity): Intent? = repository.buildShareIntent(clip)

    fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        viewModelScope.launch {
            repository.updatePreferences(transform)
        }
    }

    fun syncAllToCloud() {
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                val result = repository.syncAllLocalToCloud()
                result.onSuccess { count ->
                    _statusBannerMessage.value = "Synced $count project${if (count == 1) "" else "s"} to Firestore."
                }.onFailure { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Cloud sync failed."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _statusBannerMessage.value = "All local and cloud projects cleared."
        }
    }
}
