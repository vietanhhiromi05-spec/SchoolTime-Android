package com.schooltime.app

import android.app.Application
import com.schooltime.app.data.local.AppDatabase
import com.schooltime.app.data.preferences.UserPreferencesRepository
import com.schooltime.app.data.remote.SchoolSyncDataSource
import com.schooltime.app.data.remote.UnconfiguredSchoolSyncDataSource
import com.schooltime.app.data.repository.BackupRepository
import com.schooltime.app.data.repository.SchoolRepository
import com.schooltime.app.notification.NotificationHelper
import com.schooltime.app.notification.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SchoolTimeApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var schoolRepository: SchoolRepository
        private set
    lateinit var backupRepository: BackupRepository
        private set
    lateinit var syncDataSource: SchoolSyncDataSource
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        schoolRepository = SchoolRepository(database)
        backupRepository = BackupRepository(this, database, preferencesRepository)
        syncDataSource = UnconfiguredSchoolSyncDataSource()

        NotificationHelper.createNotificationChannel(this)
        appScope.launch {
            val enabled = runCatching {
                preferencesRepository.settingsFlow.first().notificationsEnabled
            }.getOrDefault(true)
            ReminderScheduler.schedulePeriodicReminders(this@SchoolTimeApp, enabled = enabled)
        }
    }
}
