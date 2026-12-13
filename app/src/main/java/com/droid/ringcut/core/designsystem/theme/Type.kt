package com.droid.ringcut.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.droid.ringcut.R

// Retro record-sleeve lettering (SIL OFL, see assets/licenses). It has one weight only.
private val Righteous = FontFamily(Font(R.font.righteous))

private fun TextStyle.music() = copy(fontFamily = Righteous, fontWeight = FontWeight.Normal)

val Typography = Typography().run {
    copy(
        displayLarge = displayLarge.music(),
        displayMedium = displayMedium.music(),
        displaySmall = displaySmall.music(),
        headlineLarge = headlineLarge.music(),
        headlineMedium = headlineMedium.music(),
        headlineSmall = headlineSmall.music(),
        bodyLarge = bodyLarge.music(),
        bodyMedium = bodyMedium.music(),
        bodySmall = bodySmall.music(),
        titleLarge = titleLarge.music(),
        titleMedium = titleMedium.music(),
        titleSmall = titleSmall.music(),
        labelLarge = labelLarge.music(),
        labelMedium = labelMedium.music(),
        labelSmall = labelSmall.music(),
    )
}
