package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.engine.KinoSceneRenderer
import com.example.model.KinoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.coroutineContext

data class ExportResult(
    val shareUri: Uri,
    val savedToGallery: Boolean,
    val fileSizeBytes: Long,
    val framesRendered: Int
)

/**
 * Hardware-accelerated H.264 MP4 exporter using MediaCodec + Surface + MediaMuxer.
 * Draws frames with the exact same KinoSceneRenderer used by the live 60fps preview.
 */
object VideoExporter {
    private const val TAG = "VideoExporter"
    private const val MIME_AVC = "video/avc"
    private const val TIMEOUT_US = 10_000L

    suspend fun exportToMp4(
        context: Context,
        project: KinoProject,
        exportFps: Int = 30,
        onProgress: (Float, Int, Int) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.Default) {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var inputSurface: android.view.Surface? = null

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "kinoflow_video" }
            .take(36)
        val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")

        val ratio = project.aspectOption
        val width = ratio.widthPx
        val height = ratio.heightPx
        val fps = exportFps.coerceIn(24, 60)
        val totalFrames = (project.totalDurationSec * fps).toInt().coerceAtLeast(fps * 2)

        try {
            val format = MediaFormat.createVideoFormat(MIME_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (fps >= 60) 6_000_000 else 4_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MIME_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()

            val encoder = codec
            val mp4Muxer = muxer

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            trackIndex = mp4Muxer.addTrack(encoder.outputFormat)
                            mp4Muxer.start()
                            muxerStarted = true
                        }
                    } else if (outputIndex >= 0) {
                        val encodedData = encoder.getOutputBuffer(outputIndex)
                        if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                mp4Muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                            }
                        }
                        encoder.releaseOutputBuffer(outputIndex, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            break
                        }
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val timeSec = frameIdx.toDouble() / fps.toDouble()

                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else {
                    inputSurface.lockCanvas(null)
                }
                try {
                    KinoSceneRenderer.drawProjectFrame(
                        canvas = canvas,
                        width = width.toFloat(),
                        height = height.toFloat(),
                        project = project,
                        globalTimeSec = timeSec,
                        showHud = true
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)
                if (frameIdx % 2 == 0 || frameIdx == totalFrames - 1) {
                    onProgress((frameIdx + 1).toFloat() / totalFrames.toFloat(), frameIdx + 1, totalFrames)
                }
            }

            drainEncoder(endOfStream = true)

            val savedToGallery = trySaveToMediaStore(context, outFile, "${safeName}.mp4")
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            Result.success(
                ExportResult(
                    shareUri = shareUri,
                    savedToGallery = savedToGallery,
                    fileSizeBytes = outFile.length(),
                    framesRendered = totalFrames
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            outFile.delete()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "MP4 export failed", e)
            outFile.delete()
            Result.failure(e)
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                inputSurface?.release()
            } catch (_: Exception) {
            }
            try {
                if (muxerStarted) muxer?.stop()
            } catch (_: Exception) {
            }
            try {
                muxer?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun trySaveToMediaStore(context: Context, source: File, displayName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/KinoFlow")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(source).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not copy MP4 to MediaStore", e)
            false
        }
    }
}
