package com.droid.ringcut

import android.Manifest
import android.app.Activity.RESULT_CANCELED
import android.app.Activity.RESULT_OK
import android.app.Instrumentation.ActivityResult
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.media.RingtoneManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import android.provider.Settings
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.platform.app.InstrumentationRegistry
import com.droid.ringcut.feature.editor.repository.wav
import java.io.File
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class AppFlowTest {
    @get:Rule(order = 0)
    val intents = IntentsRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(context.cacheDir, "flow-test").apply { mkdirs() }
    private val name = "rc-flow-${System.nanoTime()}"

    private val collection = Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private var previousRingtone: Uri? = null

    @Before
    fun rememberRingtone() {
        previousRingtone = ringtone()
        // Otherwise the system dialog covers the app at the first save.
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun cleanUp() {
        if (ringtone() != previousRingtone) {
            allowSettings("allow")
            RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, previousRingtone)
        }
        context.contentResolver.delete(collection, "${Media.DISPLAY_NAME} LIKE ?", arrayOf("$name%"))
        dir.deleteRecursively()
        notifications.cancelAll()
    }

    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    private fun ringtone() = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)

    private fun allowSettings(mode: String) {
        val command = "appops set ${context.packageName} WRITE_SETTINGS $mode"
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
    }

    /** Id and length of this test's saved file. */
    private fun savedFiles(): List<Pair<String, Long>> = context.contentResolver.query(
        collection, arrayOf(Media._ID, Media.DURATION), "${Media.DISPLAY_NAME} LIKE ?", arrayOf("$name%"), null,
    )!!.use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getLong(1)) } }

    private fun waitFor(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 15_000)
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun song(asset: String = "tone.m4a"): File = File(dir, asset).apply {
        outputStream().use { out -> instrumentation.context.assets.open("audio/$asset").use { it.copyTo(out) } }
    }

    private fun pick(file: File = song(), resultCode: Int = RESULT_OK, button: String = "Choose a song") {
        val data = Intent().setData(Uri.fromFile(file))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(ActivityResult(resultCode, data))
        tap(button)
    }

    private fun openEditor() {
        pick()
        waitFor("Save")
        compose.onNodeWithText("tone ringtone").performTextReplacement(name)
        hideKeyboard()
    }

    // The keyboard slides the buttons while it animates, so a tap can miss them.
    private fun hideKeyboard() {
        Espresso.closeSoftKeyboard()
        compose.waitForIdle()
    }

    @Test
    fun home_pick_editor_save_result_makeAnother_returns_home() {
        openEditor()
        tap("Save")
        waitFor("Ringtone saved")
        tap("Make another")
        waitFor("Make your own ringtone")
    }

    @Test
    fun setAsRingtone_dialog_NotNow_shows_not_set() {
        // A fresh install has no "Modify system settings" grant unless another test gave it.
        allowSettings("default")
        check(!Settings.System.canWrite(context))

        openEditor()
        tap("Set as ringtone")
        waitFor("Allow ringtone change")
        tap("Not now")
        waitFor("Saved, not set yet")
    }

    @Test
    fun back_from_editor_and_result_goes_home() {
        openEditor()
        Espresso.pressBack()
        waitFor("Make your own ringtone")

        openEditor()
        tap("Save")
        waitFor("Ringtone saved")
        Espresso.pressBack()
        waitFor("Make your own ringtone")

        openEditor()
        tap("Save")
        waitFor("Ringtone saved")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Make your own ringtone")
    }

    @Test
    fun save_posts_a_completed_notification_that_opens_the_app() {
        openEditor()
        tap("Save")
        waitFor("Ringtone saved")
        compose.waitUntil(5_000) {
            notifications.activeNotifications.any {
                it.notification.extras.getString(Notification.EXTRA_TITLE) == "Ringtone saved" &&
                    it.notification.contentIntent != null
            }
        }
    }

    @Test
    fun cancelled_picker_stays_home() {
        pick(resultCode = RESULT_CANCELED)
        waitFor("Make your own ringtone")
    }

    @Test
    fun recreation_keeps_screen_and_edits() {
        openEditor()
        compose.activityRule.scenario.recreate()
        waitFor(name)
    }

    @Test
    fun pick_trim_save_creates_file_and_shows_result() {
        openEditor()
        repeat(5) { compose.onNodeWithContentDescription("End earlier").performScrollTo().performClick() }
        tap("Save")
        waitFor("Ringtone saved")

        val (_, durationMs) = savedFiles().single()
        assertTrue("$durationMs", durationMs in 3_200..3_800)
    }

    @Test
    fun pick_trim_setAsRingtone_changes_default_ringtone() {
        allowSettings("allow")
        openEditor()
        tap("Set as ringtone")
        waitFor("Ringtone set")

        assertEquals(savedFiles().single().first, ringtone()?.lastPathSegment)
    }

    @Test
    fun refused_permission_shows_not_set_and_keeps_file() {
        allowSettings("default")
        intending(hasAction(Settings.ACTION_MANAGE_WRITE_SETTINGS)).respondWith(ActivityResult(RESULT_CANCELED, null))
        openEditor()
        tap("Set as ringtone")
        waitFor("Allow ringtone change")
        tap("Open settings")
        waitFor("Saved, not set yet")

        assertEquals(1, savedFiles().size)
        assertEquals(previousRingtone, ringtone())
    }

    @Test
    fun corrupt_file_shows_cant_open_then_another_song_works() {
        pick(File(dir, "noise.mp3").apply { writeBytes(Random(1).nextBytes(10_000)) })
        waitFor("Can’t open this file")
        pick(song(), button = "Choose another song")
        waitFor("Save")

        // Leaving the good song must not bring the old error back.
        Espresso.pressBack()
        waitFor("Make your own ringtone")
    }

    @Test
    fun short_file_shows_too_short() {
        pick(wav(dir, 0.5))
        waitFor("This song is shorter than 1 second.")
    }

    @Test
    fun recreate_while_saving_still_finishes() {
        // Long enough that the export is still running when the activity is recreated.
        pick(wav(dir, 60.0))
        waitFor("Save")
        compose.onNode(hasSetTextAction()).performTextReplacement(name)
        hideKeyboard()
        tap("Save")
        compose.activityRule.scenario.recreate()
        waitFor("Ringtone saved")

        assertEquals(1, savedFiles().size)
    }
}
