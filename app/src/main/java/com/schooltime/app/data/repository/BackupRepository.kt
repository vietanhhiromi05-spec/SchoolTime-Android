package com.schooltime.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.schooltime.app.data.local.AppDatabase
import com.schooltime.app.data.local.entity.LessonEntity
import com.schooltime.app.data.local.entity.ScheduleEntity
import com.schooltime.app.data.local.entity.SubjectEntity
import com.schooltime.app.data.preferences.UserPreferencesRepository
import com.schooltime.app.domain.model.BackupPayload
import com.schooltime.app.domain.model.LessonBackup
import com.schooltime.app.domain.model.ScheduleBackup
import com.schooltime.app.domain.model.SubjectBackup
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class BackupRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: UserPreferencesRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun createBackupJsonString(): String {
        val settings = prefs.settingsFlow.first()
        val schedules = db.scheduleDao().getAll().map {
            ScheduleBackup(it.id, it.name, it.semester, it.isActive, it.createdAt)
        }
        val subjects = db.subjectDao().getAll().map {
            SubjectBackup(it.id, it.name, it.defaultTeacher, it.defaultRoom, it.colorHex, it.note, it.suppliesNote)
        }
        val lessons = db.lessonDao().getAll().map {
            LessonBackup(
                id = it.id,
                scheduleId = it.scheduleId,
                subjectId = it.subjectId,
                dayOfWeek = it.dayOfWeek,
                periodNumber = it.periodNumber,
                session = it.session,
                startTime = it.startTime,
                endTime = it.endTime,
                room = it.room,
                teacher = it.teacher,
                note = it.note,
                weekParity = it.weekParity,
                isExam = it.isExam,
                examNote = it.examNote,
                source = it.source,
                portalLessonId = it.portalLessonId
            )
        }
        val payload = BackupPayload(
            studentName = settings.studentName,
            className = settings.className,
            schoolName = settings.schoolName,
            schedules = schedules,
            subjects = subjects,
            lessons = lessons
        )
        return json.encodeToString(payload)
    }

    suspend fun writeBackupToFile(): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, "schooltime_backup_${System.currentTimeMillis()}.json")
        file.writeText(createBackupJsonString(), Charsets.UTF_8)
        return file
    }

    suspend fun restoreFromJson(rawJson: String): Result<Int> = runCatching {
        val maxBytes = 2 * 1024 * 1024 // 2 MB
        require(rawJson.toByteArray(Charsets.UTF_8).size <= maxBytes) {
            "Tệp sao lưu vượt quá giới hạn 2 MB."
        }
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        require(payload.schedules.isNotEmpty() || payload.subjects.isNotEmpty()) {
            "Tệp sao lưu không có dữ liệu hợp lệ."
        }
        val scheduleIds = payload.schedules.map { it.id }
        val subjectIds = payload.subjects.map { it.id }
        val lessonIds = payload.lessons.map { it.id }
        require(scheduleIds.size == scheduleIds.toSet().size) { "Tệp sao lưu chứa ID lịch học bị trùng." }
        require(subjectIds.size == subjectIds.toSet().size) { "Tệp sao lưu chứa ID môn học bị trùng." }
        require(lessonIds.size == lessonIds.toSet().size) { "Tệp sao lưu chứa ID tiết học bị trùng." }
        val scheduleIdSet = scheduleIds.toSet()
        val subjectIdSet = subjectIds.toSet()
        val validSessions = setOf("MORNING", "AFTERNOON")
        val validParities = setOf("ALL", "ODD", "EVEN")
        val timeRegex = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")
        payload.lessons.forEach { l ->
            require(l.scheduleId in scheduleIdSet) { "Tiết học tham chiếu lịch học không tồn tại (scheduleId=${l.scheduleId})." }
            require(l.subjectId in subjectIdSet) { "Tiết học tham chiếu môn học không tồn tại (subjectId=${l.subjectId})." }
            require(l.dayOfWeek in 1..7) { "Thứ không hợp lệ (${l.dayOfWeek}) trong tệp sao lưu." }
            require(l.periodNumber in 1..12) { "Tiết học không hợp lệ (${l.periodNumber}) trong tệp sao lưu." }
            require(l.session in validSessions) { "Buổi học không hợp lệ (${l.session}) trong tệp sao lưu." }
            require(l.weekParity in validParities) { "Chu kỳ tuần không hợp lệ (${l.weekParity}) trong tệp sao lưu." }
            require(timeRegex.matches(l.startTime) && timeRegex.matches(l.endTime)) {
                "Định dạng giờ học không hợp lệ (${l.startTime}–${l.endTime})."
            }
            require(l.startTime < l.endTime) {
                "Giờ bắt đầu phải trước giờ kết thúc (${l.startTime}–${l.endTime})."
            }
        }
        db.withTransaction {
            db.lessonDao().deleteAll()
            db.subjectDao().deleteAll()
            db.scheduleDao().deleteAll()

            val schedulesToInsert = payload.schedules.map {
                ScheduleEntity(it.id, it.name, it.semester, it.isActive, it.createdAt)
            }.let { list ->
                if (list.isNotEmpty() && list.none { it.isActive }) {
                    list.mapIndexed { idx, entity -> entity.copy(isActive = idx == 0) }
                } else {
                    list
                }
            }
            db.scheduleDao().insertAll(schedulesToInsert)
            db.subjectDao().insertAll(
                payload.subjects.map {
                    SubjectEntity(it.id, it.name, it.defaultTeacher, it.defaultRoom, it.colorHex, it.note, it.suppliesNote)
                }
            )
            db.lessonDao().insertAll(
                payload.lessons.map {
                    val safeSource = if (it.source == "PORTAL") "PORTAL" else "MANUAL"
                    LessonEntity(
                        id = it.id,
                        scheduleId = it.scheduleId,
                        subjectId = it.subjectId,
                        dayOfWeek = it.dayOfWeek,
                        periodNumber = it.periodNumber,
                        session = it.session,
                        startTime = it.startTime,
                        endTime = it.endTime,
                        room = it.room,
                        teacher = it.teacher,
                        note = it.note,
                        weekParity = it.weekParity,
                        isExam = it.isExam,
                        examNote = it.examNote,
                        source = safeSource,
                        portalLessonId = it.portalLessonId
                    )
                }
            )
        }
        if (payload.studentName.isNotBlank() || payload.className.isNotBlank() || payload.schoolName.isNotBlank()) {
            prefs.updateProfile(payload.studentName, payload.className, payload.schoolName)
        }
        payload.lessons.size
    }
}
