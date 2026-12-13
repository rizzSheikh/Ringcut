package com.droid.ringcut.feature.editor.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionTest {
    private val s = Selection.default(225_000)!!

    @Test
    fun default_is_first_30_s_or_the_whole_song() {
        assertEquals(Selection(0, 30_000, 225_000), s)
        assertEquals(Selection(0, 12_300, 12_345), Selection.default(12_345))
        assertEquals(Selection(0, 1_000, 1_000), Selection.default(1_000))
        assertNull(Selection.default(999))
    }

    @Test
    fun dragging_past_40_s_moves_the_other_handle() {
        assertEquals(Selection(30_000, 70_000, 225_000), s.withEnd(70_000))
        val late = s.withEnd(100_000).withStart(20_000)
        assertEquals(Selection(20_000, 60_000, 225_000), late)
    }

    @Test
    fun never_shorter_than_1_s_or_outside_the_song() {
        assertEquals(Selection(50_000, 51_000, 225_000), s.withStart(50_000))
        assertEquals(Selection(0, 1_000, 225_000), s.withEnd(0))
        assertEquals(Selection(224_000, 225_000, 225_000), s.withStart(999_000))
        assertEquals(Selection(0, 30_000, 225_000), s.withStart(-500))
        assertEquals(30_000L, s.lengthMs)
    }

    @Test
    fun a_song_length_between_steps_still_keeps_a_full_second() {
        val odd = Selection.default(12_345)!!
        assertEquals(Selection(11_300, 12_300, 12_345), odd.withStart(99_000))
        assertEquals(Selection(0, 12_300, 12_345), odd.withEnd(99_000))
    }
}
