package com.example.data.repository

import com.example.data.local.ActiveSleepPrefs
import com.example.data.local.AlarmDao
import com.example.data.local.AlarmEntity
import com.example.data.local.CustomAudioDao
import com.example.data.local.CustomAudioEntity
import com.example.data.local.SleepDao
import com.example.data.local.SleepPreferencesStore
import com.example.data.local.SleepSessionEntity
import com.example.data.local.SnoreRecordingDao
import com.example.data.local.SnoreRecordingEntity
import kotlinx.coroutines.flow.Flow

class MoonightRepository(
    private val sleepDao: SleepDao,
    private val alarmDao: AlarmDao,
    private val customAudioDao: CustomAudioDao,
    private val snoreRecordingDao: SnoreRecordingDao,
    private val prefsStore: SleepPreferencesStore
) {
    val allSleepSessions: Flow<List<SleepSessionEntity>> = sleepDao.observeAllSessions()
    val allAlarms: Flow<List<AlarmEntity>> = alarmDao.observeAllAlarms()
    val allCustomAudio: Flow<List<CustomAudioEntity>> = customAudioDao.observeAll()
    val allSnoreRecordings: Flow<List<SnoreRecordingEntity>> = snoreRecordingDao.observeAll()
    val activeSleepPrefs: Flow<ActiveSleepPrefs> = prefsStore.activeSleepPrefs

    suspend fun insertSleepSession(session: SleepSessionEntity): Long = sleepDao.insertSession(session)

    suspend fun deleteSleepSession(id: Long) = sleepDao.deleteSession(id)

    suspend fun insertCustomAudio(track: CustomAudioEntity): Long = customAudioDao.insert(track)

    suspend fun deleteCustomAudio(id: Long) = customAudioDao.deleteById(id)

    suspend fun insertSnoreRecording(recording: SnoreRecordingEntity): Long = snoreRecordingDao.insert(recording)

    suspend fun getSnoreRecordingsForSession(sessionStartMillis: Long): List<SnoreRecordingEntity> =
        snoreRecordingDao.getBySessionStart(sessionStartMillis)

    suspend fun deleteSnoreRecording(id: Long) = snoreRecordingDao.deleteById(id)

    suspend fun deleteSnoreRecordingsForSession(sessionStartMillis: Long) =
        snoreRecordingDao.deleteBySessionStart(sessionStartMillis)

    suspend fun saveAlarm(alarm: AlarmEntity): Long = alarmDao.insertAlarm(alarm)

    suspend fun updateAlarm(alarm: AlarmEntity) = alarmDao.updateAlarm(alarm)

    suspend fun deleteAlarm(id: Int) = alarmDao.deleteAlarm(id)

    suspend fun getAlarmById(id: Int): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun getEnabledAlarms(): List<AlarmEntity> = alarmDao.getEnabledAlarms()

    suspend fun startSleep(startMillis: Long, targetMinutes: Int, tagKey: String, micEnabled: Boolean) {
        prefsStore.startSleepSession(startMillis, targetMinutes, tagKey, micEnabled)
    }

    suspend fun clearActiveSleep() {
        prefsStore.clearActiveSleepSession()
    }

    suspend fun updateTargetMinutes(minutes: Int) {
        prefsStore.setTargetMinutes(minutes)
    }

    suspend fun updateTagKey(tagKey: String) {
        prefsStore.setTagKey(tagKey)
    }

    suspend fun updateMicEnabled(enabled: Boolean) {
        prefsStore.setMicEnabled(enabled)
    }

    suspend fun updateBedtimeReminder(enabled: Boolean, hour: Int, minute: Int) {
        prefsStore.setBedtimeReminder(enabled, hour, minute)
    }

    suspend fun updateAppLanguage(languageCode: String) {
        prefsStore.setAppLanguage(languageCode)
    }
}
