package com.schooltime.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.schooltime.app.BuildConfig
import com.schooltime.app.domain.model.ThemeMode
import com.schooltime.app.domain.model.WeekParity
import com.schooltime.app.domain.util.ExportHelper
import com.schooltime.app.domain.util.ScheduleLogic
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.ButtonDefaults
import com.schooltime.app.ui.components.ConfirmDeleteDialog
import com.schooltime.app.ui.components.GlassCard
import com.schooltime.app.ui.viewmodel.SchoolTimeUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(
    uiState: SchoolTimeUiState,
    onSaveProfile: (String, String, String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleSunday: (Boolean) -> Unit,
    onSaveTimeConfig: (String, String, Int, Int) -> Unit,
    onUpdateAlternatingWeeks: (Boolean, WeekParity) -> Unit,
    onCreateBackup: ((File) -> Unit) -> Unit,
    onRestoreJson: (String) -> Unit,
    onAttemptSync: () -> Unit,
    onClearAllData: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val scope = rememberCoroutineScope()

    var studentName by remember(settings.studentName) { mutableStateOf(settings.studentName) }
    var className by remember(settings.className) { mutableStateOf(settings.className) }
    var schoolName by remember(settings.schoolName) { mutableStateOf(settings.schoolName) }

    var morningStart by remember(settings.morningStartTime) { mutableStateOf(settings.morningStartTime) }
    var afternoonStart by remember(settings.afternoonStartTime) { mutableStateOf(settings.afternoonStartTime) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            val maxBytes = 2 * 1024 * 1024 // 2 MB
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n == -1) break
                    total += n
                    if (total > maxBytes) {
                        throw IllegalArgumentException("Tệp sao lưu vượt quá giới hạn 2 MB.")
                    }
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.onSuccess { text ->
            if (!text.isNullOrBlank()) onRestoreJson(text)
            else onMessage("Tệp JSON trống hoặc không đọc được.")
        }.onFailure {
            onMessage(it.message ?: "Không thể mở tệp: ${it.localizedMessage}")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Cài đặt",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tùy chỉnh thông tin, giao diện, giờ học và sao lưu dữ liệu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Personal info
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Thông tin học sinh", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = studentName,
                        onValueChange = { studentName = it },
                        label = { Text("Họ và tên học sinh") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = className,
                            onValueChange = { className = it },
                            label = { Text("Lớp") },
                            singleLine = true,
                            modifier = Modifier.weight(0.4f)
                        )
                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("Trường học") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    Button(
                        onClick = { onSaveProfile(studentName, className, schoolName) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lưu thông tin")
                    }
                }
            }
        }

        // Theme & Display
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Giao diện & Hiển thị", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hiển thị ngày Chủ Nhật")
                        Switch(checked = settings.showSunday, onCheckedChange = onToggleSunday)
                    }
                }
            }
        }

        // Session time config & Alternating weeks
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Cấu hình giờ học", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = morningStart,
                            onValueChange = { morningStart = it },
                            label = { Text("Giờ sáng (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = afternoonStart,
                            onValueChange = { afternoonStart = it },
                            label = { Text("Giờ chiều (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            if (ScheduleLogic.parseTimeOrNull(morningStart) == null ||
                                ScheduleLogic.parseTimeOrNull(afternoonStart) == null
                            ) {
                                onMessage("Vui lòng nhập đúng định dạng giờ HH:mm (ví dụ: 07:15, 13:00)")
                                return@Button
                            }
                            onSaveTimeConfig(
                                morningStart,
                                afternoonStart,
                                settings.periodDurationMinutes,
                                settings.breakDurationMinutes
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cập nhật khung giờ")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tuần học luân phiên (A/B)")
                            Text(
                                text = "Lọc tiết học theo tuần chẵn/lẻ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.alternatingWeeksEnabled,
                            onCheckedChange = { onUpdateAlternatingWeeks(it, settings.currentWeekParity) }
                        )
                    }
                    if (settings.alternatingWeeksEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.currentWeekParity == WeekParity.ODD,
                                onClick = { onUpdateAlternatingWeeks(true, WeekParity.ODD) },
                                label = { Text("Tuần lẻ (A)") }
                            )
                            FilterChip(
                                selected = settings.currentWeekParity == WeekParity.EVEN,
                                onClick = { onUpdateAlternatingWeeks(true, WeekParity.EVEN) },
                                label = { Text("Tuần chẵn (B)") }
                            )
                        }
                    }
                }
            }
        }

        // Export, Backup & Restore
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Xuất & Sao lưu dữ liệu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            ExportHelper.exportTimetableToPdf(
                                                context,
                                                uiState.activeSchedule?.name ?: "Thời khóa biểu",
                                                settings,
                                                uiState.visibleLessons
                                            )
                                        }
                                    }.onSuccess { file ->
                                        ExportHelper.shareFile(context, file, "application/pdf", "Xuất PDF thời khóa biểu")
                                    }.onFailure {
                                        onMessage("Không thể xuất PDF: ${it.localizedMessage}")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Xuất PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            ExportHelper.exportTimetableToImage(
                                                context,
                                                uiState.activeSchedule?.name ?: "Thời khóa biểu",
                                                settings,
                                                uiState.visibleLessons
                                            )
                                        }
                                    }.onSuccess { file ->
                                        ExportHelper.shareFile(context, file, "image/png", "Xuất ảnh thời khóa biểu")
                                    }.onFailure {
                                        onMessage("Không thể xuất ảnh: ${it.localizedMessage}")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Xuất Ảnh")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            ExportHelper.shareScheduleAsText(
                                context,
                                uiState.activeSchedule?.name ?: "Thời khóa biểu",
                                settings,
                                uiState.visibleLessons
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chia sẻ dạng văn bản")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onCreateBackup { file ->
                                    ExportHelper.shareFile(context, file, "application/json", "Lưu bản sao lưu JSON")
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sao lưu JSON")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch("*/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục")
                        }
                    }
                }
            }
        }

        // School API Sync (honest offline status)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Đồng bộ máy chủ nhà trường", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = uiState.syncStatusMessage
                            ?: "Kiến trúc Repository đã sẵn sàng tích hợp API trường học. Hiện ứng dụng hoạt động ngoại tuyến trên thiết bị.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onAttemptSync,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kiểm tra kết nối đồng bộ")
                    }
                }
            }
        }

        // About & Version
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "SchoolTime – Thời Khóa Biểu",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Phiên bản ${BuildConfig.VERSION_NAME} • Ứng dụng độc lập hỗ trợ sinh viên (không phải sản phẩm chính thức của TNUT).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Local Data Wipe / Sign Out (Google Play transparency)
        item {
            OutlinedButton(
                onClick = { showClearDataDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Xóa toàn bộ dữ liệu trên máy & Đăng xuất")
            }
        }
    }

    if (showClearDataDialog) {
        ConfirmDeleteDialog(
            title = "Xóa toàn bộ dữ liệu cục bộ?",
            message = "Thao tác này xóa toàn bộ thời khóa biểu, môn học, cài đặt và cookie đăng nhập lưu trên thiết bị. Tài khoản TNUT gốc của bạn trên hệ thống trường không bị ảnh hưởng.",
            onConfirm = {
                showClearDataDialog = false
                onClearAllData()
            },
            onDismiss = { showClearDataDialog = false }
        )
    }
}
