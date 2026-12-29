package com.schooltime.app.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val UNIQUE_WORK_NAME = "schooltime_periodic_reminder"
    private const val DAILY_EVENING_WORK_NAME = "schooltime_daily_evening_2036"

    const val EVENING_REMINDER_HOUR = 20
    const val EVENING_REMINDER_MINUTE = 36

    fun schedulePeriodicReminders(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            scheduleDailyEveningReminder(context, enabled = false)
            return
        }

        val request = PeriodicWorkRequestBuilder<LessonReminderWorker>(
            15, TimeUnit.MINUTES
        ).build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )

        scheduleDailyEveningReminder(context, enabled = true)
    }

    fun scheduleDailyEveningReminder(context: Context, enabled: Boolean, forceReplace: Boolean = false) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(DAILY_EVENING_WORK_NAME)
            return
        }

        val delayMillis = calculateDelayUntilNext2036(LocalDateTime.now())
        val request = OneTimeWorkRequestBuilder<DailyEveningReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniqueWork(
            DAILY_EVENING_WORK_NAME,
            if (forceReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun calculateDelayUntilNext2036(now: LocalDateTime): Long {
        val targetTime = LocalTime.of(EVENING_REMINDER_HOUR, EVENING_REMINDER_MINUTE)
        var nextRun = now.toLocalDate().atTime(targetTime)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1000L)
    }
}
