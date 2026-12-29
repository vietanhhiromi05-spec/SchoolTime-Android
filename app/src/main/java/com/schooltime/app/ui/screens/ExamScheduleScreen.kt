package com.schooltime.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Room
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.schooltime.app.data.remote.PortalExamItem
import com.schooltime.app.ui.components.EmptyStateView
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun ExamScheduleScreen(
    uiState: SchoolTimeUiState,
    onSyncWithCredentials: (String, String) -> Unit,
    onRefreshWithSession: () -> Unit,
    onSelectFilter: (semesterCode: Int, isMidterm: Boolean) -> Unit
) {
    var showLoginDialog by remember { mutableStateOf(false) }

    val selectedSemesterCode = uiState.selectedExamSemesterCode
        ?: uiState.academicSemesters.firstOrNull()?.code
        ?: 20262

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lịch thi",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Hình thức thi • Phòng • Ngày • Giờ thi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    IconButton(
                        onClick = {
                            if (uiState.hasPortalSession) {
                                onRefreshWithSession()
                            } else {
                                showLoginDialog = true
                            }
                        },
                        enabled = !uiState.isLoadingAcademic
                    ) {
                        if (uiState.isLoadingAcademic) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Đồng bộ lịch thi",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Semester Selector
        if (uiState.academicSemesters.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.academicSemesters.forEach { sem ->
                        val shortLabel = sem.label
                            .replace("Học kỳ ", "HK")
                            .replace(" - Năm học ", " (")
                            .let { if (it.contains("(")) "$it)" else it }
                        FilterChip(
                            selected = selectedSemesterCode == sem.code,
                            onClick = { onSelectFilter(sem.code, false) },
                            label = { Text(shortLabel, maxLines = 1) }
                        )
                    }
                }
            }
        }

        if (uiState.examNote.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.examNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (uiState.examItems.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.EventNote,
                    title = if (uiState.hasPortalSession) {
                        "Chưa có lịch thi trong học kỳ này"
                    } else {
                        "Chưa đồng bộ lịch thi"
                    },
                    subtitle = if (uiState.hasPortalSession) {
                        "Cổng TNUT chưa công bố lịch thi cho học kỳ này. Bạn có thể chọn học kỳ khác ở thanh phía trên."
                    } else {
                        "Đăng nhập tài khoản sinh viên TNUT để tải lịch thi mới nhất kèm hình thức thi, phòng, ngày và giờ thi."
                    }
                )
            }
            if (!uiState.hasPortalSession) {
                item {
                    Button(
                        onClick = { showLoginDialog = true },
                        enabled = !uiState.isLoadingAcademic,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Đăng nhập & Tải lịch thi TNUT")
                    }
                }
            }
            return@LazyColumn
        }

        items(
            items = uiState.examItems,
            key = { "${it.subjectCode}_${it.dateText}_${it.startTime}_${it.room}_${it.subjectName}" }
        ) { exam ->
            ExamCard(exam = exam, today = uiState.todayDate)
        }
    }

    if (showLoginDialog) {
        PortalQuickLoginDialog(
            title = "Đồng bộ Lịch thi & Điểm TNUT",
            onDismiss = { showLoginDialog = false },
            onSubmit = { code, pass ->
                showLoginDialog = false
                onSyncWithCredentials(code, pass)
            }
        )
    }
}

@Composable
private fun ExamCard(exam: PortalExamItem, today: LocalDate) {
    val countdown = computeExamCountdown(exam.dateText, today)
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Subject + Countdown Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exam.subjectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subMeta = buildList {
                        if (exam.subjectCode.isNotBlank()) add(exam.subjectCode)
                        if (exam.batchName.isNotBlank()) add(exam.batchName)
                    }.joinToString(" • ")
                    if (subMeta.isNotBlank()) {
                        Text(
                            text = subMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (countdown != null) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = countdown.second.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = countdown.first,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = countdown.second,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Prominent Required Info Grid: Hình thức, Phòng, Ngày, Giờ
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExamInfoRow(
                        icon = Icons.Rounded.Description,
                        label = "Hình thức thi",
                        value = exam.examFormat.ifBlank { "Chưa cập nhật" },
                        highlight = true
                    )
                    ExamInfoRow(
                        icon = Icons.Rounded.CalendarToday,
                        label = "Ngày thi",
                        value = exam.dateText.ifBlank { "Chưa cập nhật" }
                    )
                    val timeText = buildList {
                        if (exam.startTime.isNotBlank()) add(exam.startTime)
                        if (exam.durationMinutes.isNotBlank()) add("${exam.durationMinutes} phút")
                        if (exam.periodRange.isNotBlank()) add(exam.periodRange)
                    }.joinToString(" • ").ifBlank { "Chưa cập nhật" }
                    ExamInfoRow(
                        icon = Icons.Rounded.AccessTime,
                        label = "Giờ thi",
                        value = timeText
                    )
                    val roomText = buildList {
                        if (exam.room.isNotBlank()) add(exam.room)
                        if (exam.location.isNotBlank()) add(exam.location)
                    }.joinToString(" — ").ifBlank { "Chưa cập nhật" }
                    ExamInfoRow(
                        icon = Icons.Rounded.Room,
                        label = "Phòng thi",
                        value = roomText
                    )
                    if (exam.seatNumber.isNotBlank()) {
                        ExamInfoRow(
                            icon = Icons.Rounded.Badge,
                            label = "Số báo danh",
                            value = exam.seatNumber
                        )
                    }
                }
            }

            if (exam.note.isNotBlank()) {
                Text(
                    text = "Ghi chú: ${exam.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExamInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun computeExamCountdown(rawDate: String, today: LocalDate): Pair<String, Color>? {
    val clean = rawDate.trim()
    if (clean.isBlank()) return null
    val formatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("d/M/yyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE
    )
    var parsed: LocalDate? = null
    for (fmt in formatters) {
        runCatching { parsed = LocalDate.parse(clean.take(10), fmt) }
        if (parsed != null) break
    }
    val examDate = parsed ?: return null
    val diff = ChronoUnit.DAYS.between(today, examDate)
    return when {
        diff < 0 -> Pair("Đã thi", Color(0xFF64748B))
        diff == 0L -> Pair("Hôm nay", Color(0xFFDC2626))
        diff <= 3L -> Pair("Còn $diff ngày", Color(0xFFEA580C))
        else -> Pair("Còn $diff ngày", Color(0xFF2563EB))
    }
}
