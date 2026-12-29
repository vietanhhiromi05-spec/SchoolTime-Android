package com.schooltime.app.domain.model

import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class DefaultPeriodSlot(
    val periodNumber: Int,
    val session: LessonSession,
    val startTime: String,
    val endTime: String
)

object TimeSlotConfig {
    private val formatter = DateTimeFormatter.ofPattern("HH:mm")

    fun buildSlots(
        morningStart: String = "07:00",
        afternoonStart: String = "13:30",
        periodDuration: Int = 45,
        breakDuration: Int = 5
    ): List<DefaultPeriodSlot> {
        val slots = mutableListOf<DefaultPeriodSlot>()
        var morningCursor = runCatching { LocalTime.parse(morningStart, formatter) }
            .getOrElse { LocalTime.of(7, 0) }
        for (p in 1..5) {
            val end = morningCursor.plusMinutes(periodDuration.toLong())
            slots.add(
                DefaultPeriodSlot(
                    periodNumber = p,
                    session = LessonSession.MORNING,
                    startTime = morningCursor.format(formatter),
                    endTime = end.format(formatter)
                )
            )
            // Longer break after period 2
            val gap = if (p == 2) breakDuration + 10L else breakDuration.toLong()
            morningCursor = end.plusMinutes(gap)
        }

        var afternoonCursor = runCatching { LocalTime.parse(afternoonStart, formatter) }
            .getOrElse { LocalTime.of(13, 30) }
        for (p in 1..5) {
            val end = afternoonCursor.plusMinutes(periodDuration.toLong())
            slots.add(
                DefaultPeriodSlot(
                    periodNumber = p,
                    session = LessonSession.AFTERNOON,
                    startTime = afternoonCursor.format(formatter),
                    endTime = end.format(formatter)
                )
            )
            val gap = if (p == 2) breakDuration + 10L else breakDuration.toLong()
            afternoonCursor = end.plusMinutes(gap)
        }
        return slots
    }

    val subjectColorPalette: List<Long> = listOf(
        0xFF4F46E5, // Indigo
        0xFF2563EB, // Blue
        0xFF0891B2, // Cyan
        0xFF059669, // Emerald
        0xFF65A30D, // Lime
        0xFFD97706, // Amber
        0xFFEA580C, // Orange
        0xFFDC2626, // Red
        0xFFDB2777, // Pink
        0xFF7C3AED, // Violet
        0xFF9333EA, // Purple
        0xFF475569  // Slate
    )
}
