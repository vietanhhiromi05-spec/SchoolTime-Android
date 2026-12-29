package com.schooltime.app.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.schooltime.app.data.remote.AppAnnouncementChecker
import com.schooltime.app.data.remote.ApkInstallResult
import com.schooltime.app.data.remote.AppUpdateChecker
import com.schooltime.app.data.remote.AppUpdateInfo
import com.schooltime.app.data.remote.InAppAnnouncement
import com.schooltime.app.ui.components.BeautifulAnnouncementDialog
import com.schooltime.app.ui.components.BeautifulUpdateDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.schooltime.app.ui.screens.DashboardScreen
import com.schooltime.app.ui.screens.ExamScheduleScreen
import com.schooltime.app.ui.screens.GradesScreen
import com.schooltime.app.ui.screens.LessonDetailScreen
import com.schooltime.app.ui.screens.LoginScreen
import com.schooltime.app.ui.screens.ManageScheduleScreen
import com.schooltime.app.ui.screens.NotificationsScreen
import com.schooltime.app.ui.screens.SettingsScreen
import com.schooltime.app.ui.screens.SplashScreen
import com.schooltime.app.ui.screens.TuitionScreen
import com.schooltime.app.ui.screens.WeeklyTimetableScreen
import com.schooltime.app.ui.viewmodel.MainViewModel

