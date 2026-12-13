package com.droid.ringcut.feature.editor.models

private const val MAX_NAME = 80
private const val FORBIDDEN = "\\/:*?\"<>|"

/** The song's name without extension, put into [pattern] ("%s ringtone"). */
fun defaultName(songFileName: String, pattern: String): String = pattern.format(songFileName.substringBeforeLast('.'))

/** [input] as a safe file name without extension, or [fallback] if nothing is left. */
fun cleanName(input: String, fallback: String): String {
    val kept = input.filterNot { it in FORBIDDEN || it.isISOControl() }
        .trimStart { it == '.' || it.isWhitespace() }
        .take(MAX_NAME)
    // take() may split a surrogate pair.
    val whole = if (kept.lastOrNull()?.isHighSurrogate() == true) kept.dropLast(1) else kept
    return whole.trim().ifEmpty { fallback }
}

/** `base.m4a`, or `base (n).m4a` with the first n not in [taken], ignoring case. */
fun uniqueName(base: String, taken: Set<String>): String {
    val used = taken.mapTo(HashSet()) { it.lowercase() }
    return generateSequence(0) { it + 1 }
        .map { if (it == 0) "$base.m4a" else "$base ($it).m4a" }
        .first { it.lowercase() !in used }
}
