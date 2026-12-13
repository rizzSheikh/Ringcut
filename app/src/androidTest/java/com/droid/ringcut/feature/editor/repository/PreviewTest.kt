package com.droid.ringcut.feature.editor.repository

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PreviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "preview-test").apply { mkdirs() }
    private val preview = ExoPreview(context)

    @After
    fun cleanUp() {
        runBlocking(Dispatchers.Main) { preview.release() }
        dir.deleteRecursively()
    }

    private fun onMain(block: suspend () -> Unit) = runBlocking { withContext(Dispatchers.Main) { block() } }

    private fun uri() = Uri.fromFile(wav(dir, 10.0)).toString()

    @Test
    fun play_reports_playing_and_ends_at_selection_end() {
        val uri = uri()
        onMain {
            preview.play(uri, 2_000, 3_000)
            assertTrue(preview.isPlaying.value)
            delay(500)
            val position = preview.positionMs()
            assertTrue("$position", position in 2_000..3_000)
            withTimeout(3_000) { preview.isPlaying.first { !it } }
        }
    }

    @Test
    fun stop_reports_not_playing() {
        val uri = uri()
        onMain {
            preview.play(uri, 0, 5_000)
            preview.stop()
            assertFalse(preview.isPlaying.value)
        }
    }

    @Test
    fun bad_uri_does_not_crash_and_is_not_playing() {
        onMain {
            preview.play("file:///nothing/here.mp3", 0, 1_000)
            withTimeout(3_000) { preview.isPlaying.first { !it } }
        }
    }
}
