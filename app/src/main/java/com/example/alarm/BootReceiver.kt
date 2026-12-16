package com.example.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MoonightApp
import com.example.sleep.BedtimeReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val shouldReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (!shouldReschedule) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as MoonightApp).repository
                val enabledAlarms = repo.getEnabledAlarms()
                enabledAlarms.forEach { alarm ->
                    AlarmScheduler.schedule(context, alarm)
                }
                val prefs = repo.activeSleepPrefs.first()
                if (prefs.bedtimeReminderEnabled) {
                    BedtimeReminderScheduler.schedule(
                        context,
                        prefs.bedtimeHour,
                        prefs.bedtimeMinute
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
