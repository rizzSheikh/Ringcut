package com.droid.ringcut.feature.editor.models

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNamesTest {
    @Test
    fun default_name_drops_the_extension() {
        assertEquals("My Song ringtone", defaultName("My Song.mp3", "%s ringtone"))
        assertEquals("track ringtone", defaultName("track", "%s ringtone"))
        assertEquals("a.b ringtone", defaultName("a.b.flac", "%s ringtone"))
    }

    @Test
    fun clean_name_removes_what_file_names_cannot_hold() {
        assertEquals("ab", cleanName("""a/\:*?"<>|b""", "x"))
        assertEquals("ab", cleanName("a\u0000\nb", "x"))
        assertEquals("x", cleanName(" /?* ", "x"))
        assertEquals("x", cleanName("...", "x"))
        assertEquals("hidden", cleanName("..hidden ", "x"))
        assertEquals(80, cleanName("a".repeat(300), "x").length)
    }

    @Test
    fun an_emoji_name_is_not_cut_through_a_character() {
        val name = cleanName("a" + "😀".repeat(60), "x")
        assertEquals("a" + "😀".repeat(39), name)
    }

    @Test
    fun unique_name_adds_the_first_free_number() {
        assertEquals("Song.m4a", uniqueName("Song", emptySet()))
        assertEquals("Song (2).m4a", uniqueName("Song", setOf("song.m4a", "Song (1).m4a")))
    }
}
