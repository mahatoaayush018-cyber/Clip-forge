package com.example.data.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.FormatUtils
import com.example.data.ImportedVideoMeta
import com.example.data.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "VideoMetadataService"

data class SampledFrame(
    val timestampSec: Int,
    val bitmap: Bitmap
)

class VideoMetadataService(private val context: Context) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun extractLocalVideoMetadata(uri: Uri): Result<ImportedVideoMeta> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Attempt persistable permission when picked via OpenDocument (safe to ignore for Photo Picker).
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }

                var displayName = "Imported Video"
                var fileSize = 0L
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)
                                ?.substringBeforeLast('.')
                                ?.replace('_', ' ')
                                ?.trim()
                                .orEmpty()
                                .ifBlank { displayName }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            fileSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val durationMs = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    val rawWidth = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    val rawHeight = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    val rotation = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0

                    val widthPx = if (rotation == 90 || rotation == 270) rawHeight else rawWidth
                    val heightPx = if (rotation == 90 || rotation == 270) rawWidth else rawHeight

                    val thumbTimeUs = min(durationMs / 4L, 3_000L).coerceAtLeast(0L) * 1000L
                    val frame = retriever.getFrameAtTime(
                        thumbTimeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    ) ?: retriever.frameAtTime

                    val thumbPath = frame?.let { saveThumbnailBitmap(it, "thumb_${System.currentTimeMillis()}") }
                    if (frame != null && !frame.isRecycled) {
                        frame.recycle()
                    }

                    ImportedVideoMeta(
                        title = displayName,
                        channelOrSource = "Device Gallery",
                        durationMs = durationMs.coerceAtLeast(0L),
                        widthPx = widthPx,
                        heightPx = heightPx,
                        thumbnailPath = thumbPath,
                        sourceUri = uri.toString(),
                        sourceType = SourceType.LOCAL_VIDEO,
                        fileSizeBytes = fileSize
                    )
                } finally {
                    runCatching { retriever.release() }
                }
            }.onFailure { e ->
                Log.e(TAG, "Failed to extract local video metadata", e)
            }
        }

    suspend fun fetchYouTubeMetadata(rawUrl: String): Result<ImportedVideoMeta> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = rawUrl.trim()
                require(FormatUtils.isValidYouTubeUrl(url)) {
                    "Enter a valid YouTube watch, Shorts, or youtu.be link."
                }
                val encoded = URLEncoder.encode(url, "UTF-8")
                val oembedUrl = "https://www.youtube.com/oembed?url=$encoded&format=json"
                val request = Request.Builder()
                    .url(oembedUrl)
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException(
                            "Could not reach YouTube metadata (HTTP ${response.code}). Verify the link is public."
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        throw IllegalStateException("Empty metadata response from YouTube.")
                    }
                    val json = JSONObject(body)
                    val title = json.optString("title").ifBlank { "YouTube Video" }
                    val author = json.optString("author_name").ifBlank { "YouTube Creator" }
                    val thumbUrl = json.optString("thumbnail_url").takeIf { it.isNotBlank() }

                    ImportedVideoMeta(
                        title = title,
                        channelOrSource = author,
                        durationMs = 0L,
                        widthPx = json.optInt("width", 1920),
                        heightPx = json.optInt("height", 1080),
                        thumbnailPath = thumbUrl,
                        sourceUri = url,
                        sourceType = SourceType.YOUTUBE_URL,
                        fileSizeBytes = 0L
                    )
                }
            }.onFailure { e ->
                Log.e(TAG, "Failed to fetch YouTube oEmbed metadata", e)
            }
        }

    suspend fun sampleKeyframes(
        uriString: String,
        durationMs: Long,
        maxFrames: Int = 8
    ): List<SampledFrame> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<SampledFrame>()
        val retriever = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(uriString)
            retriever.setDataSource(context, uri)
            val safeDurationMs = if (durationMs > 0L) {
                durationMs
            } else {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            }
            if (safeDurationMs <= 0L) return@withContext emptyList()

            val frameCount = when {
                safeDurationMs < 20_000L -> min(maxFrames, 4)
                safeDurationMs < 60_000L -> min(maxFrames, 6)
                else -> maxFrames
            }.coerceAtLeast(1)

            val stepMs = safeDurationMs / (frameCount + 1)
            for (i in 1..frameCount) {
                val timeMs = (stepMs * i).coerceIn(0L, max(0L, safeDurationMs - 500L))
                val bitmap = retriever.getFrameAtTime(
                    timeMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: continue
                val scaled = scaleBitmapDown(bitmap, maxDim = 512)
                if (scaled !== bitmap && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
                frames.add(SampledFrame(timestampSec = (timeMs / 1000L).toInt(), bitmap = scaled))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Keyframe sampling skipped or partial", e)
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    private fun saveThumbnailBitmap(source: Bitmap, baseName: String): String {
        val scaled = scaleBitmapDown(source, maxDim = 720)
        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val file = File(dir, "$baseName.jpg")
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        if (scaled !== source && !scaled.isRecycled) {
            scaled.recycle()
        }
        return file.absolutePath
    }

    private fun scaleBitmapDown(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val scale = maxDim.toFloat() / max(width, height).toFloat()
        val newW = (width * scale).roundToInt().coerceAtLeast(1)
        val newH = (height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
