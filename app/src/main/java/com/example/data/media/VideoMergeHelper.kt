package com.example.data.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

/**
 * Input episode clip to concatenate sequentially into a single MP4 video file.
 */
data class MergeClipInput(
    val episodeId: String,
    val label: String,
    val uri: Uri,
)

/**
 * Output of an on-device MP4 merge, including exact chapter start offsets (in ms)
 * keyed by episodeId so viewers can jump directly to any season/episode.
 */
data class MergedVideoOutput(
    val videoInfo: SelectedVideoInfo,
    val outputFile: File,
    val chapterStartMsByEpisodeId: Map<String, Long>,
    val totalDurationMs: Long,
)

/**
 * Zero-dependency on-device video merger using Android's MediaExtractor + MediaMuxer.
 * Concatenates compatible MP4/H.264/AAC clips losslessly (no slow re-encoding) into
 * one continuous MP4 file and computes exact chapter timestamps for every episode.
 */
object VideoMergeHelper {

    suspend fun mergeClipsLosslessly(
        context: Context,
        seriesTitle: String,
        clips: List<MergeClipInput>,
        onProgress: (message: String, fraction: Float) -> Unit,
    ): Result<MergedVideoOutput> = withContext(Dispatchers.IO) {
        if (clips.size < 2) {
            return@withContext Result.failure(
                IllegalArgumentException("Select at least 2 episode video files to merge into one video.")
            )
        }

        val safeBase = seriesTitle.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "cinova_series" }
            .take(40)
        val mergeDir = File(context.cacheDir, "merged_series").apply { mkdirs() }
        val outputFile = File(mergeDir, "${safeBase}_merged_${System.currentTimeMillis()}.mp4")

        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            onProgress("Checking compatibility of ${clips.size} videos…", 0.05f)

            val firstExtractor = MediaExtractor()
            var refVideoMime: String? = null
            var refWidth = 0
            var refHeight = 0
            var refAudioMime: String? = null
            var refSampleRate = 0
            var refChannels = 0
            var outVideoTrack = -1
            var outAudioTrack = -1

