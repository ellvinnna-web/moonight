package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.SleepCycleCalculator
import com.example.audio.SleepSoundId
import com.example.data.local.SnoreRecordingEntity
import com.example.sleep.BedtimeReminderScheduler
import com.example.ui.components.MoonightTopBar
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleContainer
import com.example.ui.theme.MoonPurpleSoft
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightCardSurface
import com.example.ui.theme.NightDeepTop
import com.example.ui.theme.SleepAmber
import com.example.ui.theme.SleepGreen
import com.example.ui.viewmodel.MoonightUiState
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: MoonightUiState,
    onNavigateToSleep: () -> Unit,
    onNavigateToAlarm: () -> Unit,
    onNavigateToSound: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onPlaySnoreClip: (SnoreRecordingEntity, () -> Unit) -> Unit,
    onDeleteSnoreClip: (SnoreRecordingEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val greetingRes = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> R.string.greeting_morning
            in 11..14 -> R.string.greeting_afternoon
            in 15..18 -> R.string.greeting_evening
            else -> R.string.greeting_night
        }
    }

    val tipRes = remember {
        val tips = listOf(
            R.string.home_tip_1,
            R.string.home_tip_2,
            R.string.home_tip_3,
            R.string.home_tip_4
        )
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        tips[dayOfYear % tips.size]
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            MoonightTopBar(
                title = stringResource(greetingRes),
                subtitle = stringResource(R.string.home_subtitle),
                onAboutClick = onNavigateToAbout,
                showMoo = true,
                isMooAwake = uiState.isMooAwake
            )

            // Hero Card with night sky illustration
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(1.dp, NightBorder, RoundedCornerShape(28.dp))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_night_sky_banner),
                        contentDescription = stringResource(R.string.cd_night_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        NightDeepTop.copy(alpha = 0.15f),
                                        NightCardSurface.copy(alpha = 0.95f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Spacer(modifier = Modifier.height(64.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.home_next_alarm_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MoonPurpleSoft
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (uiState.nextAlarm != null) {
                                    val alarm = uiState.nextAlarm.alarm
                                    val timeText = String.format(
                                        Locale.getDefault(),
                                        "%02d:%02d",
                                        alarm.hour,
                                        alarm.minute
                                    )
                                    val bedTimeText = String.format(
                                        Locale.getDefault(),
                                        "%02d:%02d",
                                        uiState.nextAlarm.recommendedBedHour,
                                        uiState.nextAlarm.recommendedBedMinute
                                    )
                                    val (startH, startM) = SleepCycleCalculator.computeWakeWindowStart(
                                        alarm.hour,
                                        alarm.minute,
                                        alarm.wakeWindowMinutes
                                    )
                                    val startStr = String.format(
                                        Locale.getDefault(),
                                        "%02d:%02d",
                                        startH,
                                        startM
                                    )
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.displayMedium,
                                        color = CreamText
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.alarm_wake_window_badge,
                                            alarm.wakeWindowMinutes,
                                            startStr
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MoonPurpleSoft
                                    )
                                    Text(
                                        text = stringResource(R.string.home_recommended_bedtime, bedTimeText),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CreamTextMuted
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.home_no_alarm),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CreamText
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = onNavigateToSleep,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoonPurpleAccent,
                                contentColor = CreamText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("home_start_sleep_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (uiState.activeSleep.startTimeMillis != null) {
                                    stringResource(R.string.sleep_tracking_active)
                                } else {
                                    stringResource(R.string.home_start_sleep_cta)
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Actions Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateToAlarm,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("home_quick_alarm_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MoonPurpleSoft,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_quick_alarm_cta),
                        color = CreamText,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onNavigateToSound,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("home_quick_sound_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MoonPurpleSoft,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_quick_sound_cta),
                        color = CreamText,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Bedtime Reminder Badge (if enabled)
            if (uiState.activeSleep.bedtimeReminderEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                val bedStr = BedtimeReminderScheduler.formatClock(
                    uiState.activeSleep.bedtimeHour,
                    uiState.activeSleep.bedtimeMinute
                )
                val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(
                    uiState.activeSleep.bedtimeHour,
                    uiState.activeSleep.bedtimeMinute
                )
                val remStr = BedtimeReminderScheduler.formatClock(remH, remM)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(NightCardSurface)
                        .border(1.dp, NightBorder, RoundedCornerShape(18.dp))
                        .clickable(onClick = onNavigateToSleep)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = SleepGreen
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.home_bedtime_reminder_badge, bedStr, remStr),
                        style = MaterialTheme.typography.bodyLarge,
                        color = CreamText
                    )
                }
            }

            // Active Sound Pill (built-in, local phone audio, or YouTube)
            val activeSound = uiState.soundState.activeSound
            val activeLocalTitle = uiState.soundState.activeLocalAudioTitle
            val activeYtTitle = if (uiState.soundState.isYouTubePlaying) uiState.soundState.activeYouTube?.title else null
            val activeAudioBadge: String? = when {
                activeSound != null && uiState.soundState.isPlaying ->
                    stringResource(R.string.home_sound_playing_badge, stringResource(soundTitleRes(activeSound)))
                activeLocalTitle != null && uiState.soundState.isPlaying ->
                    stringResource(R.string.home_sound_playing_badge, activeLocalTitle)
                activeYtTitle != null ->
                    stringResource(R.string.sound_yt_playing_badge, activeYtTitle)
                else -> null
            }
            if (activeAudioBadge != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MoonPurpleContainer)
                        .clickable(onClick = onNavigateToSound)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = SleepGreen
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = activeAudioBadge,
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Today's Sleep Summary Card on Home
            if (uiState.todaySummary != null) {
                TodaySleepSummaryCard(
                    session = uiState.todaySummary,
                    isMooAwake = uiState.isMooAwake,
                    snoreRecordings = uiState.snoreRecordings,
                    playingClipId = uiState.playingSnoreClipId,
                    onPlaySnoreClip = { clip ->
                        onPlaySnoreClip(clip) {
                            onShowMessage(context.getString(R.string.sleep_snore_play_error))
                        }
                    },
                    onDeleteSnoreClip = { clip ->
                        onDeleteSnoreClip(clip)
                        onShowMessage(context.getString(R.string.sleep_snore_deleted_toast))
                    },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            } else {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.home_last_sleep_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = CreamText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.home_no_sleep_yet),
                            style = MaterialTheme.typography.bodyLarge,
                            color = CreamTextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Student Sleep Tip Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardElevated.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = SleepAmber,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.home_tip_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = CreamText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(tipRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = CreamTextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

fun soundTitleRes(soundId: SleepSoundId): Int = when (soundId) {
    SleepSoundId.RAIN -> R.string.sound_rain_title
    SleepSoundId.WAVES -> R.string.sound_waves_title
    SleepSoundId.FOREST -> R.string.sound_forest_title
    SleepSoundId.CAMPFIRE -> R.string.sound_campfire_title
    SleepSoundId.WIND -> R.string.sound_wind_title
    SleepSoundId.FAN -> R.string.sound_fan_title
    SleepSoundId.DRONE -> R.string.sound_drone_title
}
