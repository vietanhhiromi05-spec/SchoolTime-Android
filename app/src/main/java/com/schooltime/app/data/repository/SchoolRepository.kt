package com.schooltime.app.data.repository

import androidx.room.withTransaction
import com.schooltime.app.data.local.AppDatabase
import com.schooltime.app.data.local.entity.LessonEntity
import com.schooltime.app.data.local.entity.ScheduleEntity
import com.schooltime.app.data.local.entity.SubjectEntity
import com.schooltime.app.data.local.seedInitialData
import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonSession
import com.schooltime.app.domain.model.Schedule
import com.schooltime.app.domain.model.Subject
import com.schooltime.app.domain.model.WeekParity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SchoolRepository(private val db: AppDatabase) {

    val schedulesFlow: Flow<List<Schedule>> = db.scheduleDao().observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val activeScheduleFlow: Flow<Schedule?> = db.scheduleDao().observeActive().map { it?.toDomain() }

    val subjectsFlow: Flow<List<Subject>> = db.subjectDao().observeAll().map { list ->
        list.map { it.toDomain() }
    }

    fun lessonsByScheduleFlow(scheduleId: Long): Flow<List<Lesson>> =
        db.lessonDao().observeBySchedule(scheduleId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun ensureDemoSeeded() {
        seedInitialData(db)
    }

    suspend fun getAllLessons(): List<Lesson> = db.lessonDao().getAll().map { it.toDomain() }

    suspend fun addSchedule(name: String, semester: String, makeActive: Boolean = false): Long = db.withTransaction {
        if (makeActive) db.scheduleDao().deactivateAll()
        db.scheduleDao().insert(
            ScheduleEntity(name = name.trim(), semester = semester.trim(), isActive = makeActive)
        )
    }

    suspend fun activateSchedule(id: Long) = db.withTransaction {
        db.scheduleDao().deactivateAll()
        db.scheduleDao().activateById(id)
    }

    suspend fun deleteSchedule(schedule: Schedule) {
        db.scheduleDao().delete(schedule.toEntity())
        val remaining = db.scheduleDao().getAll()
        if (remaining.isNotEmpty() && remaining.none { it.isActive }) {
            db.scheduleDao().activateById(remaining.first().id)
        }
    }

    suspend fun saveSubject(subject: Subject): Long {
        return if (subject.id == 0L) {
            db.subjectDao().insert(subject.toEntity())
        } else {
            db.subjectDao().update(subject.toEntity())
            subject.id
        }
    }

    suspend fun deleteSubject(subject: Subject) {
        db.subjectDao().delete(subject.toEntity())
    }

    suspend fun saveLesson(lesson: Lesson): Long {
        return if (lesson.id == 0L) {
            db.lessonDao().insert(lesson.toEntity())
        } else {
            db.lessonDao().update(lesson.toEntity())
            lesson.id
        }
    }

    suspend fun deleteLessonById(id: Long) {
        db.lessonDao().deleteById(id)
    }

    /**
     * Đồng bộ TKB an toàn trong một transaction duy nhất và giữ lại
     * toàn bộ đánh dấu "có thể kiểm tra" (isExam, examNote) của người dùng.
     */
    suspend fun replaceSyncedScheduleTransaction(
        name: String,
        semester: String,
        incomingLessons: List<com.schooltime.app.data.remote.PortalLessonItem>,
        palette: List<Long>
    ): Pair<Long, Int> = db.withTransaction {
        val cleanName = name.trim()
        val existingSchedule = db.scheduleDao().getAll().firstOrNull { it.name == cleanName }
        db.scheduleDao().deactivateAll()

        val allSubjects = db.subjectDao().getAll().associateBy { it.name.lowercase() }.toMutableMap()
        val subjectsById = db.subjectDao().getAll().associateBy { it.id }.toMutableMap()

        // Lưu lại các đánh dấu "có thể kiểm tra" trước khi thay thế tiết cũ
        val savedMarks = mutableMapOf<Triple<String, Int, Int>, Pair<Boolean, String>>()
        val scheduleId = if (existingSchedule != null) {
            db.scheduleDao().update(
                existingSchedule.copy(
                    semester = semester.trim().ifBlank { existingSchedule.semester },
                    isActive = true
                )
            )
            db.lessonDao().getBySchedule(existingSchedule.id).forEach { old ->
                val isPortalSyncedLesson = old.source == "PORTAL" ||
                    (old.source == "MANUAL" && (
                        old.note.contains("Mã môn:") ||
                            old.note.contains("tín chỉ") ||
                            old.note.contains("Khu:")
                        ))
                if (isPortalSyncedLesson) {
                    if (old.isExam) {
                        val sName = subjectsById[old.subjectId]?.name?.lowercase().orEmpty()
                        if (sName.isNotBlank()) {
                            savedMarks[Triple(sName, old.dayOfWeek, old.periodNumber)] = Pair(true, old.examNote)
                        }
                    }
                    db.lessonDao().deleteById(old.id)
                }
            }
            existingSchedule.id
        } else {
            db.scheduleDao().insert(
                ScheduleEntity(name = cleanName, semester = semester.trim(), isActive = true)
            )
        }

        var colorCursor = allSubjects.size
        var inserted = 0
        val dedupedIncoming = incomingLessons.distinctBy { item ->
            "${item.subjectCode.ifBlank { item.subjectName.lowercase() }}_${item.dayOfWeek}_${item.startPeriod}_${item.startTime}"
        }
        dedupedIncoming.forEach { item ->
            val key = item.subjectName.lowercase()
            val subjectEntity = allSubjects[key] ?: run {
                val color = palette[colorCursor % palette.size]
                colorCursor++
                val newId = db.subjectDao().insert(
                    SubjectEntity(
                        name = item.subjectName,
                        defaultTeacher = item.teacher,
                        defaultRoom = item.room,
                        colorHex = color
                    )
                )
                SubjectEntity(
                    id = newId,
                    name = item.subjectName,
                    defaultTeacher = item.teacher,
                    defaultRoom = item.room,
                    colorHex = color
                ).also {
                    allSubjects[key] = it
                    subjectsById[newId] = it
                }
            }
            val periodNum = item.startPeriod.coerceIn(1, 12)
            val mark = savedMarks[Triple(key, item.dayOfWeek, periodNum)]
            db.lessonDao().insert(
                LessonEntity(
                    scheduleId = scheduleId,
                    subjectId = subjectEntity.id,
                    dayOfWeek = item.dayOfWeek,
                    periodNumber = periodNum,
                    session = if (item.isMorning) com.schooltime.app.domain.model.LessonSession.MORNING.name
                    else com.schooltime.app.domain.model.LessonSession.AFTERNOON.name,
                    startTime = item.startTime,
                    endTime = item.endTime,
                    room = item.room,
                    teacher = item.teacher,
                    note = item.note,
                    isExam = mark?.first ?: false,
                    examNote = mark?.second.orEmpty(),
                    source = "PORTAL",
                    portalLessonId = "${item.subjectCode.ifBlank { key }}_${item.dayOfWeek}_${periodNum}_${item.startTime}"
                )
            )
            inserted++
        }
        Pair(scheduleId, inserted)
    }

    suspend fun upsertActiveScheduleByName(name: String, semester: String): Long = db.withTransaction {
        val existing = db.scheduleDao().getAll().firstOrNull { it.name == name.trim() }
        db.scheduleDao().deactivateAll()
        if (existing != null) {
            db.scheduleDao().activateById(existing.id)
            existing.id
        } else {
            db.scheduleDao().insert(
                ScheduleEntity(name = name.trim(), semester = semester.trim(), isActive = true)
            )
        }
    }

    suspend fun clearAllLocalData() {
        db.withTransaction {
            db.lessonDao().deleteAll()
            db.subjectDao().deleteAll()
            db.scheduleDao().deleteAll()
            db.scheduleDao().insert(
                ScheduleEntity(
                    name = "Thời khóa biểu của tôi",
                    semester = "Chưa đồng bộ Portal",
                    isActive = true
                )
            )
        }
    }

    private fun ScheduleEntity.toDomain() = Schedule(id, name, semester, isActive, createdAt)
    private fun Schedule.toEntity() = ScheduleEntity(id, name, semester, isActive, createdAt)

    private fun SubjectEntity.toDomain() = Subject(id, name, defaultTeacher, defaultRoom, colorHex, note, suppliesNote)
    private fun Subject.toEntity() = SubjectEntity(id, name, defaultTeacher, defaultRoom, colorHex, note, suppliesNote)

    private fun LessonEntity.toDomain() = Lesson(
        id = id,
        scheduleId = scheduleId,
        subjectId = subjectId,
        dayOfWeek = dayOfWeek,
        periodNumber = periodNumber,
        session = runCatching { LessonSession.valueOf(session) }.getOrDefault(LessonSession.MORNING),
        startTime = startTime,
        endTime = endTime,
        room = room,
        teacher = teacher,
        note = note,
        weekParity = runCatching { WeekParity.valueOf(weekParity) }.getOrDefault(WeekParity.ALL),
        isExam = isExam,
        examNote = examNote,
        source = source,
        portalLessonId = portalLessonId
    )

    private fun Lesson.toEntity() = LessonEntity(
        id = id,
        scheduleId = scheduleId,
        subjectId = subjectId,
        dayOfWeek = dayOfWeek,
        periodNumber = periodNumber,
        session = session.name,
        startTime = startTime,
        endTime = endTime,
        room = room,
        teacher = teacher,
        note = note,
        weekParity = weekParity.name,
        isExam = isExam,
        examNote = examNote,
        source = source,
        portalLessonId = portalLessonId
    )
}
