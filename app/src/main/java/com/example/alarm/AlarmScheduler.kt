package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.AlarmEntity
import java.util.Calendar
import java.util.Locale

object AlarmScheduler {

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_ALARM_SOUND = "extra_alarm_sound"
    const val EXTRA_ALARM_GENTLE = "extra_alarm_gentle"
    const val EXTRA_ALARM_IS_REPEAT = "extra_alarm_is_repeat"
    const val EXTRA_ALARM_TARGET_TIME = "extra_alarm_target_time"
    const val EXTRA_ALARM_WAKE_WINDOW = "extra_alarm_wake_window"
    const val TEST_ALARM_ID = 999_001

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun schedule(context: Context, alarm: AlarmEntity): Long? {
        if (!alarm.isEnabled) {
            cancel(context, alarm.id)
            return null
        }
        val triggerAtMillis = computeNextTriggerMillis(
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDaysMask = alarm.repeatDaysMask,
            wakeWindowMinutes = alarm.wakeWindowMinutes
        )
        val targetFormatted = String.format(Locale.getDefault(), "%02d:%02d", alarm.hour, alarm.minute)

        scheduleAtMillis(
            context = context,
            requestCode = alarm.id,
            alarmId = alarm.id,
            triggerAtMillis = triggerAtMillis,
            label = alarm.label,
            soundKey = alarm.soundKey,
            gentleWake = alarm.gentleWake,
            isRepeat = alarm.repeatDaysMask != 0,
            targetTimeStr = targetFormatted,
            wakeWindowMinutes = alarm.wakeWindowMinutes
        )
        return triggerAtMillis
    }

    fun scheduleTestAlarmInOneMinute(context: Context, label: String, wakeWindowMinutes: Int = 20): Long {
        val triggerAtMillis = System.currentTimeMillis() + 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        val timeFormatted = String.format(
            Locale.getDefault(),
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        scheduleAtMillis(
            context = context,
            requestCode = TEST_ALARM_ID,
            alarmId = TEST_ALARM_ID,
            triggerAtMillis = triggerAtMillis,
            label = label,
            soundKey = "chime",
            gentleWake = true,
            isRepeat = false,
            targetTimeStr = timeFormatted,
            wakeWindowMinutes = wakeWindowMinutes
        )
        return triggerAtMillis
    }

    fun scheduleSnooze(
        context: Context,
        alarmId: Int,
        label: String,
        soundKey: String,
        gentleWake: Boolean,
        targetTimeStr: String,
        wakeWindowMinutes: Int
    ) {
        val triggerAtMillis = System.currentTimeMillis() + 5 * 60 * 1000L
        val requestCode = alarmId + 100_000
        scheduleAtMillis(
            context = context,
            requestCode = requestCode,
            alarmId = alarmId,
            triggerAtMillis = triggerAtMillis,
            label = label,
            soundKey = soundKey,
            gentleWake = gentleWake,
            isRepeat = false,
            targetTimeStr = targetTimeStr,
            wakeWindowMinutes = wakeWindowMinutes
        )
    }

    private fun scheduleAtMillis(
        context: Context,
        requestCode: Int,
        alarmId: Int,
        triggerAtMillis: Long,
        label: String,
        soundKey: String,
        gentleWake: Boolean,
        isRepeat: Boolean,
        targetTimeStr: String,
        wakeWindowMinutes: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(
            context = context,
            requestCode = requestCode,
            alarmId = alarmId,
            label = label,
            soundKey = soundKey,
            gentleWake = gentleWake,
            isRepeat = isRepeat,
            targetTimeStr = targetTimeStr,
            wakeWindowMinutes = wakeWindowMinutes
        )

        val showIntent = PendingIntent.getActivity(
            context,
            alarmId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (canScheduleExact(context)) {
            try {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                    pendingIntent
                )
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun cancel(context: Context, alarmId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            alarmId + 100_000,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (snoozePending != null) {
            alarmManager.cancel(snoozePending)
            snoozePending.cancel()
        }
    }

    /**
     * Computes the next alarm trigger timestamp in millis.
     * The alarm rings at the START of the Wake Window (targetTime - wakeWindowMinutes).
     */
    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDaysMask: Int,
        wakeWindowMinutes: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val wakeOffsetMillis = wakeWindowMinutes.coerceAtLeast(0) * 60_000L
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val candidateTarget = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (repeatDaysMask == 0) {
            var triggerMillis = candidateTarget.timeInMillis - wakeOffsetMillis
            if (triggerMillis <= now.timeInMillis) {
                candidateTarget.add(Calendar.DAY_OF_YEAR, 1)
                triggerMillis = candidateTarget.timeInMillis - wakeOffsetMillis
            }
            return triggerMillis
        }

        for (offset in 0..7) {
            val testTarget = (candidateTarget.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dayBit = calendarDayToBit(testTarget.get(Calendar.DAY_OF_WEEK))
            val triggerMillis = testTarget.timeInMillis - wakeOffsetMillis
            if ((repeatDaysMask and (1 shl dayBit)) != 0 && triggerMillis > now.timeInMillis) {
                return triggerMillis
            }
        }

        candidateTarget.add(Calendar.DAY_OF_YEAR, 1)
        return candidateTarget.timeInMillis - wakeOffsetMillis
    }

    private fun calendarDayToBit(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> 0
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        requestCode: Int,
        alarmId: Int,
        label: String,
        soundKey: String,
        gentleWake: Boolean,
        isRepeat: Boolean,
        targetTimeStr: String,
        wakeWindowMinutes: Int
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_ALARM_SOUND, soundKey)
            putExtra(EXTRA_ALARM_GENTLE, gentleWake)
            putExtra(EXTRA_ALARM_IS_REPEAT, isRepeat)
            putExtra(EXTRA_ALARM_TARGET_TIME, targetTimeStr)
            putExtra(EXTRA_ALARM_WAKE_WINDOW, wakeWindowMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
