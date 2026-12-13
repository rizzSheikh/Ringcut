package com.droid.ringcut.feature.editor.repository

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SongRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "songs-test").apply { mkdirs() }
    private val repository = MediaSongRepository(context)

    @After
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun load(file: File) = runBlocking { repository.load(Uri.fromFile(file).toString()) {} }
    private fun file(name: String, bytes: ByteArray) = File(dir, name).apply { writeBytes(bytes) }

    @Test
    fun wav_has_duration_and_peaks() {
        val source = wav(dir, 3.0)
        val song = (load(source) as LoadResult.Loaded).song

        assertTrue("${song.durationMs}", song.durationMs in 2_900..3_100)
        assertEquals(source.name, song.name)
        assertEquals(200, song.peaks.size)
        assertTrue(song.peaks.all { it in 0f..1f })
        assertTrue(song.peaks.max() > 0.5f)
    }

    @Test
    fun formats_from_assets_load() {
        val songs = assetSongs(dir)
        assertTrue(songs.size >= 4)
        songs.forEach {
            val result = load(it)
            assertTrue("${it.name}: $result", result is LoadResult.Loaded)
            val ms = (result as LoadResult.Loaded).song.durationMs
            assertTrue("${it.name}: $ms", ms in 3_800..4_200)
        }
    }

    @Test
    fun wav_of_other_bit_depths_loads() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val failed = listOf("U8.wav", "S24LE.wav", "S32LE.wav").mapNotNull { name ->
            val source = File(dir, name).apply { outputStream().use { o -> assets.open("wav/$name").use { it.copyTo(o) } } }
            val result = load(source)
            val song = (result as? LoadResult.Loaded)?.song
            if (song != null && song.durationMs in 2_900..3_100 && song.peaks.max() > 0.5f) null else "$name: $result"
        }
        assertEquals(emptyList<String>(), failed)
    }

    // They cannot be sought in exactly, so a cut would fail or take the wrong part.
    @Test
    fun raw_aac_and_amr_are_refused() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        fun asset(name: String) = assets.open("long/$name").use { it.readBytes() }
        val aac = asset("quiet-loud-quiet.aac")
        // An ID3 tag of 3 bytes in front, as some taggers write.
        val tagged = "ID3".toByteArray() + byteArrayOf(4, 0, 0, 0, 0, 0, 3, 0, 0, 0) + aac

        assertEquals(LoadResult.CantOpen, load(file("song.aac", aac)))
        assertEquals(LoadResult.CantOpen, load(file("tagged.aac", tagged)))
        assertEquals(LoadResult.CantOpen, load(file("song.amr", asset("header-only.amr"))))
    }

    @Test
    fun garbage_cannot_be_opened() {
        assertEquals(LoadResult.CantOpen, load(file("noise.mp3", Random(1).nextBytes(10_000))))
    }

    @Test
    fun empty_file_is_reported_as_empty() {
        assertEquals(LoadResult.Empty, load(file("empty.mp3", ByteArray(0))))
    }

    @Test
    fun wav_without_samples_is_reported_as_empty() {
        assertEquals(LoadResult.Empty, load(wav(dir, 0.0)))
    }

    @Test
    fun missing_uri_cannot_be_opened() {
        assertEquals(LoadResult.CantOpen, load(File(dir, "gone.mp3")))
    }

    @Test
    fun under_one_second_still_loads() {
        val song = (load(wav(dir, 0.5)) as LoadResult.Loaded).song
        assertTrue("${song.durationMs}", song.durationMs in 400..600)
    }

    @Test
    fun cancel_stops_loading() {
        val source = wav(dir, 60.0)
        var last = 0
        var returned = false
        runBlocking {
            launch {
                repository.load(Uri.fromFile(source).toString()) {
                    last = it
                    cancel()
                }
                returned = true
            }.join()
        }
        assertFalse(returned)
        assertTrue("$last", last < 100)
    }
}
