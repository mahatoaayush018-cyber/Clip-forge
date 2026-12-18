package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM video_projects ORDER BY createdAtMs DESC")
    fun observeAllProjects(): Flow<List<VideoProjectEntity>>

    @Query("SELECT * FROM video_projects WHERE id = :projectId LIMIT 1")
    fun observeProjectById(projectId: Long): Flow<VideoProjectEntity?>

    @Query("SELECT * FROM video_projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: Long): VideoProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: VideoProjectEntity): Long

    @Update
    suspend fun updateProject(project: VideoProjectEntity)

    @Query("UPDATE video_projects SET title = :title WHERE id = :projectId")
    suspend fun renameProject(projectId: Long, title: String)

    @Query("UPDATE video_projects SET sourceUri = :sourceUri, sourceType = 'LOCAL_VIDEO', widthPx = :widthPx, heightPx = :heightPx, fileSizeBytes = :fileSizeBytes, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END WHERE id = :projectId")
    suspend fun attachLocalVideo(projectId: Long, sourceUri: String, widthPx: Int, heightPx: Int, fileSizeBytes: Long, durationMs: Long)

    @Query("DELETE FROM video_projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    @Query("DELETE FROM video_projects")
    suspend fun deleteAllProjects()
}

@Dao
interface ClipDao {
    @Query("SELECT * FROM generated_clips WHERE projectId = :projectId ORDER BY totalScore DESC, hookStrengthScore DESC, id ASC")
    fun observeClipsForProject(projectId: Long): Flow<List<ClipEntity>>

    @Query("SELECT * FROM generated_clips ORDER BY totalScore DESC, hookStrengthScore DESC, id ASC")
    fun observeAllClips(): Flow<List<ClipEntity>>

    @Query("SELECT * FROM generated_clips WHERE id = :clipId LIMIT 1")
    fun observeClipById(clipId: Long): Flow<ClipEntity?>

    @Query("SELECT * FROM generated_clips WHERE id = :clipId LIMIT 1")
    suspend fun getClipById(clipId: Long): ClipEntity?

    @Query("SELECT * FROM generated_clips WHERE projectId = :projectId ORDER BY totalScore DESC, hookStrengthScore DESC, id ASC")
    suspend fun getClipsForProject(projectId: Long): List<ClipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClips(clips: List<ClipEntity>)

    @Update
    suspend fun updateClip(clip: ClipEntity)

    @Query("UPDATE generated_clips SET title = :title WHERE id = :clipId")
    suspend fun renameClip(clipId: Long, title: String)

    @Query("UPDATE generated_clips SET exportedUri = :uri, exportedFilePath = :path, exportedAtMs = :timestamp, exportResolution = :resolution WHERE id = :clipId")
    suspend fun markExported(clipId: Long, uri: String, path: String, timestamp: Long, resolution: String)

    @Query("DELETE FROM generated_clips WHERE id = :clipId")
    suspend fun deleteClipById(clipId: Long)

    @Query("DELETE FROM generated_clips WHERE projectId = :projectId")
    suspend fun deleteClipsForProject(projectId: Long)

    @Delete
    suspend fun deleteClip(clip: ClipEntity)
}
