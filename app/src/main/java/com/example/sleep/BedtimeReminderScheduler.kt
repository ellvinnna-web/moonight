package com.example.sleep

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.alarm.AlarmScheduler
import java.util.Calendar
import java.util.Locale

object BedtimeReminderScheduler {

    const val REQUEST_CODE = 777_001
    const val EXTRA_BEDTIME_HOUR = "extra_bedtime_hour"
    const val EXTRA_BEDTIME_MINUTE = "extra_bedtime_minute"

    fun computeReminderClock(bedtimeHour: Int, bedtimeMinute: Int): Pair<Int, Int> {
        val total = bedtimeHour * 60 + bedtimeMinute - 30
        val wrapped = ((total % 1440) + 1440) % 1440
        return Pair(wrapped / 60, wrapped % 60)
    }

    fun computeNextTriggerMillis(
        bedtimeHour: Int,
        bedtimeMinute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val (remHour, remMinute) = computeReminderClock(bedtimeHour, bedtimeMinute)
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, remHour)
            set(Calendar.MINUTE, remMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return target.timeInMillis
    }

    fun formatClock(hour: Int, minute: Int): String =
        String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

    fun schedule(context: Context, bedtimeHour: Int, bedtimeMinute: Int): Long {
        val triggerAtMillis = computeNextTriggerMillis(bedtimeHour, bedtimeMinute)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return triggerAtMillis

        val pendingIntent = buildPendingIntent(context, bedtimeHour, bedtimeMinute)
        if (AlarmScheduler.canScheduleExact(context)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
        return triggerAtMillis
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, BedtimeReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    private fun buildPendingIntent(
        context: Context,
        bedtimeHour: Int,
        bedtimeMinute: Int
    ): PendingIntent {
        val intent = Intent(context, BedtimeReminderReceiver::class.java).apply {
            putExtra(EXTRA_BEDTIME_HOUR, bedtimeHour)
            putExtra(EXTRA_BEDTIME_MINUTE, bedtimeMinute)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