@Composable
fun SchoolTimeNavGraph(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val appContext = LocalContext.current
    var pendingAnnouncement by remember { mutableStateOf<InAppAnnouncement?>(null) }
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var lastRemoteCheckMs by remember { mutableLongStateOf(0L) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var updateIsError by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted && uiState.settings.notificationsEnabled) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        lastRemoteCheckMs = System.currentTimeMillis()
        pendingUpdate = AppUpdateChecker.checkForUpdate(appContext)
        pendingAnnouncement = AppAnnouncementChecker.fetchUnseenAnnouncement(appContext)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = System.currentTimeMillis()
                if (now - lastRemoteCheckMs > 10_000L && pendingUpdate == null && pendingAnnouncement == null) {
                    lastRemoteCheckMs = now
                    scope.launch {
                        val upd = AppUpdateChecker.checkForUpdate(appContext)
                        if (upd != null) pendingUpdate = upd
                        val ann = AppAnnouncementChecker.fetchUnseenAnnouncement(appContext)
                        if (ann != null) pendingAnnouncement = ann
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = bottomNavItems.any { item ->
        currentDestination?.hierarchy?.any { it.route == item.screen.route } == true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.screen.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Splash.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() }
        ) {
            composable(Screen.Splash.route) {
                SplashScreen(
                    onFinished = {
                        val nextRoute = if (uiState.lessons.isEmpty() && !uiState.hasPortalSession) {
                            Screen.Login.route
                        } else {
                            Screen.Dashboard.route
                        }
                        navController.navigate(nextRoute) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Login.route) {
                LoginScreen(
                    isSyncing = uiState.isSyncingPortal,
                    syncStatusMessage = uiState.syncStatusMessage,
                    onLoginAndSync = { code, pass, onSuccess ->
                        viewModel.loginAndSyncTnut(code, pass, onSuccess)
                    },
                    onContinueOffline = {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onMessage = viewModel::emitSnackbar
                )
            }

            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    uiState = uiState,
                    onLessonClick = { lessonId ->
                        navController.navigate(Screen.LessonDetail.createRoute(lessonId))
                    },
                    onNotificationsClick = {
                        navController.navigate(Screen.Notifications.route)
                    },
                    onOpenTimetable = {
                        navController.navigate(Screen.Timetable.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenManage = {
                        navController.navigate(Screen.Manage.route)
                    },
                    onOpenTuition = {
                        navController.navigate(Screen.Tuition.route)
                    },
                    onRefreshAll = {
                        viewModel.refreshAllWithSession(
                            onNeedLogin = { navController.navigate(Screen.Login.route) }
                        )
                    }
                )
            }

            composable(Screen.Timetable.route) {
                WeeklyTimetableScreen(
                    uiState = uiState,
                    onSelectDay = viewModel::selectDay,
                    onSelectWeek = viewModel::selectTimetableWeek,
                    onResetToday = viewModel::resetToToday,
                    onLessonClick = { lessonId ->
                        if (lessonId > 0L) {
                            navController.navigate(Screen.LessonDetail.createRoute(lessonId))
                        }
                    }
                )
            }

            composable(Screen.Exams.route) {
                ExamScheduleScreen(
                    uiState = uiState,
                    onSyncWithCredentials = { code, pass -> viewModel.syncAcademicData(code, pass) },
                    onRefreshWithSession = { viewModel.syncAcademicData() },
                    onSelectFilter = viewModel::selectExamFilter
                )
            }

            composable(Screen.Grades.route) {
                GradesScreen(
                    uiState = uiState,
                    onSyncWithCredentials = { code, pass -> viewModel.syncAcademicData(code, pass) },
                    onRefreshWithSession = { viewModel.syncAcademicData() },
                    onSelectSemester = viewModel::selectGradeSemester
                )
            }

            composable(Screen.Tuition.route) {
                TuitionScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSyncWithCredentials = { code, pass -> viewModel.syncAcademicData(code, pass) },
                    onRefreshWithSession = { viewModel.syncAcademicData() }
                )
            }

            composable(Screen.Manage.route) {
                ManageScheduleScreen(
                    uiState = uiState,
                    onAddSchedule = { name, sem -> viewModel.addSchedule(name, sem, true) },
                    onActivateSchedule = viewModel::activateSchedule,
                    onDeleteSchedule = viewModel::deleteSchedule,
                    onSaveSubject = viewModel::saveSubject,
                    onDeleteSubject = viewModel::deleteSubject,
                    onSaveLesson = viewModel::saveLesson,
                    onDeleteLesson = viewModel::deleteLesson,
                    onLessonClick = { lessonId ->
                        navController.navigate(Screen.LessonDetail.createRoute(lessonId))
                    }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    uiState = uiState,
                    onSaveProfile = viewModel::updateProfile,
                    onThemeModeChange = viewModel::updateThemeMode,
                    onToggleSunday = viewModel::updateShowSunday,
                    onSaveTimeConfig = viewModel::updateTimeConfig,
                    onUpdateAlternatingWeeks = viewModel::updateAlternatingWeeks,
                    onCreateBackup = viewModel::createBackupFile,
                    onRestoreJson = viewModel::restoreFromJsonText,
                    onAttemptSync = { navController.navigate(Screen.Login.route) },
                    onClearAllData = {
                        viewModel.clearAllLocalDataAndLogout {
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onMessage = viewModel::emitSnackbar
                )
            }

            composable(Screen.Notifications.route) {
                NotificationsScreen(
                    uiState = uiState,
                    reminders = viewModel.buildReminderFeed(),
                    onBack = { navController.popBackStack() },
                    onUpdateNotificationSettings = viewModel::updateNotifications,
                    onLessonClick = { lessonId ->
                        navController.navigate(Screen.LessonDetail.createRoute(lessonId))
                    }
                )
            }

            composable(
                route = Screen.LessonDetail.route,
                arguments = listOf(navArgument("lessonId") { type = NavType.LongType })
            ) { backStackEntry ->
                val lessonId = backStackEntry.arguments?.getLong("lessonId") ?: 0L
                LessonDetailScreen(
                    lessonId = lessonId,
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onUpdateLesson = viewModel::saveLesson,
                    onSaveExamMark = viewModel::saveExamMark,
                    onDeleteLesson = viewModel::deleteLesson
                )
            }
        }
    }

    val currentUpdate = pendingUpdate
    if (currentUpdate != null) {
        fun triggerInstall(apkFile: File) {
            when (val res = AppUpdateChecker.installApk(appContext, apkFile)) {
                ApkInstallResult.InstallerLaunched -> {
                    updateIsError = false
                    updateStatusMessage = "Đã mở trình cài đặt APK."
                }
                ApkInstallResult.NeedsInstallPermission -> {
                    updateIsError = false
                    updateStatusMessage = "Hãy bật 'Cho phép từ nguồn này' cho SchoolTime, rồi quay lại bấm Cài đặt ngay."
                }
                is ApkInstallResult.Error -> {
                    updateIsError = true
                    updateStatusMessage = res.message
                }
            }
        }
        BeautifulUpdateDialog(
            updateInfo = currentUpdate,
            isDownloading = isDownloadingUpdate,
            downloadProgress = updateDownloadProgress,
            downloadedReady = downloadedApkFile?.exists() == true,
            statusMessage = updateStatusMessage,
            isError = updateIsError,
            onUpdateNow = {
                if (isDownloadingUpdate) return@BeautifulUpdateDialog
                isDownloadingUpdate = true
                updateIsError = false
                updateStatusMessage = null
                updateDownloadProgress = 0f
                downloadedApkFile = null
                scope.launch {
                    val result = AppUpdateChecker.downloadApk(
                        context = appContext,
                        downloadUrl = currentUpdate.downloadUrl,
                        onProgress = { updateDownloadProgress = it }
                    )
                    isDownloadingUpdate = false
                    result.onSuccess { apkFile ->
                        downloadedApkFile = apkFile
                        triggerInstall(apkFile)
                    }.onFailure { err ->
                        updateIsError = true
                        updateStatusMessage = err.message ?: "Không tải được bản cập nhật."
                    }
                }
            },
            onInstallNow = {
                downloadedApkFile?.let { triggerInstall(it) }
            },
            onOpenBrowserFallback = { url ->
                runCatching {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(url)
                    )
                    appContext.startActivity(intent)
                }
            },
            onLater = {
                if (!isDownloadingUpdate) {
                    pendingUpdate = null
                    updateStatusMessage = null
                    updateIsError = false
                }
            },
            onSkipVersion = {
                AppUpdateChecker.skipVersion(appContext, currentUpdate.latestVersionCode)
                pendingUpdate = null
                updateStatusMessage = null
                updateIsError = false
            }
        )
    } else {
        pendingAnnouncement?.let { ann ->
            BeautifulAnnouncementDialog(
                announcement = ann,
                onDismiss = { dontShowAgain ->
                    if (dontShowAgain) {
                        AppAnnouncementChecker.markDismissedForever(appContext, ann.id)
                    }
                    pendingAnnouncement = null
                },
                onOpenActionUrl = { url, dontShowAgain ->
                    if (dontShowAgain) {
                        AppAnnouncementChecker.markDismissedForever(appContext, ann.id)
                    }
                    runCatching {
                        val intent = android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url)
                        )
                        appContext.startActivity(intent)
                    }
                    pendingAnnouncement = null
                }
            )
        }
    }
}
