package com.droid.ringcut.core.format

/** `1:02.0` */
fun formatTime(ms: Long): String = "${formatLength(ms)}.${ms % 1000 / 100}"

/** `3:45` */
fun formatLength(ms: Long): String {
    val seconds = ms / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
