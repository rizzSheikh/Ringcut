package com.droid.ringcut.feature.editor.repository

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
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
private const val STRIDE = 4

/**
 * MP3 frames given to the decoder at once. Each call to it costs milliseconds, and MP3 frames mark
 * their own boundaries, so a decoder can split them again. Other formats go one at a time.
 */
private const val MP3_BATCH = 8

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
            val format = extractor.getTrackFormat(track)
            val batch = if (format.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_MPEG) MP3_BATCH else 1
            var decoded = decode(extractor, format, batch, onProgress, job)
            if (batch > 1 && decoded.audioUs < decoded.lastSampleUs * 9 / 10) {
                // This decoder dropped frames from the batches.
                extractor.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                decoded = decode(extractor, format, 1, onProgress, job)
            }
            val (windows, endUs) = decoded
            if (endUs == 0L) return LoadResult.Empty
            return LoadResult.Loaded(Song(uri.toString(), nameOf(uri), endUs / 1000, resample(windows)))
        } finally {
            extractor.release()
        }
    }

    /** The peak of every [WINDOW_US] of audio, where it ends, and how much came out against what went in. */
    private data class Decoded(val windows: List<Float>, val endUs: Long, val audioUs: Long, val lastSampleUs: Long)

    private fun decode(
        extractor: MediaExtractor,
        format: MediaFormat,
        batch: Int,
        onProgress: (Int) -> Unit,
        job: CoroutineContext,
    ): Decoded {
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
            var audioUs = 0L
            var lastSampleUs = 0L
            while (true) {
                job.ensureActive()
                // Fill every free input first: waiting for output after each one makes decoding crawl.
                while (!inputDone) {
                    val input = codec.dequeueInputBuffer(0)
                    if (input < 0) break
                    idle = 0
                    val target = codec.getInputBuffer(input)!!
                    var size = extractor.readSampleData(target, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                        break
                    }
                    val timeUs = extractor.sampleTime
                    lastSampleUs = timeUs
                    extractor.advance()
                    var count = 1
                    // sampleSize needs API 28.
                    while (Build.VERSION.SDK_INT >= 28 && count < batch &&
                        extractor.sampleSize in 1..(target.capacity() - size).toLong()
                    ) {
                        size += extractor.readSampleData(target, size)
                        lastSampleUs = extractor.sampleTime
                        extractor.advance()
                        count++
                    }
                    codec.queueInputBuffer(input, 0, size, timeUs, 0)
                }
                val output = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    pcm = codec.outputFormat
                } else if (output >= 0) {
                    idle = 0
                    if (info.size > 0) {
                        val buffer = codec.getOutputBuffer(output)!!
                        buffer.position(info.offset).limit(info.offset + info.size)
                        val lengthUs = addPeaks(windows, buffer, pcm, info.presentationTimeUs)
                        audioUs += lengthUs
                        endUs = maxOf(endUs, info.presentationTimeUs + lengthUs)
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
            return Decoded(windows, endUs, audioUs, lastSampleUs)
        } finally {
            codec.release()
        }
    }

    /** Adds the buffer's loudest samples to their windows and returns the buffer's length. */
    private fun addPeaks(windows: ArrayList<Float>, buffer: ByteBuffer, format: MediaFormat, startUs: Long): Long {
        val rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            format.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }
        val data = buffer.slice().order(ByteOrder.nativeOrder())
        // Copied out in one go: reading a buffer sample by sample is many times slower.
        val shorts: ShortArray?
        val floats: FloatArray?
        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val view = data.asFloatBuffer()
            floats = FloatArray(view.remaining()).also { view.get(it) }
            shorts = null
        } else {
            check(encoding == AudioFormat.ENCODING_PCM_16BIT) { "PCM encoding $encoding" }
            val view = data.asShortBuffer()
            shorts = ShortArray(view.remaining()).also { view.get(it) }
            floats = null
        }
        val frames = (shorts?.size ?: floats!!.size) / channels
        var frame = 0
        while (frame < frames) {
            val timeUs = startUs + frame * 1_000_000L / rate
            val window = (timeUs / WINDOW_US).toInt().coerceAtLeast(0)
            val left = ((window + 1) * WINDOW_US - timeUs) * rate / 1_000_000
            val end = minOf(frames.toLong(), frame + left.coerceAtLeast(1)).toInt()
            while (windows.size <= window) windows.add(0f)
            var level = windows[window]
            // Every [STRIDE]th frame is enough to draw a waveform.
            for (first in frame * channels until end * channels step channels * STRIDE) {
                for (i in first until first + channels) {
                    val value = abs(if (shorts != null) shorts[i] / 32768f else floats!![i])
                    if (value > level) level = value
                }
            }
            windows[window] = level
            frame = end
        }
        return frames * 1_000_000L / rate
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
