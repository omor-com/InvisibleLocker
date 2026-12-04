package com.example.core.time

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface Clock {
    fun nowMillis(): Long
}

class SystemClockImpl : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

data class TimerPreset(
    val label: String,
    val durationMinutes: Int,
) {
    val durationMillis: Long get() = durationMinutes * 60_000L
}

object TimerPresets {
    // V2 Preset Timers: 15m, 30m, 1h, 2h, 4h, 8h, 12h, 24h
    val defaultPresets = listOf(
        TimerPreset("15m", 15),
        TimerPreset("30m", 30),
        TimerPreset("1h", 60),
        TimerPreset("2h", 120),
        TimerPreset("4h", 240),
        TimerPreset("8h", 480),
        TimerPreset("12h", 720),
        TimerPreset("24h", 1440),
    )

    const val MIN_DURATION_MINUTES = 1
    const val MAX_DURATION_MINUTES = 7 * 24 * 60 // 7 days max safe cap
}

object TimerCalculator {
    fun validateDurationMinutes(hours: Int, minutes: Int): Result<Int> {
        if (hours < 0 || minutes < 0) {
            return Result.failure(IllegalArgumentException("Duration values cannot be negative."))
        }
        val total = hours * 60 + minutes
        if (total < TimerPresets.MIN_DURATION_MINUTES) {
            return Result.failure(IllegalArgumentException("Minimum duration is 1 minute."))
        }
        if (total > TimerPresets.MAX_DURATION_MINUTES) {
            return Result.failure(IllegalArgumentException("Maximum duration is 7 days (168 hours)."))
        }
        return Result.success(total)
    }

    fun calculateDeadline(startMillis: Long, durationMillis: Long): Long {
        return startMillis + durationMillis.coerceAtLeast(60_000L)
    }

    fun remainingMillis(deadlineMillis: Long, nowMillis: Long): Long {
        return (deadlineMillis - nowMillis).coerceAtLeast(0L)
    }

    fun formatCountdown(remainingMillis: Long): String {
        val totalSeconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (days > 0) {
            String.format(Locale.US, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }

    fun formatDurationHuman(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatDateTime(epochMillis: Long): String {
        val formatter = SimpleDateFormat("EEE, MMM d, yyyy • HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun formatShortDateTime(epochMillis: Long): String {
        val formatter = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }
}
