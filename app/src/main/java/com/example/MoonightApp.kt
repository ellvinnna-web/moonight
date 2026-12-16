package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.audio.AmbientSoundEngine
import com.example.audio.SleepNoiseMonitor
import com.example.data.local.MoonightDatabase
import com.example.data.local.SleepPreferencesStore
import com.example.data.repository.MoonightRepository
import com.example.util.LocaleHelper

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoonightApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: MoonightRepository
        private set

    lateinit var soundEngine: AmbientSoundEngine
        private set

    lateinit var noiseMonitor: SleepNoiseMonitor
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        val database = MoonightDatabase.getInstance(this)
        val prefsStore = SleepPreferencesStore(this)
        repository = MoonightRepository(
            sleepDao = database.sleepDao(),
            alarmDao = database.alarmDao(),
            customAudioDao = database.customAudioDao(),
            snoreRecordingDao = database.snoreRecordingDao(),
            prefsStore = prefsStore
        )
        soundEngine = AmbientSoundEngine(this)
        noiseMonitor = SleepNoiseMonitor(this) { recording ->
            appScope.launch {
                repository.insertSnoreRecording(recording)
            }
        }
        refreshNotificationChannelsForLocale()
    }

    fun refreshNotificationChannelsForLocale() {
        val localized = LocaleHelper.wrapContext(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val alarmChannel = NotificationChannel(
                CHANNEL_ALARM,
                localized.getString(R.string.notif_channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = localized.getString(R.string.notif_channel_alarm_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val sleepChannel = NotificationChannel(
                CHANNEL_SLEEP,
                localized.getString(R.string.notif_channel_sleep_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localized.getString(R.string.notif_channel_sleep_desc)
            }

            manager.createNotificationChannel(alarmChannel)
            manager.createNotificationChannel(sleepChannel)
        }
    }

    companion object {
        const val CHANNEL_ALARM = "moonight_alarm_channel"
        const val CHANNEL_SLEEP = "moonight_sleep_channel"
    }
}
