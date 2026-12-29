package com.schooltime.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Room
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.schooltime.app.domain.model.Lesson
import com.schooltime.app.domain.model.LessonWithSubject
import com.schooltime.app.domain.util.ScheduleLogic
import com.schooltime.app.ui.components.ConfirmDeleteDialog
import com.schooltime.app.ui.components.EmptyStateView
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonDetailScreen(
    lessonId: Long,
    uiState: SchoolTimeUiState,
    onBack: () -> Unit,
    onUpdateLesson: (Lesson) -> String?,
    onSaveExamMark: (Lesson) -> Unit = { onUpdateLesson(it) },
    onDeleteLesson: (Long) -> Unit
) {
    val item = uiState.lessonsWithSubject.firstOrNull { it.lesson.id == lessonId }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chi tiết tiết học") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (item == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = "Không tìm thấy tiết học",
                    subtitle = "Tiết học này có thể đã bị xóa hoặc thuộc thời khóa biểu khác."
                )
            }
            return@Scaffold
        }

        val subjectColor = Color(item.subject.colorHex)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Color Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(subjectColor, subjectColor.copy(alpha = 0.78f))
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${item.lesson.session.label} • Tiết ${item.lesson.periodNumber}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Text(
                            text = item.subject.name,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${item.lesson.startTime} - ${item.lesson.endTime}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.94f)
                        )
                    }
                }
            }

            // Detail Information Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DetailRow(Icons.Rounded.Person, "Giáo viên", item.lesson.teacher.ifBlank { "Chưa cập nhật" })
                    DetailRow(Icons.Rounded.Room, "Phòng học", item.lesson.room.ifBlank { "Chưa cập nhật" })
                    DetailRow(Icons.Rounded.CalendarToday, "Ngày học", ScheduleLogic.dayName(item.lesson.dayOfWeek))
                    DetailRow(Icons.Rounded.AccessTime, "Thời gian", "${item.lesson.startTime} – ${item.lesson.endTime}")
                    DetailRow(Icons.Rounded.School, "Tuần áp dụng", item.lesson.weekParity.label)
                    DetailRow(
                        Icons.Rounded.Notes,
                        "Ghi chú",
                        item.lesson.note.ifBlank { "Không có ghi chú" }
                    )
                    if (item.subject.suppliesNote.isNotBlank()) {
                        DetailRow(Icons.Rounded.Notes, "Dụng cụ cần mang", item.subject.suppliesNote)
                    }
                    if (item.lesson.isExam) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Lịch kiểm tra",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = item.lesson.examNote.ifBlank { "Có bài kiểm tra trong tiết học này" },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            val isSyncedSchedule = item.lesson.source == "PORTAL" ||
                uiState.schedules
                    .firstOrNull { it.id == item.lesson.scheduleId }
                    ?.name?.startsWith("TNUT") == true

            if (isSyncedSchedule) {
                var isExamChecked by remember(item.lesson.id, item.lesson.isExam) { mutableStateOf(item.lesson.isExam) }
                var examNoteDraft by remember(item.lesson.id, item.lesson.examNote) { mutableStateOf(item.lesson.examNote) }
                var savedNotice by remember(item.lesson.id) { mutableStateOf(false) }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Tiết học đồng bộ từ TNUT (không chỉnh sửa/xóa)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Đánh dấu tiết có thể kiểm tra",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Bật để tự nhắc chuẩn bị bài cho tiết này",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isExamChecked,
                                onCheckedChange = {
                                    isExamChecked = it
                                    savedNotice = false
                                }
                            )
                        }

                        if (isExamChecked) {
                            OutlinedTextField(
                                value = examNoteDraft,
                                onValueChange = {
                                    examNoteDraft = it
                                    savedNotice = false
                                },
                                label = { Text("Ghi chú kiểm tra (tùy chọn)") },
                                placeholder = { Text("VD: Kiểm tra 15 phút, mang máy tính...") },
                                singleLine = false,
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                onSaveExamMark(
                                    item.lesson.copy(
                                        isExam = isExamChecked,
                                        examNote = if (isExamChecked) examNoteDraft.trim() else ""
                                    )
                                )
                                savedNotice = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(if (savedNotice) "Đã lưu đánh dấu" else "Lưu đánh dấu")
                        }
                    }
                }
            } else {
                // Actions (chỉ cho phép chỉnh sửa / xóa với TKB tự thêm)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Chỉnh sửa")
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Xóa tiết")
                    }
                }
            }
        }
    }

    val isSyncedItem = item != null && (
        item.lesson.source == "PORTAL" ||
            uiState.schedules.firstOrNull { it.id == item.lesson.scheduleId }?.name?.startsWith("TNUT") == true
        )

    if (showDeleteDialog && item != null && !isSyncedItem) {
        ConfirmDeleteDialog(
            title = "Xóa tiết học?",
            message = "Bạn có chắc muốn xóa tiết ${item.subject.name} (${ScheduleLogic.dayName(item.lesson.dayOfWeek)}, Tiết ${item.lesson.periodNumber})?",
            onConfirm = {
                showDeleteDialog = false
                onDeleteLesson(item.lesson.id)
                onBack()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showEditDialog && item != null && !isSyncedItem) {
        LessonEditorDialog(
            subjects = uiState.subjects,
            scheduleId = item.lesson.scheduleId,
            existingLesson = item.lesson,
            settings = uiState.settings,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                val error = onUpdateLesson(updated)
                if (error == null) showEditDialog = false
                error
            }
        )
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
