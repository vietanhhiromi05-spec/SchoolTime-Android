package com.schooltime.app

import com.schooltime.app.notification.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ReminderSchedulerTest {

    @Test
    fun delayUntilNext2036_sameDayWhenBefore2036() {
        val now = LocalDateTime.of(2026, 12, 28, 20, 0, 0)
        val delayMs = ReminderScheduler.calculateDelayUntilNext2036(now)
        assertEquals(36L * 60L * 1000L, delayMs)
    }

    @Test
    fun delayUntilNext2036_nextDayWhenAtOrAfter2036() {
        val now = LocalDateTime.of(2026, 12, 28, 20, 36, 0)
        val delayMs = ReminderScheduler.calculateDelayUntilNext2036(now)
        assertEquals(24L * 60L * 60L * 1000L, delayMs)
    }
}
