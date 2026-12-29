package com.schooltime.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.schooltime.app.domain.model.LessonSession
import com.schooltime.app.domain.model.LessonWithSubject
import com.schooltime.app.domain.util.ScheduleLogic
import com.schooltime.app.ui.components.EmptyStateView
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState
import java.time.format.DateTimeFormatter
import java.time.LocalDate

@Composable
fun WeeklyTimetableScreen(
    uiState: SchoolTimeUiState,
    onSelectDay: (Int) -> Unit,
    onSelectWeek: (Int) -> Unit = {},
    onResetToday: () -> Unit,
    onLessonClick: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSessionFilter by remember { mutableStateOf<LessonSession?>(null) }

    val days = if (uiState.settings.showSunday) (1..7).toList() else (1..6).toList()
    val todayDow = uiState.todayDate.dayOfWeek.value

    val selectedWeek = uiState.syncedWeeks.getOrNull(uiState.selectedWeekIndex)
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("dd/MM") }
    val selectedWeekStartDate: LocalDate? = remember(selectedWeek?.startDateText) {
        parseFlexibleDate(selectedWeek?.startDateText)
    }
    val isViewingOtherWeek = selectedWeek != null && uiState.syncedWeeks.size > 1 && !selectedWeek.isCurrentWeek
    val baseDayLessons = if (selectedWeek != null && uiState.syncedWeeks.size > 1 && !selectedWeek.isCurrentWeek) {
        selectedWeek.lessons
            .filter { it.dayOfWeek == uiState.selectedDayOfWeek }
            .sortedBy { it.startPeriod }
            .mapIndexed { idx, p ->
                LessonWithSubject(
                    lesson = com.schooltime.app.domain.model.Lesson(
                        id = -1000L - idx,
                        scheduleId = uiState.activeSchedule?.id ?: 0L,
                        subjectId = -1L,
                        dayOfWeek = p.dayOfWeek,
                        periodNumber = p.startPeriod.coerceIn(1, 12),
                        session = if (p.isMorning) LessonSession.MORNING else LessonSession.AFTERNOON,
                        startTime = p.startTime,
                        endTime = p.endTime,
                        room = p.room,
                        teacher = p.teacher,
                        note = p.note
                    ),
                    subject = com.schooltime.app.domain.model.Subject(
                        id = -1L,
                        name = p.subjectName,
                        defaultTeacher = p.teacher,
                        defaultRoom = p.room,
                        colorHex = com.schooltime.app.domain.model.TimeSlotConfig.subjectColorPalette[
                            idx % com.schooltime.app.domain.model.TimeSlotConfig.subjectColorPalette.size
                        ]
                    )
                )
            }
    } else {
        uiState.lessonsForDay(uiState.selectedDayOfWeek)
    }
    val dayLessons = baseDayLessons
        .filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.subject.name.contains(searchQuery, ignoreCase = true) ||
                item.lesson.teacher.contains(searchQuery, ignoreCase = true) ||
                item.lesson.room.contains(searchQuery, ignoreCase = true)
            val matchesSession = selectedSessionFilter == null || item.lesson.session == selectedSessionFilter
            matchesQuery && matchesSession
        }

    val morningLessons = dayLessons.filter { it.lesson.session == LessonSession.MORNING }
    val afternoonLessons = dayLessons.filter { it.lesson.session == LessonSession.AFTERNOON }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Back to Today button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Thời khóa biểu tuần",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.activeSchedule?.name ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable { onResetToday() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MyLocation,
                            contentDescription = "Quay về hôm nay",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Hôm nay",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Week Selector Row (to browse full semester timetable)
        if (uiState.syncedWeeks.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.syncedWeeks.forEachIndexed { idx, w ->
                        FilterChip(
                            selected = idx == uiState.selectedWeekIndex,
                            onClick = { onSelectWeek(idx) },
                            label = {
                                val shortLabel = w.weekLabel.substringBefore(" [").ifBlank { "Tuần ${idx + 1}" }
                                val suffix = when {
                                    w.isCurrentWeek -> " (nay)"
                                    w.lessons.isEmpty() -> " (nghỉ)"
                                    else -> ""
                                }
                                Text("$shortLabel$suffix", maxLines = 1)
                            }
                        )
                    }
                }
                val activeWeek = uiState.syncedWeeks.getOrNull(uiState.selectedWeekIndex)
                if (activeWeek != null) {
                    val rangeText = when {
                        activeWeek.startDateText.isNotBlank() && activeWeek.endDateText.isNotBlank() ->
                            "${activeWeek.weekLabel.substringBefore(" [")} • từ ${activeWeek.startDateText} đến ${activeWeek.endDateText}"
                        else -> activeWeek.weekLabel
                    }
                    val statusBadge = if (activeWeek.lessons.isEmpty()) "Nghỉ cả tuần" else "${activeWeek.lessons.size} tiết"
                    val badgeColor = if (activeWeek.lessons.isEmpty()) Color(0xFF059669) else MaterialTheme.colorScheme.primary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rangeText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = statusBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // Day Selector Row (Mon - Sat / Sun)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                days.forEach { day ->
                    val isSelected = uiState.selectedDayOfWeek == day
                    val isToday = day == todayDow && !isViewingOtherWeek
                    val count = if (isViewingOtherWeek && selectedWeek != null) {
                        selectedWeek.lessons.count { it.dayOfWeek == day }
                    } else {
                        uiState.lessonsForDay(day).size
                    }
                    val dateLabel = selectedWeekStartDate?.plusDays((day - 1).toLong())?.format(shortDateFmt)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                        shadowElevation = if (isSelected) 4.dp else 1.dp,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { onSelectDay(day) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = ScheduleLogic.shortDayName(day),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            if (dateLabel != null) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.88f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$count tiết",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White.copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm môn học, giáo viên, phòng...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Session Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedSessionFilter == null,
                    onClick = { selectedSessionFilter = null },
                    label = { Text("Tất cả") }
                )
                FilterChip(
                    selected = selectedSessionFilter == LessonSession.MORNING,
                    onClick = {
                        selectedSessionFilter = if (selectedSessionFilter == LessonSession.MORNING) null else LessonSession.MORNING
                    },
                    label = { Text("Buổi sáng") }
                )
                FilterChip(
                    selected = selectedSessionFilter == LessonSession.AFTERNOON,
                    onClick = {
                        selectedSessionFilter = if (selectedSessionFilter == LessonSession.AFTERNOON) null else LessonSession.AFTERNOON
                    },
                    label = { Text("Buổi chiều") }
                )
            }
        }

        if (dayLessons.isEmpty()) {
            val isWholeWeekHoliday = selectedWeek != null && selectedWeek.lessons.isEmpty()
            item {
                EmptyStateView(
                    title = if (isWholeWeekHoliday) "Nghỉ cả tuần!" else "Không có tiết học",
                    subtitle = if (isWholeWeekHoliday) {
                        val range = if (selectedWeek!!.startDateText.isNotBlank() && selectedWeek.endDateText.isNotBlank()) {
                            " (${selectedWeek.startDateText} – ${selectedWeek.endDateText})"
                        } else ""
                        "Tuần này$range bạn không có lịch học nào."
                    } else {
                        "${ScheduleLogic.dayName(uiState.selectedDayOfWeek)} hiện chưa có tiết học nào phù hợp."
                    }
                )
            }
        } else {
            if (morningLessons.isNotEmpty()) {
                item {
                    SessionHeader(
                        title = "Buổi sáng",
                        count = morningLessons.size,
                        isMorning = true
                    )
                }
                items(morningLessons, key = { "m_${it.lesson.id}" }) { item ->
                    TimetableLessonCard(item = item, onClick = { onLessonClick(item.lesson.id) })
                }
            }

            if (afternoonLessons.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SessionHeader(
                        title = "Buổi chiều",
                        count = afternoonLessons.size,
                        isMorning = false
                    )
                }
                items(afternoonLessons, key = { "a_${it.lesson.id}" }) { item ->
                    TimetableLessonCard(item = item, onClick = { onLessonClick(item.lesson.id) })
                }
            }
        }
    }
}

@Composable
private fun SessionHeader(
    title: String,
    count: Int,
    isMorning: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(
            imageVector = if (isMorning) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
            contentDescription = null,
            tint = if (isMorning) Color(0xFFF59E0B) else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "$title ($count tiết)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TimetableLessonCard(
    item: LessonWithSubject,
    onClick: () -> Unit
) {
    val subjectColor = Color(item.subject.colorHex)
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Color accent strip
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(50))
                    .background(subjectColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.subject.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.lesson.isExam) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Kiểm tra",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${item.lesson.teacher}  •  ${item.lesson.room}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = subjectColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Tiết ${item.lesson.periodNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = subjectColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${item.lesson.startTime} - ${item.lesson.endTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun parseFlexibleDate(raw: String?): LocalDate? {
    val s = raw?.trim().orEmpty()
    if (s.isBlank()) return null
    val formatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("ddMMyyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE
    )
    for (fmt in formatters) {
        runCatching { return LocalDate.parse(s.take(10), fmt) }
    }
    return null
}
