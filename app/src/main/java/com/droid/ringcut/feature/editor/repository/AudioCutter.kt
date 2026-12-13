package com.droid.ringcut.feature.editor.repository

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface AudioCutter {
    /** Writes the part of [uri] to [out] as M4A. Throws on failure; no file is left behind. */
    suspend fun cut(uri: String, startMs: Long, endMs: Long, out: File, onProgress: (Int) -> Unit)
}

@OptIn(UnstableApi::class)
class TransformerCutter(private val context: Context) : AudioCutter {

    // Transformer must be built, started, polled and cancelled on one thread.
    override suspend fun cut(uri: String, startMs: Long, endMs: Long, out: File, onProgress: (Int) -> Unit) =
        withContext(Dispatchers.Main) {
            val transformer = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC).build()
            val clip = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(startMs)
                .setEndPositionMs(endMs)
                .build()
            val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build())
                .setRemoveVideo(true)
                .build()
            try {
                coroutineScope {
                    val poller = launch {
                        val progress = ProgressHolder()
                        while (true) {
                            delay(200)
                            if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress(progress.progress)
                            }
                        }
                    }
                    transformer.export(item, out.path)
                    poller.cancel()
                }
            } catch (t: Throwable) {
                transformer.cancel()
                out.delete()
                throw t
            }
        }

    private suspend fun Transformer.export(item: EditedMediaItem, path: String) =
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
