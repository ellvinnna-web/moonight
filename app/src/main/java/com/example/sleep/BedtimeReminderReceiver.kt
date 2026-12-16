package com.example.sleep

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.MoonightApp
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BedtimeReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val bedtimeHour = intent.getIntExtra(BedtimeReminderScheduler.EXTRA_BEDTIME_HOUR, 22)
        val bedtimeMinute = intent.getIntExtra(BedtimeReminderScheduler.EXTRA_BEDTIME_MINUTE, 30)
        val bedtimeStr = BedtimeReminderScheduler.formatClock(bedtimeHour, bedtimeMinute)

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            val localizedContext = com.example.util.LocaleHelper.wrapContext(context)
            val openIntent = PendingIntent.getActivity(
                context,
                BedtimeReminderScheduler.REQUEST_CODE,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, MoonightApp.CHANNEL_SLEEP)
                .setSmallIcon(R.drawable.ic_moonight_icon_src)
                .setContentTitle(localizedContext.getString(R.string.notif_bedtime_title, bedtimeStr))
                .setContentText(localizedContext.getString(R.string.notif_bedtime_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()

            context.getSystemService(NotificationManager::class.java)
                ?.notify(NOTIFICATION_ID, notification)
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = (context.applicationContext as MoonightApp)
                    .repository.activeSleepPrefs.first()
                if (prefs.bedtimeReminderEnabled) {
                    BedtimeReminderScheduler.schedule(context, prefs.bedtimeHour, prefs.bedtimeMinute)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val NOTIFICATION_ID = 4205
    }
}
