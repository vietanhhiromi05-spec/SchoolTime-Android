package com.schooltime.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.schooltime.app.data.local.AppDatabase
import com.schooltime.app.data.preferences.UserPreferencesRepository
import com.schooltime.app.domain.model.WeekParity
import com.schooltime.app.domain.util.ScheduleLogic
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

class LessonReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesRepository(applicationContext)
        val settings = prefs.settingsFlow.first()
        if (!settings.notificationsEnabled) return Result.success()

        val db = AppDatabase.getInstance(applicationContext)
        val activeSchedule = db.scheduleDao().getActive() ?: return Result.success()
        val subjectsMap = db.subjectDao().getAll().associateBy { it.id }
        val todayDow = LocalDate.now().dayOfWeek.value
        val nowTime = LocalTime.now()

        val todayLessons = db.lessonDao().getBySchedule(activeSchedule.id)
            .filter { it.dayOfWeek == todayDow }
            .filter {
                val parity = runCatching { WeekParity.valueOf(it.weekParity) }.getOrDefault(WeekParity.ALL)
                ScheduleLogic.matchesWeekParity(parity, settings.alternatingWeeksEnabled, settings.currentWeekParity)
            }

        val remindBefore = settings.reminderMinutesBefore.toLong()
        val windowMax = remindBefore + 8L // Cân bằng giữa chu kỳ WorkManager 15 phút và tránh báo quá sớm
        val sentPrefs = applicationContext.getSharedPreferences("schooltime_sent_reminders", Context.MODE_PRIVATE)
        val todayKey = LocalDate.now().toString()
        val sentIds = sentPrefs.getStringSet(todayKey, emptySet())?.toMutableSet() ?: mutableSetOf()
        var updatedSent = false

        todayLessons.forEach { lesson ->
            val minutesLeft = ScheduleLogic.minutesUntil(lesson.startTime, nowTime)
            val subject = subjectsMap[lesson.subjectId]
            val subjectName = subject?.name ?: "Tiết học"
            // Khóa chống trùng ổn định theo nội dung (không phụ thuộc ID có thể đổi sau đồng bộ)
            val stableKey = "${lesson.dayOfWeek}_${lesson.periodNumber}_${lesson.startTime}_${subjectName.lowercase().trim()}"
            if (minutesLeft in 0..windowMax && !sentIds.contains(stableKey)) {
                sentIds.add(stableKey)
                updatedSent = true
                val supplies = subject?.suppliesNote.orEmpty()
                val title = if (lesson.isExam) {
                    "Sắp kiểm tra: $subjectName (${lesson.startTime})"
                } else {
                    "Sắp đến giờ: $subjectName (${lesson.startTime})"
                }
                val body = buildString {
                    append("Tiết ${lesson.periodNumber} • Phòng ${lesson.room} • ${lesson.teacher}")
                    if (lesson.isExam && lesson.examNote.isNotBlank()) {
                        append("\nLưu ý kiểm tra: ${lesson.examNote}")
                    } else if (supplies.isNotBlank()) {
                        append("\nChuẩn bị: $supplies")
                    }
                }
                NotificationHelper.showLessonNotification(
                    context = applicationContext,
                    notificationId = lesson.id.toInt() + 1000,
                    title = title,
                    body = body
                )
            }
        }
        if (updatedSent) {
            sentPrefs.edit().clear().putStringSet(todayKey, sentIds).apply()
        }
        return Result.success()
    }
}
