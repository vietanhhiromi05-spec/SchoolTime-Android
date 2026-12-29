package com.schooltime.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.schooltime.app.domain.model.ThemeMode
import com.schooltime.app.domain.model.UserSettings
import com.schooltime.app.domain.model.WeekParity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "schooltime_settings")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val CLASS_NAME = stringPreferencesKey("class_name")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REMINDER_MINUTES = intPreferencesKey("reminder_minutes")
        val SHOW_SUNDAY = booleanPreferencesKey("show_sunday")
        val MORNING_START = stringPreferencesKey("morning_start")
        val AFTERNOON_START = stringPreferencesKey("afternoon_start")
        val PERIOD_DURATION = intPreferencesKey("period_duration")
        val BREAK_DURATION = intPreferencesKey("break_duration")
        val ALTERNATING_WEEKS = booleanPreferencesKey("alternating_weeks")
        val CURRENT_WEEK_PARITY = stringPreferencesKey("current_week_parity")
        val LAST_SYNC_AT = longPreferencesKey("last_successful_sync_at")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            studentName = prefs[Keys.STUDENT_NAME] ?: "Sinh viên",
            className = prefs[Keys.CLASS_NAME] ?: "Chưa đồng bộ",
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "ĐH Kỹ thuật Công nghiệp Thái Nguyên",
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            reminderMinutesBefore = prefs[Keys.REMINDER_MINUTES] ?: 10,
            showSunday = prefs[Keys.SHOW_SUNDAY] ?: true,
            morningStartTime = prefs[Keys.MORNING_START] ?: "07:15",
            afternoonStartTime = prefs[Keys.AFTERNOON_START] ?: "13:00",
            periodDurationMinutes = prefs[Keys.PERIOD_DURATION] ?: 75,
            breakDurationMinutes = prefs[Keys.BREAK_DURATION] ?: 10,
            alternatingWeeksEnabled = prefs[Keys.ALTERNATING_WEEKS] ?: false,
            currentWeekParity = runCatching {
                WeekParity.valueOf(prefs[Keys.CURRENT_WEEK_PARITY] ?: WeekParity.ODD.name)
            }.getOrDefault(WeekParity.ODD)
        )
    }

    suspend fun updateProfile(studentName: String, className: String, schoolName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STUDENT_NAME] = studentName.trim()
            prefs[Keys.CLASS_NAME] = className.trim()
            prefs[Keys.SCHOOL_NAME] = schoolName.trim()
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateNotifications(enabled: Boolean, minutesBefore: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
            prefs[Keys.REMINDER_MINUTES] = minutesBefore
        }
    }

    suspend fun updateShowSunday(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SUNDAY] = show }
    }

    suspend fun updateTimeConfig(
        morningStart: String,
        afternoonStart: String,
        periodDuration: Int,
        breakDuration: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MORNING_START] = morningStart.trim()
            prefs[Keys.AFTERNOON_START] = afternoonStart.trim()
            prefs[Keys.PERIOD_DURATION] = periodDuration.coerceIn(30, 90)
            prefs[Keys.BREAK_DURATION] = breakDuration.coerceIn(0, 30)
        }
    }

    suspend fun updateAlternatingWeeks(enabled: Boolean, currentParity: WeekParity) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALTERNATING_WEEKS] = enabled
            prefs[Keys.CURRENT_WEEK_PARITY] = currentParity.name
        }
    }

    val lastSuccessfulSyncAtFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_AT] ?: 0L
    }

    suspend fun updateLastSuccessfulSyncAt(timestampMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[Keys.LAST_SYNC_AT] = timestampMs }
    }
}
