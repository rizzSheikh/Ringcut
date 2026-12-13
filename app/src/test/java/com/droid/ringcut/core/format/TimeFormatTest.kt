package com.droid.ringcut.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test
    fun formatTime_shows_tenths() {
        assertEquals("1:02.0", formatTime(62_000))
        assertEquals("0:00.0", formatTime(0))
        assertEquals("0:09.9", formatTime(9_999))
    }

    @Test
    fun formatLength_shows_whole_seconds() {
        assertEquals("3:45", formatLength(225_000))
        assertEquals("0:00", formatLength(999))
    }

    @Test
    fun formatSeconds_shows_tenths() {
        assertEquals("30.0", formatSeconds(30_000))
        assertEquals("1.5", formatSeconds(1_599))
    }
}
