package com.schooltime.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.schooltime.app.data.preferences.SecureSessionStore
import com.schooltime.app.data.preferences.UserPreferencesRepository
import com.schooltime.app.data.remote.SchoolSyncDataSource
import com.schooltime.app.data.remote.SyncResult
import com.schooltime.app.data.remote.PortalExamItem
import com.schooltime.app.data.remote.PortalSemesterGrades
import com.schooltime.app.data.remote.PortalSemesterOption
import com.schooltime.app.data.remote.PortalTuitionSummary
import com.schooltime.app.data.remote.TnutAcademicResult
import com.schooltime.app.data.remote.PortalWeekSchedule
import com.schooltime.app.data.remote.TnutAuthSyncResult
import com.schooltime.app.data.remote.TnutExamResult
import com.schooltime.app.data.remote.TnutPortalSyncRepository
import com.schooltime.app.data.repository.BackupRepository
import com.schooltime.app.data.repository.SchoolRepository
import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonSession
import com.schooltime.app.domain.model.LessonWithSubject
import com.schooltime.app.domain.model.NotificationCategory
import com.schooltime.app.domain.model.ReminderNotificationItem
import com.schooltime.app.domain.model.Schedule
import com.schooltime.app.domain.model.Subject
import com.schooltime.app.domain.model.ThemeMode
import com.schooltime.app.domain.model.TimeSlotConfig
import com.schooltime.app.domain.model.UserSettings
import com.schooltime.app.domain.model.WeekParity
import com.schooltime.app.domain.util.ScheduleLogic
import com.schooltime.app.notification.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

data class SchoolTimeUiState(
    val isLoading: Boolean = true,
    val isSyncingPortal: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val schedules: List<Schedule> = emptyList(),
    val activeSchedule: Schedule? = null,
    val subjects: List<Subject> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val lessonsWithSubject: List<LessonWithSubject> = emptyList(),
    val selectedDayOfWeek: Int = LocalDate.now().dayOfWeek.value.coerceIn(1, 7),
    val nowTime: LocalTime = LocalTime.now(),
    val todayDate: LocalDate = LocalDate.now(),
    val syncStatusMessage: String? = null,
    val isLoadingAcademic: Boolean = false,
    val academicStatusMessage: String? = null,
    val academicSemesters: List<PortalSemesterOption> = emptyList(),
    val gradesBySemester: List<PortalSemesterGrades> = emptyList(),
    val selectedGradeSemesterCode: Int? = null,
    val examItems: List<PortalExamItem> = emptyList(),
    val selectedExamSemesterCode: Int? = null,
    val examIsMidterm: Boolean = false,
    val examNote: String = "",
    val hasPortalSession: Boolean = false,
    val tuitionSummary: PortalTuitionSummary? = null,
    val syncedWeeks: List<PortalWeekSchedule> = emptyList(),
    val selectedWeekIndex: Int = 0
) {
    val visibleLessons: List<LessonWithSubject>
        get() = lessonsWithSubject.filter {
            ScheduleLogic.matchesWeekParity(
                lessonParity = it.lesson.weekParity,
                alternatingEnabled = settings.alternatingWeeksEnabled,
                currentWeekParity = settings.currentWeekParity
            )
        }

    val todayLessons: List<LessonWithSubject>
        get() = visibleLessons
            .filter { it.lesson.dayOfWeek == todayDate.dayOfWeek.value }
            .sortedWith(compareBy({ it.lesson.session }, { it.lesson.periodNumber }))

    fun lessonsForDay(dayOfWeek: Int): List<LessonWithSubject> =
        visibleLessons
            .filter { it.lesson.dayOfWeek == dayOfWeek }
            .sortedWith(compareBy({ it.lesson.session }, { it.lesson.periodNumber }))
}

