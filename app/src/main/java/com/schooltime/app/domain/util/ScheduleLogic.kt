package com.schooltime.app.domain.util

import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonStatus
import com.schooltime.app.domain.model.LessonWithSubject
import com.schooltime.app.domain.model.WeekParity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object ScheduleLogic {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun parseTimeOrNull(value: String): LocalTime? =
        runCatching { LocalTime.parse(value.trim(), timeFormatter) }.getOrNull()

    fun isValidTimeRange(startTime: String, endTime: String): Boolean {
        val start = parseTimeOrNull(startTime) ?: return false
        val end = parseTimeOrNull(endTime) ?: return false
        return end.isAfter(start)
    }

    fun getLessonStatus(
        lesson: Lesson,
        nowTime: LocalTime,
        selectedDayOfWeek: Int = LocalDate.now().dayOfWeek.value,
        todayDayOfWeek: Int = LocalDate.now().dayOfWeek.value
    ): LessonStatus {
        if (selectedDayOfWeek < todayDayOfWeek) return LessonStatus.COMPLETED
        if (selectedDayOfWeek > todayDayOfWeek) return LessonStatus.UPCOMING

        val start = parseTimeOrNull(lesson.startTime) ?: return LessonStatus.UPCOMING
        val end = parseTimeOrNull(lesson.endTime) ?: return LessonStatus.UPCOMING

        return when {
            nowTime.isAfter(end) || nowTime == end -> LessonStatus.COMPLETED
            !nowTime.isBefore(start) && nowTime.isBefore(end) -> LessonStatus.ONGOING
            else -> LessonStatus.UPCOMING
        }
    }

    fun findCurrentLesson(
        todayLessons: List<LessonWithSubject>,
        nowTime: LocalTime
    ): LessonWithSubject? {
        val todayDow = LocalDate.now().dayOfWeek.value
        return todayLessons
            .sortedBy { parseTimeOrNull(it.lesson.startTime) ?: LocalTime.MAX }
            .firstOrNull { getLessonStatus(it.lesson, nowTime, todayDow, todayDow) == LessonStatus.ONGOING }
    }

    fun findNextLesson(
        todayLessons: List<LessonWithSubject>,
        nowTime: LocalTime
    ): LessonWithSubject? {
        return todayLessons
            .filter {
                val start = parseTimeOrNull(it.lesson.startTime) ?: return@filter false
                start.isAfter(nowTime)
            }
            .minByOrNull { parseTimeOrNull(it.lesson.startTime) ?: LocalTime.MAX }
    }

    fun countdownText(targetStartTime: String, nowTime: LocalTime): String {
        val start = parseTimeOrNull(targetStartTime) ?: return "--:--"
        val duration = Duration.between(nowTime, start)
        if (duration.isNegative || duration.isZero) return "Đang bắt đầu"

        val hours = duration.toHours()
        val minutes = duration.toMinutes() % 60
        val seconds = duration.seconds % 60
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun minutesUntil(targetStartTime: String, nowTime: LocalTime): Long {
        val start = parseTimeOrNull(targetStartTime) ?: return -1
        return Duration.between(nowTime, start).toMinutes()
    }

    fun hasConflict(
        candidate: Lesson,
        existingLessons: List<Lesson>
    ): Lesson? {
        val candStart = parseTimeOrNull(candidate.startTime) ?: return null
        val candEnd = parseTimeOrNull(candidate.endTime) ?: return null

        return existingLessons.firstOrNull { other ->
            if (other.id == candidate.id && candidate.id != 0L) return@firstOrNull false
            if (other.scheduleId != candidate.scheduleId) return@firstOrNull false
            if (other.dayOfWeek != candidate.dayOfWeek) return@firstOrNull false
            if (other.weekParity != WeekParity.ALL &&
                candidate.weekParity != WeekParity.ALL &&
                other.weekParity != candidate.weekParity
            ) return@firstOrNull false

            val otherStart = parseTimeOrNull(other.startTime) ?: return@firstOrNull false
            val otherEnd = parseTimeOrNull(other.endTime) ?: return@firstOrNull false

            candStart.isBefore(otherEnd) && candEnd.isAfter(otherStart)
        }
    }

    fun matchesWeekParity(
        lessonParity: WeekParity,
        alternatingEnabled: Boolean,
        currentWeekParity: WeekParity
    ): Boolean {
        if (!alternatingEnabled) return true
        return lessonParity == WeekParity.ALL || lessonParity == currentWeekParity
    }

    fun dayName(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Thứ Hai"
        2 -> "Thứ Ba"
        3 -> "Thứ Tư"
        4 -> "Thứ Năm"
        5 -> "Thứ Sáu"
        6 -> "Thứ Bảy"
        7 -> "Chủ Nhật"
        else -> "Thứ $dayOfWeek"
    }

    fun shortDayName(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "T2"
        2 -> "T3"
        3 -> "T4"
        4 -> "T5"
        5 -> "T6"
        6 -> "T7"
        7 -> "CN"
        else -> "T$dayOfWeek"
    }

    fun greetingByHour(hour: Int): String = when (hour) {
        in 5..10 -> "Chào buổi sáng"
        in 11..13 -> "Chào buổi trưa"
        in 14..17 -> "Chào buổi chiều"
        else -> "Chào buổi tối"
    }
}
