package com.schooltime.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.schooltime.app.data.local.AppDatabase
import com.schooltime.app.data.preferences.SecureSessionStore
import com.schooltime.app.data.preferences.UserPreferencesRepository
import com.schooltime.app.data.remote.TnutAuthSyncResult
import com.schooltime.app.data.remote.TnutPortalSyncRepository
import com.schooltime.app.data.repository.SchoolRepository
import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonSession
import com.schooltime.app.domain.model.Subject
import com.schooltime.app.domain.model.TimeSlotConfig
import com.schooltime.app.domain.model.WeekParity
import com.schooltime.app.domain.util.ScheduleLogic
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.schooltime.app.data.remote.TnutAcademicResult
import com.schooltime.app.data.remote.PortalExamItem

/**
 * Worker tự động chạy lúc 20:36 (8h36 tối) mỗi ngày để tóm tắt lịch học ngày mai.
 * - Nếu ngày mai có tiết học: liệt kê số buổi, giờ vào tiết đầu tiên và các môn học.
 * - Nếu ngày mai không có tiết học: thông báo "Ngày mai bạn rảnh!".
 */
class DailyEveningReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesRepository(applicationContext)
        val settings = prefs.settingsFlow.first()

        if (settings.notificationsEnabled) {
            val db = AppDatabase.getInstance(applicationContext)
            val tomorrow = LocalDate.now().plusDays(1)
            val tomorrowDow = tomorrow.dayOfWeek.value
            val tomorrowDayName = ScheduleLogic.dayName(tomorrowDow)
            val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
            val tomorrowDateStr = tomorrow.format(dateFmt)

            // Nếu có phiên đăng nhập mã hóa trong Android Keystore, thử đồng bộ lại TKB trước khi nhắc lúc 20:36
            val syncRepo = TnutPortalSyncRepository(SecureSessionStore(applicationContext))
            var syncedWeeksCache: List<com.schooltime.app.data.remote.PortalWeekSchedule> = emptyList()
            if (syncRepo.hasActiveSession()) {
                runCatching {
                    val res = syncRepo.refreshTimetableWithSession()
                    if (res is TnutAuthSyncResult.Success) {
                        syncedWeeksCache = res.outcome.allWeeks
                        val tomorrowWeek = syncedWeeksCache.firstOrNull { wk ->
                            val s = syncRepo.parsePortalDate(wk.startDateText)
                            val e = syncRepo.parsePortalDate(wk.endDateText)
                            s != null && e != null && !tomorrow.isBefore(s) && !tomorrow.isAfter(e)
                        }
                        // Tối Chủ nhật: chuyển lịch chính sang tuần mới luôn để sáng thứ Hai nhắc đúng lịch
                        val weekToPersist = if (tomorrowDow == 1 && tomorrowWeek != null) tomorrowWeek else null
                        val schoolRepo = SchoolRepository(db)
                        if (weekToPersist != null) {
                            schoolRepo.replaceSyncedScheduleTransaction(
                                name = "TNUT • ${weekToPersist.weekLabel.substringBefore(" [")}",
                                semester = res.outcome.semesterLabel,
                                incomingLessons = weekToPersist.lessons,
                                palette = TimeSlotConfig.subjectColorPalette
                            )
                        } else if (res.outcome.lessons.isNotEmpty()) {
                            schoolRepo.replaceSyncedScheduleTransaction(
                                name = "TNUT • ${res.outcome.weekLabel.substringBefore(" [")}",
                                semester = res.outcome.semesterLabel,
                                incomingLessons = res.outcome.lessons,
                                palette = TimeSlotConfig.subjectColorPalette
                            )
                        }
                    }
                }
            }
            val activeSchedule = db.scheduleDao().getActive()
            val subjectsMap = db.subjectDao().getAll().associateBy { it.id }
            val subjectsByLowerName = subjectsMap.values.associateBy { it.name.lowercase() }
            val existingScheduleLessons = activeSchedule?.let { db.lessonDao().getBySchedule(it.id) }.orEmpty()

            // 1. Kiểm tra lịch thi ngày mai (nếu đang có phiên Keystore)
            val tomorrowExams: List<PortalExamItem> = if (syncRepo.hasActiveSession()) {
                runCatching {
                    val ac = syncRepo.fetchAcademicData(isMidtermExam = false)
                    if (ac is TnutAcademicResult.Success) {
                        ac.outcome.exams.filter { exam ->
                            exam.dateText.trim().startsWith(tomorrowDateStr)
                        }
                    } else emptyList()
                }.getOrDefault(emptyList())
            } else emptyList()

            if (tomorrowExams.isNotEmpty()) {
                val examBody = tomorrowExams.joinToString("\n") { ex ->
                    val timeText = ex.startTime.takeIf { it.isNotBlank() }
                        ?: ex.periodRange.takeIf { it.isNotBlank() }
                        ?: "Chưa rõ giờ"
                    val placeParts = listOfNotNull(
                        ex.room.takeIf { it.isNotBlank() }?.let { "Phòng $it" },
                        ex.location.takeIf { it.isNotBlank() }
                    ).joinToString(" - ").ifBlank { "Chưa rõ phòng" }
                    val extras = listOfNotNull(
                        ex.examFormat.takeIf { it.isNotBlank() },
                        ex.durationMinutes.takeIf { it.isNotBlank() }?.let { "$it phút" }
                    ).joinToString(" • ")
                    val base = "• Môn: ${ex.subjectName}\n  Giờ thi: $timeText | Địa điểm: $placeParts"
                    if (extras.isNotBlank()) "$base\n  Hình thức: $extras" else base
                } + "\nChúc bạn thi tốt 🍀"
                NotificationHelper.showLessonNotification(
                    context = applicationContext,
                    notificationId = DAILY_EXAM_NOTIFICATION_ID,
                    title = "Ngày mai có ${tomorrowExams.size} môn thi! Chúc bạn thi tốt 🍀",
                    body = examBody
                )
            }

            // 2. Tổng hợp lịch học ngày mai (ưu tiên khớp đúng tuần chứa ngày mai từ Portal để tối CN không lấy nhầm T2 tuần cũ)
            val tomorrowMatchedWeek = syncedWeeksCache.firstOrNull { wk ->
                val s = syncRepo.parsePortalDate(wk.startDateText)
                val e = syncRepo.parsePortalDate(wk.endDateText)
                s != null && e != null && !tomorrow.isBefore(s) && !tomorrow.isAfter(e)
            }
            val tomorrowLessonNames = mutableMapOf<Int, String>()
            val tomorrowLessons = if (tomorrowMatchedWeek != null) {
                tomorrowMatchedWeek.lessons
                    .filter { it.dayOfWeek == tomorrowDow }
                    .sortedWith(compareBy({ it.startTime }, { it.startPeriod }))
                    .mapIndexed { idx, p ->
                        val pKey = p.subjectName.lowercase()
                        val pPeriod = p.startPeriod.coerceIn(1, 12)
                        tomorrowLessonNames[idx] = p.subjectName
                        val matchedMark = existingScheduleLessons.firstOrNull { old ->
                            old.isExam &&
                                old.dayOfWeek == p.dayOfWeek &&
                                old.periodNumber == pPeriod &&
                                subjectsMap[old.subjectId]?.name?.lowercase() == pKey
                        }
                        com.schooltime.app.data.local.entity.LessonEntity(
                            id = idx.toLong(),
                            scheduleId = activeSchedule?.id ?: 0,
                            subjectId = subjectsByLowerName[pKey]?.id ?: 0,
                            dayOfWeek = p.dayOfWeek,
                            periodNumber = pPeriod,
                            session = if (p.isMorning) com.schooltime.app.domain.model.LessonSession.MORNING.name
                            else com.schooltime.app.domain.model.LessonSession.AFTERNOON.name,
                            startTime = p.startTime,
                            endTime = p.endTime,
                            room = p.room,
                            teacher = p.teacher,
                            note = p.note,
                            isExam = matchedMark != null,
                            examNote = matchedMark?.examNote.orEmpty()
                        )
                    }
            } else if (activeSchedule != null) {
                db.lessonDao().getBySchedule(activeSchedule.id)
                    .filter { it.dayOfWeek == tomorrowDow }
                    .filter {
                        val parity = runCatching { WeekParity.valueOf(it.weekParity) }.getOrDefault(WeekParity.ALL)
                        ScheduleLogic.matchesWeekParity(
                            lessonParity = parity,
                            alternatingEnabled = settings.alternatingWeeksEnabled,
                            currentWeekParity = settings.currentWeekParity
                        )
                    }
                    .sortedWith(compareBy({ it.startTime }, { it.periodNumber }))
            } else {
                emptyList()
            }

            val markedTestLessons = tomorrowLessons.filter { it.isExam }

            if (tomorrowLessons.isEmpty()) {
                if (tomorrowExams.isEmpty()) {
                    NotificationHelper.showLessonNotification(
                        context = applicationContext,
                        notificationId = DAILY_EVENING_NOTIFICATION_ID,
                        title = "Lịch học $tomorrowDayName: Bạn rảnh!",
                        body = "Ngày mai bạn không có tiết học nào. Nghỉ ngơi thoải mái và chuẩn bị năng lượng cho buổi sau nhé!"
                    )
                }
            } else {
                val first = tomorrowLessons.first()
                val title = if (markedTestLessons.isNotEmpty()) {
                    "Lịch học $tomorrowDayName (${tomorrowLessons.size} tiết • ${markedTestLessons.size} tiết có thể kiểm tra!)"
                } else {
                    "Lịch học $tomorrowDayName (${tomorrowLessons.size} tiết, từ ${first.startTime})"
                }
                val summaryLines = tomorrowLessons.joinToString("\n") { lesson ->
                    val name = subjectsMap[lesson.subjectId]?.name
                        ?: tomorrowLessonNames[lesson.id.toInt()]
                        ?: "Môn học"
                    val base = "• ${lesson.startTime}–${lesson.endTime}: $name (${lesson.room})"
                    if (lesson.isExam) {
                        val extra = lesson.examNote.trim().takeIf { it.isNotBlank() }?.let { " – $it" }.orEmpty()
                        "$base [Có thể kiểm tra$extra]"
                    } else {
                        base
                    }
                }
                NotificationHelper.showLessonNotification(
                    context = applicationContext,
                    notificationId = DAILY_EVENING_NOTIFICATION_ID,
                    title = title,
                    body = summaryLines
                )
            }
        }

        // Luôn tự lên lịch lại cho 20:36 ngày hôm sau
        if (settings.notificationsEnabled) {
            ReminderScheduler.scheduleDailyEveningReminder(applicationContext, enabled = true, forceReplace = true)
        }
        return Result.success()
    }

    companion object {
        const val DAILY_EVENING_NOTIFICATION_ID = 2036
        const val DAILY_EXAM_NOTIFICATION_ID = 2037
    }
}
