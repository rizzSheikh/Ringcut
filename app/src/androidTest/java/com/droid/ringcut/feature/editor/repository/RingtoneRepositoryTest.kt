package com.droid.ringcut.feature.editor.repository

import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

@SdkSuppress(minSdkVersion = 30) // queries pending rows
class RingtoneRepositoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val dir = File(context.cacheDir, "ringtone-test").apply { mkdirs() }
    private val repository = MediaStoreRingtoneRepository(context)
    private val name = "rc-test-${System.nanoTime()}"
    private val collection = Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private var previousRingtone: Uri? = null

    @Before
    fun allowSettings() {
        val command = "appops set ${context.packageName} WRITE_SETTINGS allow"
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
        previousRingtone = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
    }

    @After
    fun restore() {
        RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, previousRingtone)
        rows().forEach { resolver.delete(it, null, null) }
        dir.deleteRecursively()
    }

    /** This test's rows, pending ones included. */
    private fun rows(): List<Uri> {
        val args = Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE) }
        return resolver.query(collection, arrayOf(Media._ID, Media.DISPLAY_NAME), args, null)!!.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    if (cursor.getString(1).startsWith(name)) add(Uri.withAppendedPath(collection, cursor.getString(0)))
                }
            }
        }
    }

    private fun tone() = assetSongs(dir).first { it.name.endsWith(".m4a") }
    private fun save(source: File) = runBlocking { repository.save(source, name) }
    private fun bytes(uri: String) = resolver.openInputStream(Uri.parse(uri))!!.use { it.readBytes() }

    @Test
    fun saves_to_ringtones_and_reads_back() {
        val source = tone()
        val saved = save(source)

        assertEquals("$name.m4a", saved.fileName)
        assertTrue("${saved.durationMs}", saved.durationMs in 3_800..4_200)
        assertArrayEquals(source.readBytes(), bytes(saved.uri))
        val columns = arrayOf(Media.RELATIVE_PATH, Media.IS_RINGTONE, Media.IS_PENDING)
        resolver.query(Uri.parse(saved.uri), columns, null, null)!!.use {
            assertTrue(it.moveToFirst())
            assertEquals("Ringtones/", it.getString(0))
            assertEquals(1, it.getInt(1))
            assertEquals(0, it.getInt(2))
        }
    }

    @Test
    fun second_save_gets_suffix() {
        val first = save(tone())
        val before = bytes(first.uri)
        val second = save(tone())

        assertEquals("$name (1).m4a", second.fileName)
        assertArrayEquals(before, bytes(first.uri))
    }

    @Test
    fun the_same_name_can_be_saved_many_times() {
        val source = tone()
        val names = (1..36).map { save(source).fileName }
        assertEquals(36, names.distinct().size)
    }

    @Test
    fun rejects_too_long_and_leaves_no_row() {
        val long = wav(dir, 41.0)

        assertTrue(runCatching { save(long) }.isFailure)
        assertEquals(emptyList<Uri>(), rows())
    }

    @Test
    fun rejects_empty_and_leaves_no_row() {
        val empty = File(dir, "empty.m4a").apply { createNewFile() }

        assertTrue(runCatching { save(empty) }.isFailure)
        assertEquals(emptyList<Uri>(), rows())
    }

    @Test
    fun cancel_leaves_nothing() {
        // Big enough that the copy is still running when it is cancelled.
        val big = File(dir, "big.m4a")
        RandomAccessFile(big, "rw").use { it.setLength(300L * 1024 * 1024) }
        var finished = false
        var rowsWhileCopying = 0
        runBlocking {
            val job = launch {
                repository.save(big, name)
                finished = true
            }
            delay(300)
            rowsWhileCopying = rows().size
            job.cancel()
            job.join()
        }
        assertFalse(finished)
        assertEquals("the copy had not started", 1, rowsWhileCopying)
        assertEquals(emptyList<Uri>(), rows())
    }

    @Test
    fun sets_default_ringtone() {
        val saved = save(tone())

        assertTrue(repository.canSetRingtone())
        assertTrue(runBlocking { repository.setRingtone(saved.uri) })
        val now = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
        assertEquals(Uri.parse(saved.uri).lastPathSegment, now?.lastPathSegment)
    }

    @Test
    fun setting_a_missing_ringtone_fails_without_crashing() {
        assertFalse(runBlocking { repository.setRingtone("content://nowhere/1") })
    }
}
