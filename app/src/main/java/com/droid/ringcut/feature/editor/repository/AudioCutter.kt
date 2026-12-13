package com.droid.ringcut.feature.editor.repository

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExoPlayerAssetLoader
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

// Encoders and MP3 seeking add up to a few tenths of a second, and a saved clip must stay within 40.1 s.
private const val MAX_CLIP_MS = 39_900L
private const val MAX_OUTPUT_MS = 40_100L

/** Where to end a second cut after the first came out [overMs] too long; at least 1 s after [startMs]. */
internal fun shorterEnd(startMs: Long, endMs: Long, overMs: Long): Long = maxOf(startMs + 1_000, endMs - overMs - 200)

interface AudioCutter {
    /** Writes the part of [uri] to [out] as M4A. Throws on failure; no file is left behind. */
    suspend fun cut(uri: String, startMs: Long, endMs: Long, out: File, onProgress: (Int) -> Unit)
}

@OptIn(UnstableApi::class)
class TransformerCutter(private val context: Context) : AudioCutter {

    override suspend fun cut(uri: String, startMs: Long, endMs: Long, out: File, onProgress: (Int) -> Unit) {
        val end = minOf(endMs, startMs + MAX_CLIP_MS)
        export(uri, startMs, end, out, onProgress)
        try {
            val over = withContext(Dispatchers.IO) { durationMs(out) } - MAX_OUTPUT_MS
            // Rare: the estimate of where an MP3 without a seek table ends was far off. Cut shorter.
            // The bar stays where it is: a second pass must not start it over.
            if (over > 0) export(uri, startMs, shorterEnd(startMs, end, over), out) {}
        } catch (t: Throwable) {
            out.delete()
            throw t
        }
    }

    private fun durationMs(file: File): Long {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            return extractor.getTrackFormat(0).getLong(MediaFormat.KEY_DURATION) / 1000
        } finally {
            extractor.release()
        }
    }

    private fun isAac(uri: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, Uri.parse(uri), null)
            (0 until extractor.trackCount).any {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME) == MimeTypes.AUDIO_AAC
            }
        } catch (e: IOException) {
            false // The export reports what is wrong with the file.
        } finally {
            extractor.release()
        }
    }

    // Transformer must be built, started, polled and cancelled on one thread.
    private suspend fun export(uri: String, startMs: Long, endMs: Long, out: File, onProgress: (Int) -> Unit) =
        withContext(Dispatchers.Main) {
            val assets = ExoPlayerAssetLoader.Factory(
                context,
                DefaultDecoderFactory.Builder(context).build(),
                Clock.DEFAULT,
                songSources(context),
            )
            val transformer = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setAssetLoaderFactory(assets)
                .build()
            val clip = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(startMs)
                .setEndPositionMs(endMs)
                .build()
            // Media3's own progress stays at 0 for these cuts, so count the audio going to the encoder.
            // Not for AAC: it is copied without re-encoding, and an audio processor would end that.
            val counter = if (withContext(Dispatchers.IO) { isAac(uri) }) null else ProgressCounter(endMs - startMs)
            val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build())
                .setRemoveVideo(true)
                .apply { if (counter != null) setEffects(Effects(listOf(TeeAudioProcessor(counter)), emptyList())) }
                .build()
            try {
                coroutineScope {
                    val poller = launch {
                        val progress = ProgressHolder()
                        while (true) {
                            delay(200)
                            if (counter != null) {
                                onProgress(counter.percent)
                            } else if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress(progress.progress)
                            }
                        }
                    }
                    transformer.run(item, out.path)
                    poller.cancel()
                }
            } catch (t: Throwable) {
                transformer.cancel()
                out.delete()
                throw t
            }
        }

    private suspend fun Transformer.run(item: EditedMediaItem, path: String) =
        suspendCancellableCoroutine { continuation ->
            addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) =
                    continuation.resume(Unit)

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) =
                    continuation.resumeWithException(exportException)
            })
            start(item, path)
        }
}

/** How far a cut of [clipMs] has got, from the decoded audio passing through. */
@OptIn(UnstableApi::class)
private class ProgressCounter(private val clipMs: Long) : TeeAudioProcessor.AudioBufferSink {
    @Volatile
    var percent = 0
        private set

    private var bytes = 0L
    private var bytesPerSecond = 0L

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        bytesPerSecond = sampleRateHz.toLong() * Util.getPcmFrameSize(encoding, channelCount)
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        bytes += buffer.remaining()
        val total = bytesPerSecond * clipMs / 1000
        if (total > 0) percent = minOf(99, bytes * 100 / total).toInt()
    }
}
