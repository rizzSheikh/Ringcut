package com.droid.ringcut.feature.editor.repository

import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random

class AudioCutterTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "cut-test").apply { mkdirs() }
    private val cutter = TransformerCutter(context)
    private val out = File(dir, "out.m4a")

    @After
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun cut(source: File, startMs: Long, endMs: Long, target: File = out) =
        runBlocking { cutter.cut(Uri.fromFile(source).toString(), startMs, endMs, target) {} }

    /** Duration in ms and MIME type of the first track. */
    private fun inspect(file: File): Pair<Long, String?> {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            val format = extractor.getTrackFormat(0)
            return format.getLong(MediaFormat.KEY_DURATION) / 1000 to format.getString(MediaFormat.KEY_MIME)
        } finally {
            extractor.release()
        }
    }

    private fun hash(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes())

    @Test
    fun cuts_selected_length() {
        cut(wav(dir, 60.0), 5_000, 15_000)
        val (ms, mime) = inspect(out)
        assertTrue("$ms", ms in 9_900..10_100)
        assertEquals("audio/mp4a-latm", mime)
    }

    @Test
    fun forty_seconds_within_limit() {
        cut(wav(dir, 60.0), 0, 40_000)
        val (ms, _) = inspect(out)
        assertTrue("$ms", ms in 39_900..40_100)
    }

    @Test
    fun forty_seconds_of_mp3_stays_within_limit() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        for (name in listOf("cbr.mp3", "vbr.mp3")) {
            val source = File(dir, name).apply { outputStream().use { o -> assets.open("long/$name").use { it.copyTo(o) } } }
            val target = File(dir, "$name.m4a")
            cut(source, 2_000, 42_000, target)
            val (ms, _) = inspect(target)
            assertTrue("$name: $ms", ms in 39_700..40_100)
        }
    }

    @Test
    fun progress_moves_while_cutting() {
        val seen = mutableListOf<Int>()
        runBlocking { cutter.cut(Uri.fromFile(wav(dir, 60.0)).toString(), 0, 39_000, out) { seen += it } }
        assertTrue("$seen", seen.count { it in 5..95 } >= 3)
        assertEquals("$seen", seen.sorted(), seen)
    }

    // Lengths alone cannot show that the cut starts where the waveform says it does.
    @Test
    fun cut_starts_at_the_selected_time_in_a_vbr_mp3() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val source = File(dir, "quiet-loud-quiet.mp3")
        source.outputStream().use { o -> assets.open("long/${source.name}").use { it.copyTo(o) } }
        cut(source, 39_000, 41_000)

        val result = runBlocking { MediaSongRepository(context).load(Uri.fromFile(out).toString()) {} }
        val peaks = (result as LoadResult.Loaded).song.peaks
        assertTrue("first half ${peaks.subList(0, 80).max()}", peaks.subList(0, 80).max() > 0.5f)
        assertTrue("second half ${peaks.subList(120, 200).max()}", peaks.subList(120, 200).max() < 0.1f)
    }

    @Test
    fun assets_cut() {
        assetSongs(dir).forEach {
            val target = File(dir, "${it.name}.cut.m4a")
            cut(it, 0, 2_000, target)
            val (ms, _) = inspect(target)
            assertTrue("${it.name}: $ms", ms in 1_800..2_200)
        }
    }

    @Test
    fun source_is_unchanged() {
        val source = wav(dir, 10.0)
        val before = hash(source)
        cut(source, 1_000, 5_000)
        assertArrayEquals(before, hash(source))
    }

    @Test
    fun bad_input_throws_and_leaves_no_file() {
        val noise = File(dir, "noise.mp3").apply { writeBytes(Random(1).nextBytes(10_000)) }
        val failure = runCatching { cut(noise, 0, 2_000) }
        assertTrue(failure.isFailure)
        assertFalse(out.exists())
    }

    @Test
    fun cancel_leaves_no_file() {
        val source = wav(dir, 60.0)
        var finished = false
        runBlocking {
            val job = launch {
                cutter.cut(Uri.fromFile(source).toString(), 0, 40_000, out) {}
                finished = true
            }
            delay(150)
            job.cancel()
            job.join()
        }
        assertFalse("cut finished before the cancel", finished)
        assertFalse(out.exists())
    }
}
