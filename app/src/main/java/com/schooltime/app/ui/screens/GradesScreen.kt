package com.schooltime.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.schooltime.app.data.remote.PortalSemesterGrades
import com.schooltime.app.data.remote.PortalSubjectGrade
import com.schooltime.app.domain.util.GradeCalculator
import com.schooltime.app.domain.util.GradeTargetRequirement
import com.schooltime.app.ui.components.EmptyStateView
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState
import java.util.Locale

@Composable
fun GradesScreen(
    uiState: SchoolTimeUiState,
    onSyncWithCredentials: (String, String) -> Unit,
    onRefreshWithSession: () -> Unit,
    onSelectSemester: (Int) -> Unit
) {
    var showLoginDialog by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var calcComponentInput by remember { mutableStateOf("7.0") }
    var calcComponentWeightInput by remember { mutableStateOf("40") }
    var expandedSubjectKey by remember { mutableStateOf<String?>(null) }

    val selectedSemester: PortalSemesterGrades? = uiState.gradesBySemester
        .firstOrNull { it.semesterCode == uiState.selectedGradeSemesterCode }
        ?: uiState.gradesBySemester.firstOrNull()

    val latestCumulative = uiState.gradesBySemester.firstOrNull {
        it.cumulativeGpa4.isNotBlank() || it.cumulativeGpa10.isNotBlank()
    }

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
                        text = "Bảng điểm",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Quy chế Điều 15 TNUT • Mặc định 40% TP / 60% Thi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        IconButton(onClick = { showCalculator = !showCalculator }) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = "Tính điểm mục tiêu",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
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
                                    contentDescription = "Đồng bộ điểm",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Goal Calculator (always available offline too)
        item {
            AnimatedVisibility(visible = showCalculator) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Tính điểm thi cuối kỳ cần đạt",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = calcComponentInput,
                                onValueChange = { calcComponentInput = it },
                                label = { Text("Điểm TP (0–10)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = calcComponentWeightInput,
                                onValueChange = { calcComponentWeightInput = it },
                                label = { Text("Trọng số TP (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val tpVal = calcComponentInput.replace(",", ".").toDoubleOrNull()
                        val wTpPct = calcComponentWeightInput.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 99.0) ?: 40.0
                        val wExamPct = 100.0 - wTpPct
                        if (tpVal != null && tpVal in 0.0..10.0) {
                            Text(
                                text = "Công thức: ${wTpPct.toInt()}% TP + ${wExamPct.toInt()}% Thi (làm tròn 1 chữ số thập phân)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val reqs = GradeCalculator.calculateRequiredExamScores(
                                componentScore = tpVal,
                                componentWeight = wTpPct / 100.0,
                                examWeight = wExamPct / 100.0
                            )
                            TargetGrid(reqs)
                        } else {
                            Text(
                                text = "Nhập điểm thành phần từ 0 đến 10 để xem điểm thi tối thiểu cho từng mốc D, C, B, A, A+.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (uiState.gradesBySemester.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.School,
                    title = "Chưa có dữ liệu bảng điểm",
                    subtitle = uiState.academicStatusMessage
                        ?: "Đăng nhập tài khoản sinh viên TNUT để tải toàn bộ điểm theo từng học kỳ và tính điểm thi cần đạt."
                )
            }
            item {
                Button(
                    onClick = { showLoginDialog = true },
                    enabled = !uiState.isLoadingAcademic,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Đăng nhập & Tải bảng điểm TNUT")
                }
            }
            return@LazyColumn
        }

        // Cumulative GPA Overview Card
        if (latestCumulative != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Tổng kết tích lũy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                label = "GPA Hệ 4",
                                value = latestCumulative.cumulativeGpa4.ifBlank { "—" },
                                tint = Color(0xFF2563EB),
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "TB Hệ 10",
                                value = latestCumulative.cumulativeGpa10.ifBlank { "—" },
                                tint = Color(0xFF059669),
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "TC tích lũy",
                                value = latestCumulative.earnedCreditsTotal.ifBlank { "—" },
                                tint = Color(0xFF7C3AED),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Semester Selector Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.gradesBySemester.forEach { sem ->
                    val shortLabel = sem.semesterLabel
                        .replace("Học kỳ ", "HK")
                        .replace(" - Năm học ", " (")
                        .let { if (it.contains("(")) "$it)" else it }
                    FilterChip(
                        selected = selectedSemester?.semesterCode == sem.semesterCode,
                        onClick = { onSelectSemester(sem.semesterCode) },
                        label = { Text(shortLabel, maxLines = 1) }
                    )
                }
            }
        }

        // Selected Semester Summary Card
        if (selectedSemester != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedSemester.semesterLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmallMetaPill("ĐTB HK (4): ${selectedSemester.gpa4.ifBlank { "—" }}")
                            SmallMetaPill("ĐTB HK (10): ${selectedSemester.gpa10.ifBlank { "—" }}")
                            SmallMetaPill("TC đạt: ${selectedSemester.earnedCreditsSemester.ifBlank { "—" }}")
                        }
                        val rlParts = buildList {
                            if (selectedSemester.conductScore.isNotBlank()) {
                                add("Rèn luyện: ${selectedSemester.conductScore}${if (selectedSemester.conductRank.isNotBlank()) " (${selectedSemester.conductRank})" else ""}")
                            }
                            if (selectedSemester.academicStanding.isNotBlank()) {
                                add("Xếp loại: ${selectedSemester.academicStanding}")
                            }
                        }
                        if (rlParts.isNotEmpty()) {
                            Text(
                                text = rlParts.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedSemester.warningMessage.isNotBlank()) {
                            Text(
                                text = "Cảnh báo: ${selectedSemester.warningMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDC2626),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Subject Grade Cards
            items(
                items = selectedSemester.subjects,
                key = { "${selectedSemester.semesterCode}_${it.subjectCode}_${it.groupName}_${it.subjectName}" }
            ) { subject ->
                val itemKey = "${selectedSemester.semesterCode}_${subject.subjectCode}_${subject.groupName}_${subject.subjectName}"
                val isExpanded = expandedSubjectKey == itemKey
                SubjectGradeCard(
                    subject = subject,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedSubjectKey = if (isExpanded) null else itemKey
                    }
                )
            }
        }
    }

    if (showLoginDialog) {
        PortalQuickLoginDialog(
            title = "Đồng bộ Điểm & Lịch thi TNUT",
            onDismiss = { showLoginDialog = false },
            onSubmit = { code, pass ->
                showLoginDialog = false
                onSyncWithCredentials(code, pass)
            }
        )
    }
}

@Composable
private fun SubjectGradeCard(
    subject: PortalSubjectGrade,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val badgeColor = gradeColor(subject.letterGrade, subject.resultStatus)
    val badgeLabel = when {
        subject.letterGrade.isNotBlank() -> subject.letterGrade
        subject.isAbsentExam -> "V"
        subject.numericComponentScore != null -> "TP"
        else -> "—"
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject.subjectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (subject.subjectCode.isNotBlank()) add(subject.subjectCode)
                        if (subject.credits > 0.0) {
                            val crText = if (subject.credits % 1.0 == 0.0) "${subject.credits.toInt()} TC" else "${subject.credits} TC"
                            add(crText)
                        }
                        if (subject.groupName.isNotBlank()) add(subject.groupName)
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    val tk10 = subject.finalScore10Text.ifBlank { "—" }
                    Text(
                        text = tk10,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Luôn hiển thị thẳng bảng điểm thi cần đạt (D -> A+) ngay trên thẻ, không cần bấm mở rộng
            if (subject.canPredictExamTarget) {
                val tp = subject.numericComponentScore ?: 0.0
                val reqs = GradeCalculator.calculateRequiredExamScores(
                    componentScore = tp,
                    componentWeight = subject.componentWeightPercent / 100.0,
                    examWeight = subject.examWeightPercent / 100.0
                )
                Text(
                    text = "TP = ${format1(tp)} • Điểm thi cần đạt theo Điều 15 TNUT:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                TargetGrid(reqs)
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Component score breakdown
                    if (subject.components.isNotEmpty()) {
                        subject.components.forEach { comp ->
                            val scoreDisplay = when {
                                comp.scoreText.equals("V", ignoreCase = true) -> "Vắng thi"
                                comp.scoreText.isBlank() -> "Chưa có"
                                else -> comp.scoreText
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${comp.name} (${comp.weightPercent.toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = scoreDisplay,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Điểm giữa kỳ / TP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = subject.midtermScoreText.ifBlank { "Chưa có" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Điểm thi cuối kỳ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    subject.isAbsentExam -> "Vắng thi"
                                    subject.examScoreText.isBlank() -> "Chưa có"
                                    else -> subject.examScoreText
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tổng kết (hệ 10 / hệ 4 / chữ)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${subject.finalScore10Text.ifBlank { "—" }}  /  ${subject.finalScore4Text.ifBlank { "—" }}  /  ${subject.letterGrade.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val statusText = when (subject.resultStatus) {
                        1 -> "Đạt"
                        0 -> "Không đạt / Không xét"
                        else -> "Chưa có kết quả"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Trạng thái",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (subject.resultStatus == 1) Color(0xFF059669) else badgeColor
                        )
                    }

                    if (subject.excludedFromGpa && subject.excludedReason.isNotBlank()) {
                        Text(
                            text = "Ghi chú: ${subject.excludedReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }


                }
            }
        }
    }
}

@Composable
private fun TargetGrid(requirements: List<GradeTargetRequirement>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        requirements.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { req ->
                    val valueText = when {
                        req.alreadyGuaranteed -> "Đạt"
                        req.impossible -> "—"
                        else -> format1(req.requiredExamScore ?: 0.0)
                    }
                    val bgColor = when {
                        req.alreadyGuaranteed -> Color(0xFF059669).copy(alpha = 0.14f)
                        req.impossible -> Color(0xFF94A3B8).copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    }
                    val textColor = when {
                        req.alreadyGuaranteed -> Color(0xFF047857)
                        req.impossible -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = req.letter,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = valueText,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tint
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SmallMetaPill(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun PortalQuickLoginDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var studentCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mật khẩu chỉ gửi trực tiếp qua HTTPS tới portal.tnut.edu.vn và không lưu trên thiết bị.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = studentCode,
                    onValueChange = { studentCode = it },
                    label = { Text("Mã sinh viên") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu Portal") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(studentCode.trim(), password) },
                enabled = studentCode.isNotBlank() && password.isNotEmpty()
            ) {
                Text("Đồng bộ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

private fun gradeColor(letter: String, resultStatus: Int): Color {
    return when (letter.uppercase(Locale.ROOT)) {
        "A+", "A" -> Color(0xFF059669)
        "B+", "B" -> Color(0xFF2563EB)
        "C+", "C" -> Color(0xFFD97706)
        "D+", "D" -> Color(0xFFEA580C)
        "F" -> Color(0xFFDC2626)
        else -> if (resultStatus == 1) Color(0xFF059669) else Color(0xFF64748B)
    }
}

private fun format1(value: Double): String = String.format(Locale.US, "%.1f", value)
