package com.droid.ringcut.feature.editor.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class ShorterEndTest {
    @Test
    fun cuts_off_the_overshoot_and_a_margin() {
        assertEquals(39_500L, shorterEnd(startMs = 0, endMs = 39_900, overMs = 200))
    }

    @Test
    fun never_ends_within_a_second_of_the_start() {
        assertEquals(61_000L, shorterEnd(startMs = 60_000, endMs = 62_000, overMs = 30_000))
    }
}
