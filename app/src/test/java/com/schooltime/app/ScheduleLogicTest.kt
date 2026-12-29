package com.schooltime.app

import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonSession
import com.schooltime.app.domain.model.LessonStatus
import com.schooltime.app.domain.model.WeekParity
import com.schooltime.app.domain.util.ScheduleLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ScheduleLogicTest {

    private fun sampleLesson(
        id: Long = 1,
        day: Int = 1,
        start: String = "07:00",
        end: String = "07:45",
        parity: WeekParity = WeekParity.ALL
    ) = Lesson(
        id = id,
        scheduleId = 1,
        subjectId = 1,
        dayOfWeek = day,
        periodNumber = 1,
        session = LessonSession.MORNING,
        startTime = start,
        endTime = end,
        room = "P.201",
        teacher = "Cô Lan",
        weekParity = parity
    )

    @Test
    fun lessonStatus_transitionsCorrectly() {
        val lesson = sampleLesson(start = "07:00", end = "07:45")
        assertEquals(LessonStatus.UPCOMING, ScheduleLogic.getLessonStatus(lesson, LocalTime.of(6, 50), 1, 1))
        assertEquals(LessonStatus.ONGOING, ScheduleLogic.getLessonStatus(lesson, LocalTime.of(7, 15), 1, 1))
        assertEquals(LessonStatus.COMPLETED, ScheduleLogic.getLessonStatus(lesson, LocalTime.of(7, 45), 1, 1))
    }

    @Test
    fun conflictDetection_catchesOverlapSameDay() {
        val existing = listOf(sampleLesson(id = 1, day = 1, start = "07:00", end = "07:45"))
        val overlapping = sampleLesson(id = 2, day = 1, start = "07:30", end = "08:15")
        assertNotNull(ScheduleLogic.hasConflict(overlapping, existing))

        val nonOverlapping = sampleLesson(id = 3, day = 1, start = "07:45", end = "08:30")
        assertNull(ScheduleLogic.hasConflict(nonOverlapping, existing))
    }

    @Test
    fun conflictDetection_allowsDifferentWeekParity() {
        val existing = listOf(sampleLesson(id = 1, day = 1, start = "07:00", end = "07:45", parity = WeekParity.ODD))
        val otherParity = sampleLesson(id = 2, day = 1, start = "07:00", end = "07:45", parity = WeekParity.EVEN)
        assertNull(ScheduleLogic.hasConflict(otherParity, existing))
    }

    @Test
    fun timeRangeValidation_worksCorrectly() {
        assertTrue(ScheduleLogic.isValidTimeRange("07:00", "07:45"))
        assertFalse(ScheduleLogic.isValidTimeRange("08:00", "07:45"))
        assertFalse(ScheduleLogic.isValidTimeRange("invalid", "07:45"))
    }
}
