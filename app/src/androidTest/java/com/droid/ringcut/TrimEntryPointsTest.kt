package com.droid.ringcut

import android.app.Activity.RESULT_OK
import android.app.Instrumentation.ActivityResult
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.ShortcutManager
import android.net.Uri
import android.os.Process
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.droid.ringcut.feature.editor.repository.wav
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource

/** The widget and the "Trim music" shortcut. */
@OptIn(ExperimentalTestApi::class)
class TrimEntryPointsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule(order = 0)
    val intents = IntentsRule()

    // The picker opens as the pop-up starts, so the answer must be ready before that.
    @get:Rule(order = 1)
    val picker = object : ExternalResource() {
        override fun before() {
            val data = Intent().setData(Uri.fromFile(wav(context.cacheDir, 5.0)))
            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(ActivityResult(RESULT_OK, data))
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<TrimActivity>()

    @Test
    fun popup_goes_straight_to_the_picker_then_the_editor() {
        compose.waitUntilAtLeastOneExists(hasText("Save"), 15_000)
    }

    @Test
    @SdkSuppress(minSdkVersion = 25)
    fun long_press_menu_offers_trim_music() {
        val shortcut = context.getSystemService(ShortcutManager::class.java).manifestShortcuts.single()
        assertEquals("Trim music", shortcut.shortLabel.toString())
    }

    @Test
    fun widget_is_offered_and_its_layout_inflates() {
        val provider = AppWidgetManager.getInstance(context)
            .getInstalledProvidersForProfile(Process.myUserHandle())
            .single { it.provider.packageName == context.packageName }
        assertEquals(TrimWidget::class.java.name, provider.provider.className)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view = RemoteViews(context.packageName, R.layout.widget_trim).apply(context, FrameLayout(context))
            assertTrue(view.findViewById<android.view.View>(R.id.widget_trim) != null)
        }
    }
}
