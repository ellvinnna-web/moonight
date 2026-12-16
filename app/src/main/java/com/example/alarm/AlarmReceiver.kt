package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.MoonightApp
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0)
        val localizedContext = com.example.util.LocaleHelper.wrapContext(context)
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
            ?: localizedContext.getString(R.string.alarm_default_label)
        val soundKey = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOUND) ?: "chime"
        val gentleWake = intent.getBooleanExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, true)
        val isRepeat = intent.getBooleanExtra(AlarmScheduler.EXTRA_ALARM_IS_REPEAT, false)
        val targetTimeStr = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME) ?: ""
        val wakeWindowMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, 20)

        val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_START
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_ALARM_SOUND, soundKey)
            putExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, gentleWake)
            putExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME, targetTimeStr)
            putExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, wakeWindowMinutes)
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        if (alarmId != AlarmScheduler.TEST_ALARM_ID) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = (context.applicationContext as MoonightApp).repository
                    val entity = repo.getAlarmById(alarmId)
                    if (entity != null) {
                        if (isRepeat && entity.isEnabled) {
                            AlarmScheduler.schedule(context, entity)
                        } else if (!isRepeat && entity.isEnabled) {
                            repo.updateAlarm(entity.copy(isEnabled = false))
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
