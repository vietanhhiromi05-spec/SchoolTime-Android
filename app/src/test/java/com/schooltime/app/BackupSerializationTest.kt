package com.schooltime.app

import com.schooltime.app.domain.model.BackupPayload
import com.schooltime.app.domain.model.LessonBackup
import com.schooltime.app.domain.model.ScheduleBackup
import com.schooltime.app.domain.model.SubjectBackup
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun backupJson_roundTripsAndContainsNoSecrets() {
        val payload = BackupPayload(
            studentName = "Sinh viên",
            className = "TEST01",
            schoolName = "TNUT",
            schedules = listOf(ScheduleBackup(1, "HK2", "20262", true, 1000L)),
            subjects = listOf(SubjectBackup(1, "Cấu tạo ô tô", "GV A", "A10-303", 0xFF4F46E5, "", "")),
            lessons = listOf(
                LessonBackup(
                    id = 1, scheduleId = 1, subjectId = 1, dayOfWeek = 1,
                    periodNumber = 4, session = "AFTERNOON",
                    startTime = "13:00", endTime = "15:40",
                    room = "A10-303", teacher = "GV A", note = "",
                    weekParity = "ALL", isExam = false, examNote = ""
                )
            )
        )

        val encoded = json.encodeToString(payload)
        assertFalse(encoded.contains("password", ignoreCase = true))
        assertFalse(encoded.contains("access_token", ignoreCase = true))
        assertFalse(encoded.contains("cookie", ignoreCase = true))

        val decoded = json.decodeFromString<BackupPayload>(encoded)
        assertEquals(1, decoded.lessons.size)
        assertEquals("Cấu tạo ô tô", decoded.subjects.first().name)
    }
}
