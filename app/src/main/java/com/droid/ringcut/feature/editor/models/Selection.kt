package com.droid.ringcut.feature.editor.models

private const val MIN_MS = 1_000L
private const val MAX_MS = 40_000L
private const val STEP_MS = 100L

/** A part of a song, 1 to 40 s long, on 0.1 s steps. */
data class Selection(val startMs: Long, val endMs: Long, val durationMs: Long) {
    val lengthMs get() = endMs - startMs

    private val lastStep get() = durationMs / STEP_MS * STEP_MS

    fun withStart(ms: Long): Selection {
        val start = ms.coerceIn(0, lastStep - MIN_MS)
        return copy(startMs = start, endMs = endMs.coerceIn(start + MIN_MS, minOf(start + MAX_MS, lastStep)))
    }

    fun withEnd(ms: Long): Selection {
        val end = ms.coerceIn(MIN_MS, lastStep)
        return copy(startMs = startMs.coerceIn(maxOf(0, end - MAX_MS), end - MIN_MS), endMs = end)
    }

    companion object {
        /** The first 30 s, or the whole song; null if the song is under 1 s. */
        fun default(durationMs: Long): Selection? =
            if (durationMs < MIN_MS) null else Selection(0, minOf(30_000, durationMs / STEP_MS * STEP_MS), durationMs)
    }
}
