package com.example.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MoonightApp
import com.example.R
import com.example.sleep.SleepTrackingService
import com.example.sleep.SleepTrackingStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmRingingService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.example.util.LocaleHelper.wrapContext(newBase))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_DISMISS) {
            stopActiveSleepTrackingIfRunning()
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0) ?: 0
        val label = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
            ?: getString(R.string.alarm_default_label)
        val soundKey = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOUND) ?: "chime"
        val gentleWake = intent?.getBooleanExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, true) ?: true
        val targetTimeStr = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME) ?: ""
        val wakeWindowMinutes = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, 20) ?: 20

        if (action == ACTION_SNOOZE) {
            AlarmScheduler.scheduleSnooze(
                context = this,
                alarmId = alarmId,
                label = label,
                soundKey = soundKey,
                gentleWake = gentleWake,
                targetTimeStr = targetTimeStr,
                wakeWindowMinutes = wakeWindowMinutes
            )
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()

        val ringIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_ALARM_SOUND, soundKey)
            putExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, gentleWake)
            putExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME, targetTimeStr)
            putExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, wakeWindowMinutes)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            alarmId + 10_000,
            ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPendingIntent = PendingIntent.getService(
            this,
            alarmId + 20_000,
            Intent(this, AlarmRingingService::class.java).apply {
                this.action = ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePendingIntent = PendingIntent.getService(
            this,
            alarmId + 30_000,
            Intent(this, AlarmRingingService::class.java).apply {
                this.action = ACTION_SNOOZE
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
                putExtra(AlarmScheduler.EXTRA_ALARM_SOUND, soundKey)
                putExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, gentleWake)
                putExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME, targetTimeStr)
                putExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, wakeWindowMinutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, MoonightApp.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_moonight_icon_src)
            .setContentTitle(getString(R.string.alarm_ringing_title))
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(0, getString(R.string.alarm_snooze_5m), snoozePendingIntent)
            .addAction(0, getString(R.string.alarm_dismiss), dismissPendingIntent)
            .build()

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            serviceType
        )

        AlarmAudioPlayer.start(this, gentleWake, soundKey)

        try {
            startActivity(ringIntent)
        } catch (_: Exception) {
        }

        return START_NOT_STICKY
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Moonight:AlarmRingingWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopActiveSleepTrackingIfRunning() {
        if (SleepTrackingStateHolder.state.value.isServiceRunning) {
            SleepTrackingService.stopAndSave(this)
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val app = applicationContext as MoonightApp
            val prefs = app.repository.activeSleepPrefs.first()
            if (prefs.startTimeMillis != null) {
                SleepTrackingService.stopAndSave(this@AlarmRingingService)
            }
        }
    }

    private fun stopAlarmAndSelf() {
        AlarmAudioPlayer.stop()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        AlarmAudioPlayer.stop()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4101
        const val ACTION_START = "com.kelompok2.moonight.ACTION_START_ALARM_SERVICE"
        const val ACTION_DISMISS = "com.kelompok2.moonight.ACTION_DISMISS_ALARM_SERVICE"
        const val ACTION_SNOOZE = "com.kelompok2.moonight.ACTION_SNOOZE_ALARM_SERVICE"
    }
}
