package com.schooltime.app.domain.model

enum class ThemeMode(val label: String) {
    SYSTEM("Theo hệ thống"),
    LIGHT("Sáng"),
    DARK("Tối")
}

data class UserSettings(
    val studentName: String = "Sinh viên",
    val className: String = "Chưa đồng bộ",
    val schoolName: String = "ĐH Kỹ thuật Công nghiệp Thái Nguyên",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val reminderMinutesBefore: Int = 10, // 5, 10, 15, 30
    val showSunday: Boolean = true,
    val morningStartTime: String = "07:15",
    val afternoonStartTime: String = "13:00",
    val periodDurationMinutes: Int = 75,
    val breakDurationMinutes: Int = 10,
    val alternatingWeeksEnabled: Boolean = false,
    val currentWeekParity: WeekParity = WeekParity.ODD
)
