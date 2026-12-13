package com.droid.ringcut.feature.editor.models

/** [peaks] are loudness levels, 0..1, evenly spread over the song. */
data class Song(val uri: String, val name: String, val durationMs: Long, val peaks: List<Float>)
