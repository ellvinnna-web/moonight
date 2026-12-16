package com.example.sleep

import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.MoonightApp
import com.example.R
import com.example.data.local.SleepSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

class SleepTrackingService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastMovementEventAt: Long = 0L
    private var screenReceiverRegistered: Boolean = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = System.currentTimeMillis()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> SleepTrackingStateHolder.onScreenOff(now)
                Intent.ACTION_SCREEN_ON -> SleepTrackingStateHolder.onScreenOn(now)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.example.util.LocaleHelper.wrapContext(newBase))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_AND_SAVE -> {
                stopAndSaveSession()
                return START_NOT_STICKY
            }
            ACTION_CANCEL -> {
                cancelSession()
                return START_NOT_STICKY
            }
            else -> startTrackingForeground(intent)
        }
        return START_STICKY
    }

    private fun startTrackingForeground(intent: Intent?) {
        val app = applicationContext as MoonightApp
        val wantMic = intent?.getBooleanExtra(EXTRA_USE_MIC, app.noiseMonitor.hasMicPermission())
            ?: app.noiseMonitor.hasMicPermission()
        val micAllowed = wantMic && app.noiseMonitor.hasMicPermission()
        val extraStart = intent?.getLongExtra(EXTRA_SESSION_START, 0L) ?: 0L

        val openIntent = PendingIntent.getActivity(
            this,
            5100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            5101,
            Intent(this, SleepTrackingService::class.java).apply {
                action = ACTION_STOP_AND_SAVE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, MoonightApp.CHANNEL_SLEEP)
            .setSmallIcon(R.drawable.ic_moonight_icon_src)
            .setContentTitle(getString(R.string.notif_sleep_active_title))
            .setContentText(getString(R.string.notif_sleep_active_body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.sleep_wake_button), stopIntent)
            .build()

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (micAllowed) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
        } else {
            0
        }

        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)

        if (!SleepTrackingStateHolder.state.value.isServiceRunning) {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            val isScreenOff = pm != null && !pm.isInteractive
            SleepTrackingStateHolder.resetForStart(isScreenOff, System.currentTimeMillis())
        }

        if (micAllowed) {
            if (extraStart > 0L) {
                app.noiseMonitor.startMonitoring(recordSnoreClips = true, sessionStartMillis = extraStart)
            } else {
                serviceScope.launch {
                    val prefs = app.repository.activeSleepPrefs.first()
                    if (prefs.micEnabled && app.noiseMonitor.hasMicPermission()) {
                        val sessionStart = prefs.startTimeMillis ?: System.currentTimeMillis()
                        app.noiseMonitor.startMonitoring(recordSnoreClips = true, sessionStartMillis = sessionStart)
                    }
                }
            }
        }

        registerAccelerometer()
        registerScreenStateReceiver()
    }

    private fun registerAccelerometer() {
        if (sensorManager != null) return
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensorManager = sm
        accelerometer = accel
        sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_NORMAL)
    }

    private fun registerScreenStateReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val magnitude = sqrt(
            (values[0] * values[0] + values[1] * values[1] + values[2] * values[2]).toDouble()
        )
        val delta = abs(magnitude - SensorManager.GRAVITY_EARTH)
        if (delta > 1.25) {
            val now = System.currentTimeMillis()
            if (now - lastMovementEventAt >= 5000L) {
                lastMovementEventAt = now
                SleepTrackingStateHolder.recordMovement()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun stopAndSaveSession() {
        cleanupSensorsAndReceiver()
        val app = applicationContext as MoonightApp
        val endMillis = System.currentTimeMillis()
        val (movementCount, screenOffMinutes) = SleepTrackingStateHolder.snapshotAndClear(endMillis)
        val noiseSnapshot = app.noiseMonitor.stopMonitoring()

        serviceScope.launch {
            try {
                val activePrefs = app.repository.activeSleepPrefs.first()
                val startMillis = activePrefs.startTimeMillis
                if (startMillis != null && startMillis > 0L) {
                    val durationMinutes = (((endMillis - startMillis) / 60_000L).toInt())
                        .coerceAtLeast(1)
                    val qualityScore = computeAutoQuality(
                        durationMinutes = durationMinutes,
                        targetMinutes = activePrefs.targetMinutes,
                        movementCount = movementCount
                    )
                    val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        .format(Date(endMillis))

                    val session = SleepSessionEntity(
                        startTimeMillis = startMillis,
                        endTimeMillis = endMillis,
                        durationMinutes = durationMinutes,
                        qualityScore = qualityScore,
                        targetMinutes = activePrefs.targetMinutes,
                        noiseEventsCount = noiseSnapshot.noiseEventsCount,
                        peakDecibel = noiseSnapshot.peakDb,
                        tagKey = activePrefs.tagKey,
                        movementCount = movementCount,
                        screenOffMinutes = screenOffMinutes,
                        dateKey = dateKey
                    )
                    app.repository.insertSleepSession(session)
                    app.repository.clearActiveSleep()
                }
            } finally {
                ServiceCompat.stopForeground(this@SleepTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun cancelSession() {
        cleanupSensorsAndReceiver()
        SleepTrackingStateHolder.clear()
        val app = applicationContext as MoonightApp
        app.noiseMonitor.stopMonitoring()
        serviceScope.launch {
            try {
                val activePrefs = app.repository.activeSleepPrefs.first()
                val startMillis = activePrefs.startTimeMillis
                if (startMillis != null && startMillis > 0L) {
                    val clips = app.repository.getSnoreRecordingsForSession(startMillis)
                    clips.forEach { clip ->
                        runCatching { File(clip.filePath).delete() }
                    }
                    app.repository.deleteSnoreRecordingsForSession(startMillis)
                }
                app.repository.clearActiveSleep()
            } finally {
                ServiceCompat.stopForeground(this@SleepTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun cleanupSensorsAndReceiver() {
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) {
        } finally {
            sensorManager = null
            accelerometer = null
        }
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: Exception) {
            } finally {
                screenReceiverRegistered = false
            }
        }
    }

    override fun onDestroy() {
        cleanupSensorsAndReceiver()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4202
        const val ACTION_START = "com.kelompok2.moonight.ACTION_START_SLEEP_TRACKING"
        const val ACTION_STOP_AND_SAVE = "com.kelompok2.moonight.ACTION_STOP_AND_SAVE_SLEEP_TRACKING"
        const val ACTION_CANCEL = "com.kelompok2.moonight.ACTION_CANCEL_SLEEP_TRACKING"
        const val EXTRA_USE_MIC = "extra_use_mic"
        const val EXTRA_SESSION_START = "extra_session_start"

        fun start(context: Context, useMic: Boolean = false, sessionStartMillis: Long = System.currentTimeMillis()) {
            val intent = Intent(context, SleepTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_USE_MIC, useMic)
                putExtra(EXTRA_SESSION_START, sessionStartMillis)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAndSave(context: Context) {
            val intent = Intent(context, SleepTrackingService::class.java).apply {
                action = ACTION_STOP_AND_SAVE
            }
            context.startService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, SleepTrackingService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }

        fun computeAutoQuality(durationMinutes: Int, targetMinutes: Int, movementCount: Int): Int {
            val ratio = durationMinutes.toFloat() / targetMinutes.coerceAtLeast(60).toFloat()
            val movementPenalty = if (movementCount > 45) 1 else 0
            val base = when {
                ratio >= 0.95f -> 5
                ratio >= 0.80f -> 4
                ratio >= 0.60f -> 3
                ratio >= 0.35f -> 2
                else -> 1
            }
            return (base - movementPenalty).coerceIn(1, 5)
        }
    }
}
