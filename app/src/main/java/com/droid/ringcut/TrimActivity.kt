package com.droid.ringcut

import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.navigation.RingCutNavHost

/** The app as a pop-up over the home screen, for the widget and the "Trim music" shortcut. */
class TrimActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setLayout(MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.85).toInt())
        // A stray tap must not throw away the trim.
        setFinishOnTouchOutside(false)
        setContent {
            RingCutTheme {
                RingCutNavHost(pickSong = true)
            }
        }
    }
}
