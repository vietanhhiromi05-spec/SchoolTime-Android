package com.schooltime.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Dashboard : Screen("dashboard")
    data object Timetable : Screen("timetable")
    data object Exams : Screen("exams")
    data object Grades : Screen("grades")
    data object Tuition : Screen("tuition")
    data object Manage : Screen("manage")
    data object Settings : Screen("settings")
    data object Notifications : Screen("notifications")
    data object LessonDetail : Screen("lesson_detail/{lessonId}") {
        fun createRoute(lessonId: Long) = "lesson_detail/$lessonId"
    }
}

data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Dashboard, "Trang chủ", Icons.Rounded.Home),
    BottomNavItem(Screen.Timetable, "Lịch học", Icons.Rounded.CalendarMonth),
    BottomNavItem(Screen.Exams, "Lịch thi", Icons.Rounded.EventNote),
    BottomNavItem(Screen.Grades, "Điểm", Icons.Rounded.Assessment),
    BottomNavItem(Screen.Settings, "Cài đặt", Icons.Rounded.Settings)
)
