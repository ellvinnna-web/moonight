package com.example.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.MooMascot
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleContainer
import com.example.ui.theme.MoonPurpleSoft
import com.example.ui.theme.MoonightBackgroundBrush
import com.example.ui.theme.MoonightTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.example.util.LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0)
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
            ?: getString(R.string.alarm_default_label)
        val soundKey = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOUND) ?: "chime"
        val gentleWake = intent.getBooleanExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, true)
        val targetTimeStr = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME) ?: ""
        val wakeWindowMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, 20)

        setContent {
            MoonightTheme {
                val isRinging by AlarmAudioPlayer.isRinging.collectAsStateWithLifecycle()
                var currentTimeText by remember {
                    mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                }

                LaunchedEffect(Unit) {
                    while (isActive) {
                        currentTimeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                        delay(1000L)
                    }
                }

                LaunchedEffect(isRinging) {
                    if (!isRinging) {
                        delay(300L)
                        if (!AlarmAudioPlayer.isRinging.value) {
                            finish()
                        }
                    }
                }

                val pulse = rememberInfiniteTransition(label = "alarm_pulse")
                val scale by pulse.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "alarm_scale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MoonightBackgroundBrush)
                        .safeDrawingPadding()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .scale(scale),
                            contentAlignment = Alignment.Center
                        ) {
                            MooMascot(
                                isAwake = true,
                                size = 148.dp
                            )
                        }

                        Spacer(modifier = Modifier.height(26.dp))

                        Text(
                            text = stringResource(R.string.alarm_ringing_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MoonPurpleAccent
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = currentTimeText,
                            style = MaterialTheme.typography.displayLarge,
                            color = CreamText
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = CreamTextMuted,
                            textAlign = TextAlign.Center
                        )

                        if (targetTimeStr.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.alarm_ringing_window_note, targetTimeStr),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MoonPurpleSoft,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(44.dp))

                        Button(
                            onClick = { dismissAlarm(alarmId) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .testTag("alarm_ring_dismiss_button"),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoonPurpleAccent,
                                contentColor = CreamText
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AlarmOff,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                            Text(
                                text = stringResource(R.string.alarm_dismiss),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedButton(
                            onClick = {
                                snoozeAlarm(
                                    alarmId = alarmId,
                                    label = label,
                                    soundKey = soundKey,
                                    gentleWake = gentleWake,
                                    targetTimeStr = targetTimeStr,
                                    wakeWindowMinutes = wakeWindowMinutes
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .testTag("alarm_ring_snooze_button"),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Snooze,
                                contentDescription = null,
                                tint = CreamText,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                            Text(
                                text = stringResource(R.string.alarm_snooze_5m),
                                style = MaterialTheme.typography.titleMedium,
                                color = CreamText
                            )
                        }
                    }
                }
            }
        }
    }

    private fun dismissAlarm(alarmId: Int) {
        val stopIntent = Intent(this, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_DISMISS
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        }
        startService(stopIntent)
        finish()
    }

    private fun snoozeAlarm(
        alarmId: Int,
        label: String,
        soundKey: String,
        gentleWake: Boolean,
        targetTimeStr: String,
        wakeWindowMinutes: Int
    ) {
        val snoozeIntent = Intent(this, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_SNOOZE
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_ALARM_SOUND, soundKey)
            putExtra(AlarmScheduler.EXTRA_ALARM_GENTLE, gentleWake)
            putExtra(AlarmScheduler.EXTRA_ALARM_TARGET_TIME, targetTimeStr)
            putExtra(AlarmScheduler.EXTRA_ALARM_WAKE_WINDOW, wakeWindowMinutes)
        }
        startService(snoozeIntent)
        finish()
    }
}
