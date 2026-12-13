package com.droid.ringcut

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.navigation.RingCutNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RingCutTheme {
                RingCutNavHost()
            }
        }
    }
}
