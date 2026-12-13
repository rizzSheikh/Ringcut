package com.droid.ringcut.feature.editor.repository

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import com.droid.ringcut.feature.editor.models.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs

private const val PEAKS = 200
private const val WINDOW_US = 50_000L
private const val TIMEOUT_US = 10_000L

/** 500 waits of [TIMEOUT_US] without any progress: the decoder is stuck. */
private const val MAX_IDLE = 500

sealed interface LoadResult {
    data class Loaded(val song: Song) : LoadResult
    data object CantOpen : LoadResult
    data object Empty : LoadResult
    data object TooLarge : LoadResult
}

interface SongRepository {
    /** [onProgress] is called with 0..100 on a background thread. */
    suspend fun load(uri: String, onProgress: (Int) -> Unit): LoadResult
}

class MediaSongRepository(private val context: Context) : SongRepository {

    override suspend fun load(uri: String, onProgress: (Int) -> Unit): LoadResult =
        withContext(Dispatchers.Default) {
            try {
                read(Uri.parse(uri), onProgress, coroutineContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LoadResult.CantOpen
            } catch (e: OutOfMemoryError) {
                LoadResult.TooLarge
            }
        }

    private fun read(uri: Uri, onProgress: (Int) -> Unit, job: CoroutineContext): LoadResult {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
            if (it.length == 0L) return LoadResult.Empty
        } ?: return LoadResult.CantOpen

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return LoadResult.CantOpen
            extractor.selectTrack(track)
            val (windows, endUs) = decode(extractor, extractor.getTrackFormat(track), onProgress, job)
            if (endUs == 0L) return LoadResult.Empty
            return LoadResult.Loaded(Song(uri.toString(), nameOf(uri), endUs / 1000, resample(windows)))
        } finally {
            extractor.release()
        }
    }

    /** The peak of every [WINDOW_US] of audio, and where the audio ends. */
    private fun decode(
        extractor: MediaExtractor,
        format: MediaFormat,
        onProgress: (Int) -> Unit,
        job: CoroutineContext,
    ): Pair<List<Float>, Long> {
        val expectedUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            val windows = ArrayList<Float>()
            val info = MediaCodec.BufferInfo()
            var pcm = format
            var inputDone = false
            var endUs = 0L
            var percent = -1
            var idle = 0
            while (true) {
                job.ensureActive()
                if (!inputDone) {
                    val input = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (input >= 0) {
                        idle = 0
                        val size = extractor.readSampleData(codec.getInputBuffer(input)!!, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(input, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val output = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    pcm = codec.outputFormat
                } else if (output >= 0) {
                    idle = 0
                    if (info.size > 0) {
                        val buffer = codec.getOutputBuffer(output)!!
                        buffer.position(info.offset).limit(info.offset + info.size)
                        endUs = maxOf(endUs, addPeaks(windows, buffer, pcm, info.presentationTimeUs))
                    }
                    codec.releaseOutputBuffer(output, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    if (expectedUs > 0) {
                        val now = (endUs * 100 / expectedUs).toInt().coerceIn(0, 99)
                        if (now != percent) {
                            percent = now
                            onProgress(now)
                        }
                    }
                } else {
                    check(++idle < MAX_IDLE) { "Decoder stuck" }
                }
            }
            return windows to endUs
        } finally {
            codec.release()
        }
    }

    /** Adds the buffer's loudest samples to their windows and returns the time where it ends. */
    private fun addPeaks(windows: ArrayList<Float>, buffer: ByteBuffer, format: MediaFormat, startUs: Long): Long {
        val rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            format.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }
        val data = buffer.slice().order(ByteOrder.nativeOrder())
        val floats = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) data.asFloatBuffer() else null
        val shorts = if (floats == null) data.asShortBuffer() else null
        check(floats != null || encoding == AudioFormat.ENCODING_PCM_16BIT) { "PCM encoding $encoding" }
        val frames = (floats?.remaining() ?: shorts!!.remaining()) / channels
        for (frame in 0 until frames) {
            var level = 0f
            for (channel in 0 until channels) {
                val index = frame * channels + channel
                val value = floats?.get(index) ?: (shorts!!.get(index) / 32768f)
                level = maxOf(level, abs(value))
            }
            val window = ((startUs + frame * 1_000_000L / rate) / WINDOW_US).toInt().coerceAtLeast(0)
            while (windows.size <= window) windows.add(0f)
            if (level > windows[window]) windows[window] = level
        }
        return startUs + frames * 1_000_000L / rate
    }

    /** [PEAKS] levels scaled so the loudest is 1. */
    private fun resample(windows: List<Float>): List<Float> {
        val loudest = windows.maxOrNull()?.takeIf { it > 0f } ?: 1f
        return List(PEAKS) { i ->
            val from = i * windows.size / PEAKS
            val to = maxOf(from + 1, (i + 1) * windows.size / PEAKS)
            var level = 0f
            for (w in from until minOf(to, windows.size)) level = maxOf(level, windows[w])
            level / loudest
        }
    }

    private fun nameOf(uri: Uri): String {
        val shown = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
        return shown ?: uri.lastPathSegment.orEmpty()
    }
}
