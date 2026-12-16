package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sleepDataStore: DataStore<Preferences> by preferencesDataStore(name = "moonight_prefs")

data class ActiveSleepPrefs(
    val startTimeMillis: Long? = null,
    val targetMinutes: Int = 480,
    val tagKey: String = "calm",
    val micEnabled: Boolean = false,
    val bedtimeReminderEnabled: Boolean = false,
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 30,
    val appLanguage: String = "id"
)

class SleepPreferencesStore(private val context: Context) {

    private object Keys {
        val ACTIVE_SLEEP_START = longPreferencesKey("active_sleep_start")
        val TARGET_MINUTES = intPreferencesKey("target_minutes")
        val SLEEP_TAG = stringPreferencesKey("sleep_tag")
        val MIC_ENABLED = booleanPreferencesKey("mic_enabled")
        val BEDTIME_REMINDER_ENABLED = booleanPreferencesKey("bedtime_reminder_enabled")
        val BEDTIME_HOUR = intPreferencesKey("bedtime_hour")
        val BEDTIME_MINUTE = intPreferencesKey("bedtime_minute")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val activeSleepPrefs: Flow<ActiveSleepPrefs> = context.sleepDataStore.data.map { prefs ->
        val start = prefs[Keys.ACTIVE_SLEEP_START]
        ActiveSleepPrefs(
            startTimeMillis = if (start != null && start > 0L) start else null,
            targetMinutes = prefs[Keys.TARGET_MINUTES] ?: 480,
            tagKey = prefs[Keys.SLEEP_TAG] ?: "calm",
            micEnabled = prefs[Keys.MIC_ENABLED] ?: false,
            bedtimeReminderEnabled = prefs[Keys.BEDTIME_REMINDER_ENABLED] ?: false,
            bedtimeHour = prefs[Keys.BEDTIME_HOUR] ?: 22,
            bedtimeMinute = prefs[Keys.BEDTIME_MINUTE] ?: 30,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "id"
        )
    }

    suspend fun startSleepSession(startMillis: Long, targetMinutes: Int, tagKey: String, micEnabled: Boolean) {
        context.sleepDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SLEEP_START] = startMillis
            prefs[Keys.TARGET_MINUTES] = targetMinutes
            prefs[Keys.SLEEP_TAG] = tagKey
            prefs[Keys.MIC_ENABLED] = micEnabled
        }
    }

    suspend fun clearActiveSleepSession() {
        context.sleepDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_SLEEP_START)
        }
    }

    suspend fun setTargetMinutes(minutes: Int) {
        context.sleepDataStore.edit { prefs ->
            prefs[Keys.TARGET_MINUTES] = minutes
        }
    }

    suspend fun setTagKey(tagKey: String) {
        context.sleepDataStore.edit { prefs ->
            prefs[Keys.SLEEP_TAG] = tagKey
        }
    }

    suspend fun setMicEnabled(enabled: Boolean) {
        context.sleepDataStore.edit { prefs ->
            prefs[Keys.MIC_ENABLED] = enabled
        }
    }

    suspend fun setBedtimeReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.sleepDataStore.edit { prefs ->
            prefs[Keys.BEDTIME_REMINDER_ENABLED] = enabled
            prefs[Keys.BEDTIME_HOUR] = hour
            prefs[Keys.BEDTIME_MINUTE] = minute
        }
    }

    suspend fun setAppLanguage(languageCode: String) {
        context.sleepDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = languageCode
        }
    }
}