class MainViewModel(
    private val app: Application,
    private val schoolRepo: SchoolRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val backupRepo: BackupRepository,
    private val syncDataSource: SchoolSyncDataSource,
    private val tnutSyncRepo: TnutPortalSyncRepository = TnutPortalSyncRepository(SecureSessionStore(app))
) : ViewModel() {

    private val _uiState = MutableStateFlow(SchoolTimeUiState())
    val uiState: StateFlow<SchoolTimeUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        if (tnutSyncRepo.hasActiveSession()) {
            _uiState.update { it.copy(hasPortalSession = true) }
            refreshAllWithSession()
        }
        viewModelScope.launch {
            schoolRepo.ensureDemoSeeded()
        }

        // Live clock tick every 1 second for smooth countdown & automatic status updates
        viewModelScope.launch {
            while (true) {
                _uiState.update {
                    it.copy(
                        nowTime = LocalTime.now(),
                        todayDate = LocalDate.now()
                    )
                }
                delay(1000L)
            }
        }

        // Combine flows from DataStore & Room
        viewModelScope.launch {
            val activeLessonsFlow = schoolRepo.activeScheduleFlow.flatMapLatest { schedule ->
                if (schedule == null) flowOf(emptyList())
                else schoolRepo.lessonsByScheduleFlow(schedule.id)
            }

            combine(
                prefsRepo.settingsFlow,
                schoolRepo.schedulesFlow,
                schoolRepo.activeScheduleFlow,
                schoolRepo.subjectsFlow,
                activeLessonsFlow
            ) { settings, schedules, activeSchedule, subjects, lessons ->
                val subjectsMap = subjects.associateBy { it.id }
                val joined = lessons.mapNotNull { lesson ->
                    val subject = subjectsMap[lesson.subjectId] ?: return@mapNotNull null
                    LessonWithSubject(lesson, subject)
                }
                CombinedData(settings, schedules, activeSchedule, subjects, lessons, joined)
            }.collect { data ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        settings = data.settings,
                        schedules = data.schedules,
                        activeSchedule = data.activeSchedule,
                        subjects = data.subjects,
                        lessons = data.lessons,
                        lessonsWithSubject = data.joined
                    )
                }
            }
        }
    }

    fun selectDay(dayOfWeek: Int) {
        _uiState.update { it.copy(selectedDayOfWeek = dayOfWeek.coerceIn(1, 7)) }
    }

    fun resetToToday() {
        val today = LocalDate.now()
        _uiState.update { state ->
            val currentIdx = state.syncedWeeks.indexOfFirst { it.isCurrentWeek }
            state.copy(
                todayDate = today,
                selectedDayOfWeek = today.dayOfWeek.value.coerceIn(1, 7),
                selectedWeekIndex = if (currentIdx >= 0) currentIdx else state.selectedWeekIndex
            )
        }
    }

    fun loginAndSyncTnut(studentCode: String, password: String, onSuccess: () -> Unit = {}) {
        if (_uiState.value.isSyncingPortal) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingPortal = true,
                    syncStatusMessage = "Đang kết nối tới portal.tnut.edu.vn..."
                )
            }
            when (val result = tnutSyncRepo.loginAndFetchTimetable(studentCode, password)) {
                is TnutAuthSyncResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSyncingPortal = false,
                            syncStatusMessage = result.message
                        )
                    }
                    emitSnackbar(result.message)
                }
                is TnutAuthSyncResult.Success -> {
                    val outcome = result.outcome
                    if (outcome.lessons.isEmpty()) {
                        val msg = "Không có tiết học nào trong tuần hiện tại trên Portal. Lịch cũ của bạn được giữ nguyên."
                        _uiState.update {
                            it.copy(
                                isSyncingPortal = false,
                                syncStatusMessage = msg,
                                hasPortalSession = tnutSyncRepo.hasActiveSession(),
                                syncedWeeks = outcome.allWeeks,
                                selectedWeekIndex = outcome.allWeeks.indexOfFirst { w -> w.isCurrentWeek }.coerceAtLeast(0)
                            )
                        }
                        if (tnutSyncRepo.hasActiveSession()) syncAcademicData()
                        emitSnackbar(msg)
                        return@launch
                    }
                    val (_, importedCount) = schoolRepo.replaceSyncedScheduleTransaction(
                        name = "TNUT • ${outcome.weekLabel.substringBefore(" [")}",
                        semester = outcome.semesterLabel,
                        incomingLessons = outcome.lessons,
                        palette = TimeSlotConfig.subjectColorPalette
                    )

                    prefsRepo.updateProfile(
                        studentName = outcome.studentName,
                        className = outcome.className.ifBlank { _uiState.value.settings.className },
                        schoolName = "ĐH Kỹ thuật Công nghiệp Thái Nguyên"
                    )

                    val msg = "Đồng bộ thành công $importedCount tiết học từ ${outcome.semesterLabel}!"
                    val initialWeekIdx = outcome.allWeeks.indexOfFirst { it.isCurrentWeek }.coerceAtLeast(0)
                    _uiState.update {
                        it.copy(
                            isSyncingPortal = false,
                            syncStatusMessage = msg,
                            hasPortalSession = tnutSyncRepo.hasActiveSession(),
                            syncedWeeks = outcome.allWeeks,
                            selectedWeekIndex = initialWeekIdx
                        )
                    }
                    emitSnackbar(msg)
                    syncAcademicData()
                    onSuccess()
                }
            }
        }
    }

    fun addSchedule(name: String, semester: String, makeActive: Boolean = true) {
        if (name.isBlank()) {
            emitSnackbar("Vui lòng nhập tên thời khóa biểu")
            return
        }
        viewModelScope.launch {
            schoolRepo.addSchedule(name, semester, makeActive)
            emitSnackbar("Đã tạo thời khóa biểu \"$name\"")
        }
    }

    fun activateSchedule(scheduleId: Long) {
        viewModelScope.launch {
            schoolRepo.activateSchedule(scheduleId)
            emitSnackbar("Đã chuyển đổi thời khóa biểu đang dùng")
        }
    }

    fun deleteSchedule(schedule: Schedule) {
        viewModelScope.launch {
            if (_uiState.value.schedules.size <= 1) {
                emitSnackbar("Cần giữ lại ít nhất một thời khóa biểu")
                return@launch
            }
            schoolRepo.deleteSchedule(schedule)
            emitSnackbar("Đã xóa thời khóa biểu \"${schedule.name}\"")
        }
    }

    fun saveSubject(subject: Subject) {
        if (subject.name.isBlank()) {
            emitSnackbar("Tên môn học không được để trống")
            return
        }
        viewModelScope.launch {
            schoolRepo.saveSubject(subject)
            emitSnackbar(
                if (subject.id == 0L) "Đã thêm môn học ${subject.name}"
                else "Đã cập nhật môn học ${subject.name}"
            )
        }
    }

    fun deleteSubject(subject: Subject) {
        viewModelScope.launch {
            schoolRepo.deleteSubject(subject)
            emitSnackbar("Đã xóa môn học ${subject.name}")
        }
    }

    fun saveLesson(lesson: Lesson): String? {
        if (!ScheduleLogic.isValidTimeRange(lesson.startTime, lesson.endTime)) {
            return "Giờ kết thúc phải sau giờ bắt đầu (định dạng HH:mm)"
        }
        val conflict = ScheduleLogic.hasConflict(lesson, _uiState.value.lessons)
        if (conflict != null) {
            val conflictSubject = _uiState.value.subjects.firstOrNull { it.id == conflict.subjectId }?.name ?: "tiết khác"
            return "Trùng lịch với $conflictSubject (${conflict.startTime} - ${conflict.endTime}) cùng ngày!"
        }
        viewModelScope.launch {
            schoolRepo.saveLesson(lesson)
            emitSnackbar(if (lesson.id == 0L) "Đã thêm tiết học mới" else "Đã cập nhật tiết học")
        }
        return null
    }

    fun saveExamMark(lesson: Lesson) {
        viewModelScope.launch {
            schoolRepo.saveLesson(lesson)
            emitSnackbar("Đã lưu đánh dấu kiểm tra")
        }
    }

    fun deleteLesson(lessonId: Long) {
        viewModelScope.launch {
            schoolRepo.deleteLessonById(lessonId)
            emitSnackbar("Đã xóa tiết học")
        }
    }

    fun updateProfile(studentName: String, className: String, schoolName: String) {
        viewModelScope.launch {
            prefsRepo.updateProfile(studentName, className, schoolName)
            emitSnackbar("Đã lưu thông tin học sinh")
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.updateThemeMode(mode) }
    }

    fun updateNotifications(enabled: Boolean, minutesBefore: Int) {
        viewModelScope.launch {
            prefsRepo.updateNotifications(enabled, minutesBefore)
            ReminderScheduler.schedulePeriodicReminders(app, enabled)
            emitSnackbar(
                if (enabled) "Đã bật thông báo (trước $minutesBefore phút)"
                else "Đã tắt thông báo nhắc lịch"
            )
        }
    }

    fun updateShowSunday(show: Boolean) {
        viewModelScope.launch { prefsRepo.updateShowSunday(show) }
    }

    fun updateTimeConfig(
        morningStart: String,
        afternoonStart: String,
        periodDuration: Int,
        breakDuration: Int
    ) {
        viewModelScope.launch {
            prefsRepo.updateTimeConfig(morningStart, afternoonStart, periodDuration, breakDuration)
            emitSnackbar("Đã cập nhật khung giờ học")
        }
    }

    fun updateAlternatingWeeks(enabled: Boolean, parity: WeekParity) {
        viewModelScope.launch {
            prefsRepo.updateAlternatingWeeks(enabled, parity)
            emitSnackbar("Đã cập nhật cấu hình tuần học luân phiên")
        }
    }

    fun createBackupFile(onReady: (File) -> Unit) {
        viewModelScope.launch {
            runCatching { backupRepo.writeBackupToFile() }
                .onSuccess { file ->
                    emitSnackbar("Đã tạo tệp sao lưu JSON")
                    onReady(file)
                }
                .onFailure {
                    emitSnackbar("Không thể tạo bản sao lưu: ${it.localizedMessage}")
                }
        }
    }

    fun restoreFromJsonText(rawJson: String) {
        viewModelScope.launch {
            backupRepo.restoreFromJson(rawJson)
                .onSuccess { count -> emitSnackbar("Khôi phục thành công ($count tiết học)") }
                .onFailure { emitSnackbar("Lỗi khôi phục JSON: ${it.localizedMessage}") }
        }
    }

    fun attemptSchoolSync() {
        viewModelScope.launch {
            val result = syncDataSource.fetchLatestTimetable(
                schoolCode = _uiState.value.settings.schoolName,
                classCode = _uiState.value.settings.className
            )
            val msg = when (result) {
                is SyncResult.Success -> "Đã đồng bộ thành công."
                is SyncResult.NotConfigured -> result.message
                is SyncResult.Error -> "Lỗi đồng bộ: ${result.message}"
            }
            _uiState.update { it.copy(syncStatusMessage = msg) }
            emitSnackbar(msg)
        }
    }

    fun buildReminderFeed(): List<ReminderNotificationItem> {
        val state = _uiState.value
        val items = mutableListOf<ReminderNotificationItem>()
        val today = state.todayLessons
        val next = ScheduleLogic.findNextLesson(today, state.nowTime)
        val remindMins = state.settings.reminderMinutesBefore

        if (next != null) {
            items.add(
                ReminderNotificationItem(
                    id = "next_${next.lesson.id}",
                    title = "Sắp bắt đầu: ${next.subject.name}",
                    message = "Tiết ${next.lesson.periodNumber} lúc ${next.lesson.startTime} tại ${next.lesson.room} (${next.lesson.teacher})",
                    category = NotificationCategory.NEXT_PERIOD,
                    timeLabel = "Trước $remindMins phút",
                    lessonId = next.lesson.id
                )
            )
            if (next.subject.suppliesNote.isNotBlank()) {
                items.add(
                    ReminderNotificationItem(
                        id = "supplies_${next.lesson.id}",
                        title = "Chuẩn bị dụng cụ: ${next.subject.name}",
                        message = next.subject.suppliesNote,
                        category = NotificationCategory.SUPPLIES_REMINDER,
                        timeLabel = "Hôm nay",
                        lessonId = next.lesson.id
                    )
                )
            }
        }

        state.visibleLessons.filter { it.lesson.isExam }.forEach { exam ->
            items.add(
                ReminderNotificationItem(
                    id = "exam_${exam.lesson.id}",
                    title = "Lịch kiểm tra: ${exam.subject.name}",
                    message = "${ScheduleLogic.dayName(exam.lesson.dayOfWeek)}, Tiết ${exam.lesson.periodNumber} (${exam.lesson.startTime}). ${exam.lesson.examNote}",
                    category = NotificationCategory.EXAM_REMINDER,
                    timeLabel = ScheduleLogic.shortDayName(exam.lesson.dayOfWeek),
                    lessonId = exam.lesson.id
                )
            )
        }

        return items
    }

    fun clearAllLocalDataAndLogout(onCleared: () -> Unit) {
        viewModelScope.launch {
            schoolRepo.clearAllLocalData()
            prefsRepo.updateProfile(
                studentName = "Sinh viên",
                className = "Chưa đồng bộ",
                schoolName = "ĐH Kỹ thuật Công nghiệp Thái Nguyên"
            )
            runCatching {
                val cm = android.webkit.CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
                android.webkit.WebStorage.getInstance().deleteAllData()
            }
            runCatching {
                java.io.File(app.filesDir, "backups").deleteRecursively()
                java.io.File(app.cacheDir, "exports").deleteRecursively()
                app.getSharedPreferences("schooltime_sent_reminders", android.content.Context.MODE_PRIVATE).edit().clear().apply()
                app.getSharedPreferences("schooltime_announcement_prefs", android.content.Context.MODE_PRIVATE).edit().clear().apply()
            }
            runCatching {
                androidx.core.app.NotificationManagerCompat.from(app).cancelAll()
                androidx.work.WorkManager.getInstance(app).cancelAllWork()
                if (_uiState.value.settings.notificationsEnabled) {
                    ReminderScheduler.schedulePeriodicReminders(app, true)
                }
            }
            tnutSyncRepo.clearSession()
            _uiState.update {
                it.copy(
                    syncStatusMessage = null,
                    academicStatusMessage = null,
                    academicSemesters = emptyList(),
                    gradesBySemester = emptyList(),
                    selectedGradeSemesterCode = null,
                    examItems = emptyList(),
                    selectedExamSemesterCode = null,
                    examNote = "",
                    hasPortalSession = false,
                    tuitionSummary = null,
                    syncedWeeks = emptyList(),
                    selectedWeekIndex = 0
                )
            }
            emitSnackbar("Đã xóa toàn bộ dữ liệu cục bộ và phiên đăng nhập trên thiết bị.")
            onCleared()
        }
    }

    fun refreshAllWithSession(onNeedLogin: () -> Unit = {}) {
        if (!tnutSyncRepo.hasActiveSession()) {
            onNeedLogin()
            return
        }
        if (_uiState.value.isSyncingPortal || _uiState.value.isLoadingAcademic) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingPortal = true,
                    syncStatusMessage = "Đang cập nhật TKB, lịch thi và bảng điểm..."
                )
            }
            when (val res = tnutSyncRepo.refreshTimetableWithSession()) {
                is TnutAuthSyncResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSyncingPortal = false,
                            syncStatusMessage = res.message,
                            hasPortalSession = tnutSyncRepo.hasActiveSession()
                        )
                    }
                    emitSnackbar(res.message)
                }
                is TnutAuthSyncResult.Success -> {
                    val outcome = res.outcome
                    if (outcome.lessons.isNotEmpty()) {
                        schoolRepo.replaceSyncedScheduleTransaction(
                            name = "TNUT • ${outcome.weekLabel.substringBefore(" [")}",
                            semester = outcome.semesterLabel,
                            incomingLessons = outcome.lessons,
                            palette = TimeSlotConfig.subjectColorPalette
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isSyncingPortal = false,
                            syncStatusMessage = "Đã cập nhật thời khóa biểu mới nhất.",
                            hasPortalSession = true,
                            syncedWeeks = outcome.allWeeks,
                            selectedWeekIndex = outcome.allWeeks.indexOfFirst { w -> w.isCurrentWeek }.coerceAtLeast(0)
                        )
                    }
                    syncAcademicData(successToast = "Đã cập nhật tất cả (TKB, Lịch thi, Điểm, Học phí)!")
                }
            }
        }
    }

    fun syncAcademicData(
        username: String? = null,
        password: String? = null,
        successToast: String = "Đã cập nhật bảng điểm và lịch thi từ TNUT Portal."
    ) {
        if (_uiState.value.isLoadingAcademic) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingAcademic = true,
                    academicStatusMessage = "Đang đồng bộ điểm & lịch thi từ portal.tnut.edu.vn..."
                )
            }
            when (
                val result = tnutSyncRepo.fetchAcademicData(
                    username = username,
                    password = password,
                    isMidtermExam = false
                )
            ) {
                is TnutAcademicResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAcademic = false,
                            academicStatusMessage = result.message,
                            hasPortalSession = tnutSyncRepo.hasActiveSession()
                        )
                    }
                    emitSnackbar(result.message)
                }
                is TnutAcademicResult.Success -> {
                    val data = result.outcome
                    val defaultGradeSem = data.gradesBySemester
                        .firstOrNull { sg -> sg.subjects.any { it.finalScore10Text.isNotBlank() || it.midtermScoreText.isNotBlank() } }
                        ?.semesterCode
                        ?: data.gradesBySemester.firstOrNull()?.semesterCode

                    _uiState.update {
                        it.copy(
                            isLoadingAcademic = false,
                            academicStatusMessage = "Đã đồng bộ ${data.gradesBySemester.size} học kỳ & ${data.exams.size} môn thi.",
                            academicSemesters = data.semesters,
                            gradesBySemester = data.gradesBySemester,
                            selectedGradeSemesterCode = defaultGradeSem,
                            examItems = data.exams,
                            selectedExamSemesterCode = data.selectedExamSemesterCode,
                            examNote = data.examNote,
                            hasPortalSession = true,
                            tuitionSummary = data.tuitionSummary
                        )
                    }
                    emitSnackbar(successToast)
                }
            }
        }
    }

    fun selectTimetableWeek(index: Int) {
        val count = _uiState.value.syncedWeeks.size
        if (count == 0) return
        _uiState.update { it.copy(selectedWeekIndex = index.coerceIn(0, count - 1)) }
    }

    fun selectGradeSemester(semesterCode: Int) {
        _uiState.update { it.copy(selectedGradeSemesterCode = semesterCode) }
    }

    fun selectExamFilter(semesterCode: Int, isMidterm: Boolean) {
        _uiState.update {
            it.copy(
                selectedExamSemesterCode = semesterCode,
                examIsMidterm = isMidterm
            )
        }
        if (!tnutSyncRepo.hasActiveSession()) {
            emitSnackbar("Vui lòng đăng nhập TNUT để tải lịch thi học kỳ đã chọn.")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingAcademic = true,
                    academicStatusMessage = "Đang tải lịch thi học kỳ $semesterCode..."
                )
            }
            when (val res = tnutSyncRepo.fetchExamsForSemester(semesterCode, isMidterm)) {
                is TnutExamResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAcademic = false,
                            academicStatusMessage = res.message,
                            hasPortalSession = if (res.tokenExpired) false else it.hasPortalSession
                        )
                    }
                    emitSnackbar(res.message)
                }
                is TnutExamResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAcademic = false,
                            academicStatusMessage = null,
                            examItems = res.exams,
                            selectedExamSemesterCode = res.semesterCode,
                            examNote = res.note
                        )
                    }
                }
            }
        }
    }

    fun emitSnackbar(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(message)
        }
    }

    private data class CombinedData(
        val settings: UserSettings,
        val schedules: List<Schedule>,
        val activeSchedule: Schedule?,
        val subjects: List<Subject>,
        val lessons: List<Lesson>,
        val joined: List<LessonWithSubject>
    )
}

class MainViewModelFactory(
    private val app: Application,
    private val schoolRepo: SchoolRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val backupRepo: BackupRepository,
    private val syncDataSource: SchoolSyncDataSource
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(app, schoolRepo, prefsRepo, backupRepo, syncDataSource) as T
    }
}
