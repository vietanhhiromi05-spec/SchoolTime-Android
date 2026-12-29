package com.schooltime.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonSession
import com.schooltime.app.domain.model.Schedule
import com.schooltime.app.domain.model.Subject
import com.schooltime.app.domain.model.TimeSlotConfig
import com.schooltime.app.domain.model.UserSettings
import com.schooltime.app.domain.model.WeekParity
import com.schooltime.app.domain.util.ScheduleLogic
import com.schooltime.app.ui.components.ConfirmDeleteDialog
import com.schooltime.app.ui.components.EmptyStateView
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState

@Composable
fun ManageScheduleScreen(
    uiState: SchoolTimeUiState,
    onAddSchedule: (String, String) -> Unit,
    onActivateSchedule: (Long) -> Unit,
    onDeleteSchedule: (Schedule) -> Unit,
    onSaveSubject: (Subject) -> Unit,
    onDeleteSubject: (Subject) -> Unit,
    onSaveLesson: (Lesson) -> String?,
    onDeleteLesson: (Long) -> Unit,
    onLessonClick: (Long) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddLessonDialog by remember { mutableStateOf(false) }
    var showSubjectDialog by remember { mutableStateOf<Subject?>(null) }
    var showNewSubjectDialog by remember { mutableStateOf(false) }
    var showNewScheduleDialog by remember { mutableStateOf(false) }
    var pendingDeleteSubject by remember { mutableStateOf<Subject?>(null) }
    var pendingDeleteSchedule by remember { mutableStateOf<Schedule?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
        ) {
            Text(
                text = "Quản lý lịch học",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Quản lý thời khóa biểu, môn học và kiểm tra trùng lịch",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Tiết học (${uiState.lessons.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Môn học (${uiState.subjects.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("TKB (${uiState.schedules.size})") }
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showAddLessonDialog = true },
                            enabled = uiState.activeSchedule != null && uiState.subjects.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Thêm tiết học mới")
                        }
                    }

                    if (uiState.lessonsWithSubject.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "Chưa có tiết học",
                                subtitle = "Nhấn nút Thêm tiết học mới để bắt đầu sắp xếp lịch học."
                            )
                        }
                    } else {
                        items(
                            uiState.lessonsWithSubject.sortedWith(
                                compareBy({ it.lesson.dayOfWeek }, { it.lesson.session }, { it.lesson.periodNumber })
                            ),
                            key = { it.lesson.id }
                        ) { item ->
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLessonClick(item.lesson.id) },
                                cornerRadius = 16.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(item.subject.colorHex))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.subject.name} • Tiết ${item.lesson.periodNumber}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${ScheduleLogic.dayName(item.lesson.dayOfWeek)} (${item.lesson.session.label}) • ${item.lesson.startTime}-${item.lesson.endTime}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${item.lesson.room} • ${item.lesson.teacher}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    val isSyncedLesson = item.lesson.source == "PORTAL" ||
                                        uiState.activeSchedule?.name?.startsWith("TNUT") == true
                                    if (isSyncedLesson) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = "Tiết đồng bộ từ TNUT (không thể xóa)",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    } else {
                                        IconButton(onClick = { onDeleteLesson(item.lesson.id) }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Xóa",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showNewSubjectDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Thêm môn học mới")
                        }
                    }
                    items(uiState.subjects, key = { it.id }) { subject ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(subject.colorHex))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subject.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${subject.defaultTeacher.ifBlank { "Chưa rõ GV" }} • ${subject.defaultRoom.ifBlank { "Chưa rõ phòng" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { showSubjectDialog = subject }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Sửa")
                                }
                                IconButton(onClick = { pendingDeleteSubject = subject }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Xóa",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showNewScheduleDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tạo thời khóa biểu mới")
                        }
                    }
                    items(uiState.schedules, key = { it.id }) { schedule ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onActivateSchedule(schedule.id) },
                            cornerRadius = 16.dp,
                            borderColor = if (schedule.isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (schedule.isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = schedule.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (schedule.isActive) "Đang sử dụng • ${schedule.semester}"
                                        else schedule.semester.ifBlank { "Nhấn để kích hoạt" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (schedule.isActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val isSynced = schedule.name.startsWith("TNUT")
                                if (isSynced) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = "TKB đồng bộ từ TNUT (không thể xóa)",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                } else {
                                    IconButton(onClick = { pendingDeleteSchedule = schedule }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Xóa",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLessonDialog && uiState.activeSchedule != null) {
        LessonEditorDialog(
            subjects = uiState.subjects,
            scheduleId = uiState.activeSchedule.id,
            existingLesson = null,
            settings = uiState.settings,
            onDismiss = { showAddLessonDialog = false },
            onSave = { lesson ->
                val err = onSaveLesson(lesson)
                if (err == null) showAddLessonDialog = false
                err
            }
        )
    }

    if (showNewSubjectDialog || showSubjectDialog != null) {
        SubjectEditorDialog(
            existing = showSubjectDialog,
            onDismiss = {
                showNewSubjectDialog = false
                showSubjectDialog = null
            },
            onSave = { subject ->
                onSaveSubject(subject)
                showNewSubjectDialog = false
                showSubjectDialog = null
            }
        )
    }

    if (showNewScheduleDialog) {
        NewScheduleDialog(
            onDismiss = { showNewScheduleDialog = false },
            onCreate = { name, sem ->
                onAddSchedule(name, sem)
                showNewScheduleDialog = false
            }
        )
    }

    pendingDeleteSubject?.let { subject ->
        ConfirmDeleteDialog(
            title = "Xóa môn học?",
            message = "Xóa môn \"${subject.name}\" cũng sẽ xóa tất cả tiết học liên quan.",
            onConfirm = {
                onDeleteSubject(subject)
                pendingDeleteSubject = null
            },
            onDismiss = { pendingDeleteSubject = null }
        )
    }

    pendingDeleteSchedule?.let { schedule ->
        ConfirmDeleteDialog(
            title = "Xóa thời khóa biểu?",
            message = "Bạn có chắc muốn xóa \"${schedule.name}\"?",
            onConfirm = {
                onDeleteSchedule(schedule)
                pendingDeleteSchedule = null
            },
            onDismiss = { pendingDeleteSchedule = null }
        )
    }
}

@Composable
fun LessonEditorDialog(
    subjects: List<Subject>,
    scheduleId: Long,
    existingLesson: Lesson?,
    settings: UserSettings,
    onDismiss: () -> Unit,
    onSave: (Lesson) -> String?
) {
    val initialSubject = existingLesson?.let { l -> subjects.firstOrNull { it.id == l.subjectId } }
        ?: subjects.firstOrNull()

    val defaultSlots = remember(settings) {
        TimeSlotConfig.buildSlots(
            settings.morningStartTime,
            settings.afternoonStartTime,
            settings.periodDurationMinutes,
            settings.breakDurationMinutes
        )
    }
    val initialSlot = defaultSlots.firstOrNull {
        it.session == (existingLesson?.session ?: LessonSession.MORNING) &&
            it.periodNumber == (existingLesson?.periodNumber ?: 1)
    }

    var selectedSubjectId by remember { mutableLongStateOf(initialSubject?.id ?: 0L) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var dayOfWeek by remember { mutableIntStateOf(existingLesson?.dayOfWeek ?: 1) }
    var session by remember { mutableStateOf(existingLesson?.session ?: LessonSession.MORNING) }
    var periodNumber by remember { mutableIntStateOf(existingLesson?.periodNumber ?: 1) }
    var teacher by remember { mutableStateOf(existingLesson?.teacher ?: initialSubject?.defaultTeacher.orEmpty()) }
    var room by remember { mutableStateOf(existingLesson?.room ?: initialSubject?.defaultRoom.orEmpty()) }
    var startTime by remember { mutableStateOf(existingLesson?.startTime ?: initialSlot?.startTime ?: settings.morningStartTime) }
    var endTime by remember { mutableStateOf(existingLesson?.endTime ?: initialSlot?.endTime ?: "08:30") }
    var note by remember { mutableStateOf(existingLesson?.note.orEmpty()) }
    var weekParity by remember { mutableStateOf(existingLesson?.weekParity ?: WeekParity.ALL) }
    var isExam by remember { mutableStateOf(existingLesson?.isExam ?: false) }
    var examNote by remember { mutableStateOf(existingLesson?.examNote.orEmpty()) }
    var conflictError by remember { mutableStateOf<String?>(null) }

    val selectedSubject = subjects.firstOrNull { it.id == selectedSubjectId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingLesson == null) "Thêm tiết học" else "Chỉnh sửa tiết học") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (conflictError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = conflictError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Subject Dropdown
                Box {
                    OutlinedButton(
                        onClick = { subjectMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(selectedSubject?.name ?: "Chọn môn học")
                    }
                    DropdownMenu(
                        expanded = subjectMenuExpanded,
                        onDismissRequest = { subjectMenuExpanded = false }
                    ) {
                        subjects.forEach { subj ->
                            DropdownMenuItem(
                                text = { Text(subj.name) },
                                onClick = {
                                    selectedSubjectId = subj.id
                                    if (existingLesson == null) {
                                        teacher = subj.defaultTeacher
                                        room = subj.defaultRoom
                                    }
                                    subjectMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Day picker
                Text("Chọn ngày học", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..7).forEach { day ->
                        FilterChip(
                            selected = dayOfWeek == day,
                            onClick = { dayOfWeek = day },
                            label = { Text(ScheduleLogic.shortDayName(day)) }
                        )
                    }
                }

                // Session & Period
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = session == LessonSession.MORNING,
                        onClick = {
                            session = LessonSession.MORNING
                            defaultSlots.firstOrNull { it.session == session && it.periodNumber == periodNumber }?.let {
                                startTime = it.startTime
                                endTime = it.endTime
                            }
                        },
                        label = { Text("Sáng") }
                    )
                    FilterChip(
                        selected = session == LessonSession.AFTERNOON,
                        onClick = {
                            session = LessonSession.AFTERNOON
                            defaultSlots.firstOrNull { it.session == session && it.periodNumber == periodNumber }?.let {
                                startTime = it.startTime
                                endTime = it.endTime
                            }
                        },
                        label = { Text("Chiều") }
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..8).forEach { p ->
                        FilterChip(
                            selected = periodNumber == p,
                            onClick = {
                                periodNumber = p
                                defaultSlots.firstOrNull { it.session == session && it.periodNumber == p }?.let {
                                    startTime = it.startTime
                                    endTime = it.endTime
                                }
                            },
                            label = { Text("T$p") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Bắt đầu") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("Kết thúc") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("Giáo viên") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Phòng học") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tuần áp dụng", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WeekParity.entries.forEach { parity ->
                        FilterChip(
                            selected = weekParity == parity,
                            onClick = { weekParity = parity },
                            label = { Text(parity.label) }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isExam, onCheckedChange = { isExam = it })
                    Text("Đánh dấu là tiết kiểm tra")
                }
                if (isExam) {
                    OutlinedTextField(
                        value = examNote,
                        onValueChange = { examNote = it },
                        label = { Text("Nội dung kiểm tra") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val lesson = Lesson(
                    id = existingLesson?.id ?: 0L,
                    scheduleId = scheduleId,
                    subjectId = selectedSubjectId,
                    dayOfWeek = dayOfWeek,
                    periodNumber = periodNumber,
                    session = session,
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    room = room.trim(),
                    teacher = teacher.trim(),
                    note = note.trim(),
                    weekParity = weekParity,
                    isExam = isExam,
                    examNote = examNote.trim()
                )
                val err = onSave(lesson)
                conflictError = err
            }) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
private fun SubjectEditorDialog(
    existing: Subject?,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var teacher by remember { mutableStateOf(existing?.defaultTeacher.orEmpty()) }
    var room by remember { mutableStateOf(existing?.defaultRoom.orEmpty()) }
    var supplies by remember { mutableStateOf(existing?.suppliesNote.orEmpty()) }
    var colorHex by remember { mutableLongStateOf(existing?.colorHex ?: TimeSlotConfig.subjectColorPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Thêm môn học" else "Sửa môn học") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên môn học") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("Giáo viên mặc định") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Phòng học mặc định") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = supplies,
                    onValueChange = { supplies = it },
                    label = { Text("Dụng cụ cần chuẩn bị") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Chọn màu đại diện", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeSlotConfig.subjectColorPalette.forEach { hex ->
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        Subject(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            defaultTeacher = teacher.trim(),
                            defaultRoom = room.trim(),
                            colorHex = colorHex,
                            suppliesNote = supplies.trim()
                        )
                    )
                }
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
private fun NewScheduleDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var semester by remember { mutableStateOf("HK2") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo thời khóa biểu mới") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên thời khóa biểu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = semester,
                    onValueChange = { semester = it },
                    label = { Text("Học kỳ / Ghi chú") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name.trim(), semester.trim()) }
            ) {
                Text("Tạo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
