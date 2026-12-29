package com.schooltime.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.schooltime.app.data.remote.PortalTuitionSemester
import com.schooltime.app.ui.components.EmptyStateView
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

@Composable
fun TuitionScreen(
    uiState: SchoolTimeUiState,
    onBack: () -> Unit,
    onSyncWithCredentials: (String, String) -> Unit,
    onRefreshWithSession: () -> Unit
) {
    var showLoginDialog by remember { mutableStateOf(false) }
    val summary = uiState.tuitionSummary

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                    Column {
                        Text(
                            text = "Học phí",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tổng hợp công nợ theo từng học kỳ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                contentDescription = "Cập nhật học phí",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        if (summary == null || summary.semesters.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = if (uiState.hasPortalSession) {
                        "Chưa có dữ liệu học phí"
                    } else {
                        "Chưa đồng bộ học phí"
                    },
                    subtitle = if (uiState.hasPortalSession) {
                        "Bấm nút làm mới ở góc trên để tải lại thông tin học phí từ cổng TNUT."
                    } else {
                        "Đăng nhập tài khoản sinh viên TNUT để xem học phí gốc, miễn giảm, đã nộp và số tiền còn nợ theo từng học kỳ."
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
                        Text("Đăng nhập & Tải học phí TNUT")
                    }
                }
            }
            return@LazyColumn
        }

        // Extension notice (if any)
        if (summary.extensionNote.isNotBlank() || summary.extensionDate.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val notice = buildList {
                        if (summary.extensionNote.isNotBlank()) add(summary.extensionNote)
                        if (summary.extensionDate.isNotBlank()) add("Hạn gia hạn: ${summary.extensionDate}")
                    }.joinToString("\n")
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Overall Tuition Summary Card
        item {
            val balanceColor = when {
                summary.totalBalance > 0L -> Color(0xFFDC2626)
                summary.totalBalance < 0L -> Color(0xFF2563EB)
                else -> Color(0xFF059669)
            }
            val balanceLabel = when {
                summary.totalBalance > 0L -> "Tổng còn nợ"
                summary.totalBalance < 0L -> "Nộp dư (khấu trừ)"
                else -> "Đã hoàn thành"
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tổng hợp toàn khóa",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TuitionAmountRow("Tổng học phí gốc", formatVnd(summary.totalRawTuition))
                    if (summary.totalExemption > 0L) {
                        TuitionAmountRow(
                            "Tổng miễn giảm",
                            "-${formatVnd(summary.totalExemption)}",
                            valueColor = Color(0xFF059669)
                        )
                    }
                    TuitionAmountRow("Tổng phải thu", formatVnd(summary.totalPayable), bold = true)
                    TuitionAmountRow("Tổng đã nộp", formatVnd(summary.totalPaid), valueColor = Color(0xFF2563EB))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    TuitionAmountRow(
                        label = balanceLabel,
                        value = if (summary.totalBalance == 0L) "0 đ" else formatVnd(abs(summary.totalBalance)),
                        valueColor = balanceColor,
                        bold = true
                    )
                }
            }
        }

        // Per-Semester Cards
        items(
            items = summary.semesters,
            key = { "${it.semesterCode}_${it.groupName}" }
        ) { sem ->
            TuitionSemesterCard(sem)
        }
    }

    if (showLoginDialog) {
        PortalQuickLoginDialog(
            title = "Đồng bộ Học phí & Dữ liệu TNUT",
            onDismiss = { showLoginDialog = false },
            onSubmit = { code, pass ->
                showLoginDialog = false
                onSyncWithCredentials(code, pass)
            }
        )
    }
}

@Composable
private fun TuitionSemesterCard(sem: PortalTuitionSemester) {
    val (statusText, statusColor) = when {
        sem.balance > 0L -> Pair("Còn nợ", Color(0xFFDC2626))
        sem.balance < 0L -> Pair("Nộp dư", Color(0xFF2563EB))
        else -> Pair("Đã đóng đủ", Color(0xFF059669))
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sem.semesterLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (sem.unitPricePerCredit > 0L) {
                        Text(
                            text = "Đơn giá: ${formatVnd(sem.unitPricePerCredit)} / tín chỉ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            TuitionAmountRow("Học phí gốc", formatVnd(sem.rawTuition))
            if (sem.exemption > 0L) {
                TuitionAmountRow("Miễn giảm", "-${formatVnd(sem.exemption)}", valueColor = Color(0xFF059669))
            }
            if (sem.supportAmount > 0L) {
                TuitionAmountRow("Được hỗ trợ", "-${formatVnd(sem.supportAmount)}", valueColor = Color(0xFF059669))
            }
            if (sem.scholarship > 0L) {
                TuitionAmountRow("Học bổng", "-${formatVnd(sem.scholarship)}", valueColor = Color(0xFF059669))
            }
            TuitionAmountRow("Phải thu", formatVnd(sem.payable), bold = true)
            TuitionAmountRow("Đã nộp", formatVnd(sem.paid), valueColor = Color(0xFF2563EB))
            TuitionAmountRow(
                label = if (sem.balance < 0L) "Dư khấu trừ kỳ sau" else "Còn nợ",
                value = if (sem.balance == 0L) "0 đ" else formatVnd(abs(sem.balance)),
                valueColor = statusColor,
                bold = true
            )

            if (sem.note.isNotBlank()) {
                Text(
                    text = "Ghi chú: ${sem.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TuitionAmountRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

private fun formatVnd(amount: Long): String {
    val nf = NumberFormat.getInstance(Locale("vi", "VN"))
    return "${nf.format(amount)} đ"
}
