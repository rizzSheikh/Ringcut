package com.droid.ringcut.feature.editor.repository

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mp3.Mp3Extractor

/** How preview and cutting read a song. */
@OptIn(UnstableApi::class)
internal fun songSources(context: Context) = DefaultMediaSourceFactory(context, ExactMp3Seeking)

/**
 * An MP3 without a seek table is normally sought by a bitrate estimate, which in a variable bitrate
 * file can start seconds from the selected time. Media3 only indexes the frames instead when it does
 * not know the file's length, so the MP3 extractor is not told it.
 */
@OptIn(UnstableApi::class)
private object ExactMp3Seeking : ExtractorsFactory {
    private val defaults = DefaultExtractorsFactory().setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING)

    override fun createExtractors(): Array<Extractor> = exact(defaults.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        exact(defaults.createExtractors(uri, responseHeaders))

    private fun exact(extractors: Array<Extractor>): Array<Extractor> =
        Array(extractors.size) { i -> extractors[i].let { if (it is Mp3Extractor) NoLength(it) else it } }

    private class NoLength(private val mp3: Extractor) : Extractor by mp3 {
        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            val unsized = object : ForwardingExtractorInput(input) {
                override fun getLength() = C.LENGTH_UNSET.toLong()
            }
            return mp3.read(unsized, seekPosition)
        }
    }
}
