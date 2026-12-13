package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.core.format.formatTime
import kotlin.math.roundToInt

/** What TalkBack focuses and adjusts. Touch is handled by [Waveform], which draws the handle. */
@Composable
internal fun WaveformHandle(label: String, valueMs: Long, durationMs: Long, leftPx: Float, onChange: (Long) -> Unit) {
    Spacer(
        Modifier
            .offset { IntOffset(leftPx.roundToInt(), 0) }
            .width(48.dp)
            .fillMaxHeight()
            .semantics {
                contentDescription = label
                stateDescription = formatTime(valueMs)
                progressBarRangeInfo = ProgressBarRangeInfo(valueMs.toFloat(), 0f..durationMs.toFloat())
                setProgress {
                    onChange(snapToStep(it))
                    true
                }
            },
    )
}

@Preview
@Composable
private fun WaveformHandlePreview() {
    RingCutTheme { WaveformHandle("Start handle", 62_000, 225_000, 0f, onChange = {}) }
}
