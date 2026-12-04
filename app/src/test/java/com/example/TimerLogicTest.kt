package com.example

import com.example.core.time.TimerCalculator
import com.example.core.time.TimerPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerLogicTest {

    @Test
    fun `V2 presets cover all 8 required durations`() {
        val minutes = TimerPresets.defaultPresets.map { it.durationMinutes }
        assertEquals(listOf(15, 30, 60, 120, 240, 480, 720, 1440), minutes)
    }

    @Test
    fun `custom duration validation enforces min and max boundaries`() {
        assertTrue(TimerCalculator.validateDurationMinutes(0, 0).isFailure)
        assertTrue(TimerCalculator.validateDurationMinutes(-1, 15).isFailure)
        assertTrue(TimerCalculator.validateDurationMinutes(169, 0).isFailure)
        assertEquals(1, TimerCalculator.validateDurationMinutes(0, 1).getOrThrow())
        assertEquals(90, TimerCalculator.validateDurationMinutes(1, 30).getOrThrow())
        assertEquals(10080, TimerCalculator.validateDurationMinutes(168, 0).getOrThrow())
    }

    @Test
    fun `deadline calculation, countdown, and human duration formatting work accurately`() {
        val start = 1_700_000_000_000L
        val deadline = TimerCalculator.calculateDeadline(start, 90 * 60_000L)
        assertEquals(start + 5_400_000L, deadline)
        assertEquals(5_400_000L, TimerCalculator.remainingMillis(deadline, start))
        assertEquals(0L, TimerCalculator.remainingMillis(deadline, deadline + 5000L))
        assertEquals("01:30:00", TimerCalculator.formatCountdown(5_400_000L))
        assertEquals("1d 02:00:00", TimerCalculator.formatCountdown((26 * 3600) * 1000L))

        assertEquals("15m", TimerCalculator.formatDurationHuman(15))
        assertEquals("4h", TimerCalculator.formatDurationHuman(240))
        assertEquals("1h 30m", TimerCalculator.formatDurationHuman(90))
    }
}
