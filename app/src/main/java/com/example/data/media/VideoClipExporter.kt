package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.ExportResolution
import com.example.data.FormatUtils
import com.example.data.local.ClipEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer

private const val TAG = "VideoClipExporter"
private const val DEFAULT_BUFFER_SIZE = 1024 * 1024

data class ExportResult(
    val galleryUri: String,
    val shareFilePath: String,
    val appliedResolution: String
)

class VideoClipExporter(private val context: Context) {

    suspend fun exportClipToGallery(
        sourceUriString: String,
        clip: ClipEntity,
        resolution: ExportResolution,
        onProgress: (Float) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceUri = Uri.parse(sourceUriString)
            val safeName = "${FormatUtils.sanitizeFileName(clip.title)}_rank${clip.rank}_${clip.aspectRatio.replace(':', 'x')}.mp4"
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val tempOutput = File(exportDir, safeName)
            if (tempOutput.exists()) tempOutput.delete()

            onProgress(0.1f)
            trimMp4Lossless(
                sourceUri = sourceUri,
                outputFile = tempOutput,
                startUs = clip.startSec.coerceAtLeast(0) * 1_000_000L,
                endUs = clip.endSec.coerceAtLeast(clip.startSec + 1) * 1_000_000L,
                onProgress = { trimFrac -> onProgress(0.1f + trimFrac * 0.72f) }
            )

            onProgress(0.85f)
            val galleryUri = saveMp4ToMediaStore(tempOutput, safeName)
            onProgress(1f)

            ExportResult(
                galleryUri = galleryUri.toString(),
                shareFilePath = tempOutput.absolutePath,
                appliedResolution = resolution.label
            )
        }.onFailure { e ->
            Log.e(TAG, "Failed to export clip '${clip.title}'", e)
        }
    }

    private fun trimMp4Lossless(
        sourceUri: Uri,
        outputFile: File,
        startUs: Long,
        endUs: Long,
        onProgress: (Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, sourceUri, null)
            val trackCount = extractor.trackCount
            if (trackCount <= 0) {
                throw IllegalStateException("No playable video or audio tracks found in source file.")
            }

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val indexMap = HashMap<Int, Int>(trackCount)
            var maxInputSize = DEFAULT_BUFFER_SIZE
            var videoTrackIndex = -1

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstTrack = muxer.addTrack(format)
                    indexMap[i] = dstTrack
                    if (mime.startsWith("video/")) {
                        videoTrackIndex = i
                        if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                            muxer.setOrientationHint(format.getInteger(MediaFormat.KEY_ROTATION))
                        }
                    }
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val size = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (size > maxInputSize) maxInputSize = size
                    }
                }
            }

            if (indexMap.isEmpty()) {
                throw IllegalStateException("Source file has no MP4-compatible video or audio tracks.")
            }

            val buffer = ByteBuffer.allocate(maxInputSize)
            val bufferInfo = MediaCodec.BufferInfo()

            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            muxer.start()

            val firstPtsPerTrack = HashMap<Int, Long>()
            val clipSpanUs = (endUs - startUs).coerceAtLeast(1_000_000L)
            var samplesWritten = 0

            while (true) {
                val sampleTrack = extractor.sampleTrackIndex
                if (sampleTrack < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs && samplesWritten > 0) {
                    if (videoTrackIndex < 0 || sampleTrack == videoTrackIndex) {
                        break
                    }
                    extractor.advance()
                    continue
                }

                val dstTrack = indexMap[sampleTrack]
                if (dstTrack != null && sampleTimeUs >= startUs - 500_000L) {
                    bufferInfo.offset = 0
                    bufferInfo.size = extractor.readSampleData(buffer, 0)
                    if (bufferInfo.size < 0) {
                        break
                    }
                    val basePts = firstPtsPerTrack.getOrPut(sampleTrack) { sampleTimeUs }
                    bufferInfo.presentationTimeUs = (sampleTimeUs - basePts).coerceAtLeast(0L)
                    bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else {
                        0
                    }
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                    samplesWritten++
                    val progress = ((sampleTimeUs - startUs).toFloat() / clipSpanUs.toFloat()).coerceIn(0f, 1f)
                    if (samplesWritten % 15 == 0) {
                        onProgress(progress)
                    }
                }
                extractor.advance()
            }

            if (samplesWritten == 0) {
                throw IllegalStateException("Could not extract frames for this time range.")
            }
            muxer.stop()
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun saveMp4ToMediaStore(file: File, displayName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClipForge")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Unable to create gallery video entry.")

        resolver.openOutputStream(uri)?.use { output ->
            FileInputStream(file).use { input ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Unable to write exported MP4 to gallery.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    fun buildShareIntent(clip: ClipEntity): Intent? {
        val filePath = clip.exportedFilePath ?: return null
        val file = File(filePath)
        if (!file.exists()) return null
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_TITLE, clip.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
