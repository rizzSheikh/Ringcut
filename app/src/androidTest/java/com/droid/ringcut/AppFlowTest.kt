package com.droid.ringcut

import android.app.Activity.RESULT_CANCELED
import android.app.Activity.RESULT_OK
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import android.provider.Settings
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.io.File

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

    @After
    fun cleanUp() {
        val collection = Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        context.contentResolver.delete(collection, "${Media.DISPLAY_NAME} LIKE ?", arrayOf("$name%"))
        dir.deleteRecursively()
    }

    private fun waitFor(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 15_000)
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun song(asset: String = "tone.m4a"): File = File(dir, asset).apply {
        outputStream().use { out -> instrumentation.context.assets.open("audio/$asset").use { it.copyTo(out) } }
    }

    private fun pick(file: File = song(), resultCode: Int = RESULT_OK) {
        val data = Intent().setData(Uri.fromFile(file))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(ActivityResult(resultCode, data))
        tap(if (file.name == "tone.m4a") "Choose a song" else "Choose another song")
    }

    private fun openEditor() {
        pick()
        waitFor("Save")
        compose.onNodeWithText("tone ringtone").performTextReplacement(name)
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
        val command = "appops set ${context.packageName} WRITE_SETTINGS default"
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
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
        Espresso.closeSoftKeyboard()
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
}
