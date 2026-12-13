package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import kotlin.math.abs
import kotlin.math.roundToLong

private val INSET = 12.dp

internal fun snapToStep(ms: Float): Long = (ms / 100f).roundToLong() * 100

/** Peaks with the selection and its two handles. A drag moves the handle nearest to where it began. */
@Composable
internal fun Waveform(
    peaks: List<Float>,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    playheadMs: Long?,
    onStartChange: (Long) -> Unit,
    onEndChange: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.waveform)
    val start by rememberUpdatedState(startMs)
    val end by rememberUpdatedState(endMs)
    val startChange by rememberUpdatedState(onStartChange)
    val endChange by rememberUpdatedState(onEndChange)
    BoxWithConstraints(Modifier.fillMaxWidth().height(132.dp)) {
        val density = LocalDensity.current
        val inset = with(density) { INSET.toPx() }
        val span = constraints.maxWidth - 2 * inset
        fun x(ms: Long) = inset + span * ms / durationMs

        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(durationMs, span) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downMs = (down.position.x - inset) / span * durationMs
                        val movesStart = abs(downMs - start) <= abs(downMs - end)
                        var ms = (if (movesStart) start else end).toFloat()
                        fun move(px: Float) {
                            ms = (ms + px / span * durationMs).coerceIn(0f, durationMs.toFloat())
                            (if (movesStart) startChange else endChange)(snapToStep(ms))
                        }
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                            change.consume()
                            move(over)
                        } ?: return@awaitEachGesture
                        horizontalDrag(drag.id) {
                            move(it.positionChange().x)
                            it.consume()
                        }
                    }
                },
        ) {
            val trackHeight = size.height - 12.dp.toPx()
            val middle = trackHeight / 2
            drawRoundRect(colors.surfaceContainer, size = Size(size.width, trackHeight), cornerRadius = CornerRadius(12.dp.toPx()))
            val startX = x(startMs)
            val endX = x(endMs)
            drawRect(colors.primaryContainer, Offset(startX, 4.dp.toPx()), Size(endX - startX, trackHeight - 8.dp.toPx()))
            if (peaks.isNotEmpty()) {
                // As many bars as fit at 4 dp wide with 3 dp gaps.
                val bars = (span / 7.dp.toPx()).toInt().coerceIn(1, peaks.size)
                val step = span / bars
                repeat(bars) { bar ->
                    val from = bar * peaks.size / bars
                    val to = maxOf(from + 1, (bar + 1) * peaks.size / bars)
                    val peak = peaks.subList(from, to).max()
                    val height = maxOf(4.dp.toPx(), peak * (trackHeight - 24.dp.toPx()))
                    val barX = inset + bar * step
                    drawRoundRect(
                        color = if (barX + step / 2 in startX..endX) colors.primary else colors.outlineVariant,
                        topLeft = Offset(barX + step / 2 - 2.dp.toPx(), middle - height / 2),
                        size = Size(4.dp.toPx(), height),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
            if (playheadMs != null) {
                drawLine(colors.onSurface, Offset(x(playheadMs), 4.dp.toPx()), Offset(x(playheadMs), trackHeight - 4.dp.toPx()), 2.dp.toPx())
            }
            listOf(startX, endX).forEach {
                drawLine(colors.primary, Offset(it, 0f), Offset(it, trackHeight), 4.dp.toPx())
                drawCircle(colors.primary, 12.dp.toPx(), Offset(it, trackHeight))
            }
        }
        val half = with(density) { 24.dp.toPx() }
        WaveformHandle(stringResource(R.string.start_handle), startMs, durationMs, x(startMs) - half, onStartChange)
        WaveformHandle(stringResource(R.string.end_handle), endMs, durationMs, x(endMs) - half, onEndChange)
    }
}

@Preview(showBackground = true)
@Composable
private fun WaveformPreview() {
    RingCutTheme { Waveform(List(60) { (it % 7) / 7f }, 225_000, 62_000, 92_000, null, {}, {}) }
}
