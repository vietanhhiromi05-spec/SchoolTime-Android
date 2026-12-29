package com.schooltime.app.domain.model

import kotlinx.serialization.Serializable

enum class LessonSession(val label: String) {
    MORNING("Buổi sáng"),
    AFTERNOON("Buổi chiều")
}

enum class LessonStatus(val label: String) {
    COMPLETED("Đã học"),
    ONGOING("Đang học"),
    UPCOMING("Sắp học")
}

enum class WeekParity(val label: String) {
    ALL("Mọi tuần"),
    ODD("Tuần lẻ (A)"),
    EVEN("Tuần chẵn (B)")
}

enum class NotificationCategory(val label: String) {
    UPCOMING_LESSON("Sắp đến giờ học"),
    NEXT_PERIOD("Sắp bắt đầu tiết tiếp theo"),
    SUPPLIES_REMINDER("Nhắc chuẩn bị dụng cụ học tập"),
    SCHEDULE_CHANGE("Thông báo thay đổi thời khóa biểu"),
    EXAM_REMINDER("Nhắc lịch kiểm tra")
}

data class Schedule(
    val id: Long = 0,
    val name: String,
    val semester: String = "",
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class Subject(
    val id: Long = 0,
    val name: String,
    val defaultTeacher: String = "",
    val defaultRoom: String = "",
    val colorHex: Long = 0xFF4F46E5,
    val note: String = "",
    val suppliesNote: String = ""
)

data class Lesson(
    val id: Long = 0,
    val scheduleId: Long,
    val subjectId: Long,
    val dayOfWeek: Int, // 1 = Monday ... 7 = Sunday
    val periodNumber: Int,
    val session: LessonSession,
    val startTime: String, // HH:mm
    val endTime: String,   // HH:mm
    val room: String,
    val teacher: String,
    val note: String = "",
    val weekParity: WeekParity = WeekParity.ALL,
    val isExam: Boolean = false,
    val examNote: String = "",
    val source: String = "MANUAL",
    val portalLessonId: String = ""
)

data class LessonWithSubject(
    val lesson: Lesson,
    val subject: Subject
)

data class ReminderNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val category: NotificationCategory,
    val timeLabel: String,
    val lessonId: Long? = null
)

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val studentName: String = "",
    val className: String = "",
    val schoolName: String = "",
    val schedules: List<ScheduleBackup> = emptyList(),
    val subjects: List<SubjectBackup> = emptyList(),
    val lessons: List<LessonBackup> = emptyList()
)

@Serializable
data class ScheduleBackup(
    val id: Long,
    val name: String,
    val semester: String,
    val isActive: Boolean,
    val createdAt: Long
)

@Serializable
data class SubjectBackup(
    val id: Long,
    val name: String,
    val defaultTeacher: String,
    val defaultRoom: String,
    val colorHex: Long,
    val note: String,
    val suppliesNote: String
)

@Serializable
data class LessonBackup(
    val id: Long,
    val scheduleId: Long,
    val subjectId: Long,
    val dayOfWeek: Int,
    val periodNumber: Int,
    val session: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val teacher: String,
    val note: String,
    val weekParity: String,
    val isExam: Boolean,
    val examNote: String,
    val source: String = "MANUAL",
    val portalLessonId: String = ""
)