            try {
                firstExtractor.setDataSource(context, clips.first().uri, null)
                val firstVideoFormat = findTrackFormat(firstExtractor, "video/")
                    ?: throw IllegalArgumentException("${clips.first().label} does not contain a video track.")
                val firstAudioFormat = findTrackFormat(firstExtractor, "audio/")

                refVideoMime = firstVideoFormat.getString(MediaFormat.KEY_MIME)
                refWidth = firstVideoFormat.getIntegerOrDefault(MediaFormat.KEY_WIDTH, 0)
                refHeight = firstVideoFormat.getIntegerOrDefault(MediaFormat.KEY_HEIGHT, 0)
                refAudioMime = firstAudioFormat?.getString(MediaFormat.KEY_MIME)
                refSampleRate = firstAudioFormat?.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 0) ?: 0
                refChannels = firstAudioFormat?.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 0) ?: 0

                if (refVideoMime != MediaFormat.MIMETYPE_VIDEO_AVC && refVideoMime != MediaFormat.MIMETYPE_VIDEO_HEVC) {
                    throw IllegalStateException(
                        "Direct file merge supports MP4 (H.264/HEVC) clips. Upload the episodes separately and keep 'Merge all seasons & episodes' enabled for seamless continuous playback."
                    )
                }

                muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                outVideoTrack = muxer.addTrack(firstVideoFormat)
                if (firstAudioFormat != null) {
                    outAudioTrack = muxer.addTrack(firstAudioFormat)
                }
                muxer.start()
                muxerStarted = true
            } finally {
                firstExtractor.release()
            }

            val maxBufferSize = 2 * 1024 * 1024 // 2 MB sample buffer
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            val chapterStartMs = mutableMapOf<String, Long>()
            var cumulativeOffsetUs = 0L

            clips.forEachIndexed { index, clip ->
                coroutineContext.ensureActive()
                val baseProgress = 0.1f + (index.toFloat() / clips.size.toFloat()) * 0.85f
                onProgress("Merging ${clip.label} (${index + 1}/${clips.size})…", baseProgress)

                chapterStartMs[clip.episodeId] = cumulativeOffsetUs / 1000L

                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(context, clip.uri, null)
                    val videoTrackIdx = findTrackIndex(extractor, "video/")
                        ?: throw IllegalArgumentException("${clip.label} has no video track.")
                    val vFormat = extractor.getTrackFormat(videoTrackIdx)
                    val vMime = vFormat.getString(MediaFormat.KEY_MIME)
                    val w = vFormat.getIntegerOrDefault(MediaFormat.KEY_WIDTH, 0)
                    val h = vFormat.getIntegerOrDefault(MediaFormat.KEY_HEIGHT, 0)

                    if (vMime != refVideoMime || w != refWidth || h != refHeight) {
                        throw IllegalStateException(
                            "${clip.label} (${w}×${h} $vMime) doesn't match the first episode (${refWidth}×${refHeight} $refVideoMime). Upload episodes separately with 'Merge all seasons & episodes' turned ON to play them seamlessly back-to-back."
                        )
                    }

                    val audioTrackIdx = findTrackIndex(extractor, "audio/")
                    if (outAudioTrack != -1 && audioTrackIdx != null) {
                        val aFormat = extractor.getTrackFormat(audioTrackIdx)
                        val aMime = aFormat.getString(MediaFormat.KEY_MIME)
                        val sr = aFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 0)
                        val ch = aFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 0)
                        if (aMime != refAudioMime || sr != refSampleRate || ch != refChannels) {
                            throw IllegalStateException(
                                "${clip.label} audio format doesn't match the first episode. Upload episodes separately with 'Merge all seasons & episodes' ON for gapless playback."
                            )
                        }
                    }

                    var clipMaxPtsUs = 0L

                    // Write video samples
                    extractor.selectTrack(videoTrackIdx)
                    var firstVideoPtsUs = -1L
                    while (true) {
                        coroutineContext.ensureActive()
                        val sampleSize = extractor.readSampleData(buffer, 0)
                        if (sampleSize < 0) break
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleTimeUs < 0) break
                        if (firstVideoPtsUs < 0) firstVideoPtsUs = sampleTimeUs
                        val normalizedPts = (sampleTimeUs - firstVideoPtsUs).coerceAtLeast(0L)
                        if (normalizedPts > clipMaxPtsUs) clipMaxPtsUs = normalizedPts

                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = cumulativeOffsetUs + normalizedPts
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(outVideoTrack, buffer, bufferInfo)
                        extractor.advance()
                    }
                    extractor.unselectTrack(videoTrackIdx)

                    // Write audio samples
                    if (outAudioTrack != -1 && audioTrackIdx != null) {
                        extractor.selectTrack(audioTrackIdx)
                        var firstAudioPtsUs = -1L
                        while (true) {
                            coroutineContext.ensureActive()
                            val sampleSize = extractor.readSampleData(buffer, 0)
                            if (sampleSize < 0) break
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleTimeUs < 0) break
                            if (firstAudioPtsUs < 0) firstAudioPtsUs = sampleTimeUs
                            val normalizedPts = (sampleTimeUs - firstAudioPtsUs).coerceAtLeast(0L)
                            if (normalizedPts > clipMaxPtsUs) clipMaxPtsUs = normalizedPts

                            bufferInfo.offset = 0
                            bufferInfo.size = sampleSize
                            bufferInfo.presentationTimeUs = cumulativeOffsetUs + normalizedPts
                            bufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(outAudioTrack, buffer, bufferInfo)
                            extractor.advance()
                        }
                        extractor.unselectTrack(audioTrackIdx)
                    }

                    // Advance offset past the clip (small 33ms frame pad to prevent timestamp overlap)
                    cumulativeOffsetUs += clipMaxPtsUs + 33_333L
                } finally {
                    extractor.release()
                }
            }

            muxer.stop()
            muxerStarted = false
            muxer.release()
            muxer = null

            val totalMs = (cumulativeOffsetUs / 1000L).coerceAtLeast(0L)
            onProgress("Merge complete! Ready to upload.", 1f)
            Result.success(
                MergedVideoOutput(
                    videoInfo = SelectedVideoInfo(
                        uri = Uri.fromFile(outputFile),
                        fileName = outputFile.name,
                        sizeBytes = outputFile.length().coerceAtLeast(0L),
                        mimeType = "video/mp4",
                    ),
                    outputFile = outputFile,
                    chapterStartMsByEpisodeId = chapterStartMs,
                    totalDurationMs = totalMs,
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            cleanupMuxerAndFile(muxer, muxerStarted, outputFile)
            throw e
        } catch (e: Exception) {
            cleanupMuxerAndFile(muxer, muxerStarted, outputFile)
            Result.failure(e)
        }
    }

    private fun cleanupMuxerAndFile(muxer: MediaMuxer?, started: Boolean, file: File) {
        try {
            if (started) muxer?.stop()
        } catch (_: Exception) { }
        try {
            muxer?.release()
        } catch (_: Exception) { }
        try {
            if (file.exists()) file.delete()
        } catch (_: Exception) { }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }

    private fun findTrackFormat(extractor: MediaExtractor, mimePrefix: String): MediaFormat? {
        val idx = findTrackIndex(extractor, mimePrefix) ?: return null
        return extractor.getTrackFormat(idx)
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int =
        if (containsKey(key)) getInteger(key) else default
}
