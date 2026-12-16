package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.SleepSessionEntity
import com.example.data.local.SnoreRecordingEntity
import com.example.sleep.BedtimeReminderScheduler
import com.example.ui.components.MooMascot
import com.example.ui.components.MoonightTopBar
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.components.formatDurationLabel
import com.example.ui.components.formatDurationLongLabel
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleContainer
import com.example.ui.theme.MoonPurpleSoft
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightCardSurface
import com.example.ui.theme.SleepAmber
import com.example.ui.theme.SleepGreen
import com.example.ui.theme.SleepRose
import com.example.ui.viewmodel.MoonightUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PowerSavingDarkBg = Color(0xFF03050D)
private val PowerSavingCardBg = Color(0xFF0B0F1F)

private enum class SleepNotifPurpose { NONE, BEDTIME_REMINDER, SLEEP_TRACKING }

@Composable
fun SleepScreen(
    uiState: MoonightUiState,
    hasMicPermission: () -> Boolean,
    onSelectTargetMinutes: (Int) -> Unit,
    onSelectTag: (String) -> Unit,
    onMicToggle: (Boolean) -> Unit,
    onSaveBedtimeReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onStartSleep: () -> Unit,
    onWakeUpAndSave: () -> Unit,
    onCancelSleep: () -> Unit,
    onSaveManualSleep: (startH: Int, startM: Int, endH: Int, endM: Int, quality: Int) -> Unit,
    onPlaySnoreClip: (SnoreRecordingEntity, () -> Unit) -> Unit,
    onDeleteSnoreClip: (SnoreRecordingEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    onNavigateToAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMicRationale by remember { mutableStateOf(false) }
    var showBedtimeDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }

    var notifPurpose by remember { mutableStateOf(SleepNotifPurpose.NONE) }
    var pendingNotifAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        val action = pendingNotifAction
        pendingNotifAction = null
        action?.invoke()
    }

    fun runWithNotifPermission(purpose: SleepNotifPurpose, action: () -> Unit) {
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotif) {
            pendingNotifAction = action
            notifPurpose = purpose
        } else {
            action()
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onMicToggle(true)
        } else {
            onMicToggle(false)
            onShowMessage(context.getString(R.string.perm_mic_denied_hint))
        }
    }

    val isTracking = uiState.activeSleep.startTimeMillis != null

    if (isTracking) {
        PowerSavingSleepTrackingView(
            elapsedSeconds = uiState.elapsedSleepSeconds,
            movementCount = uiState.sleepTrackingLive.movementCount,
            screenOffMinutes = uiState.sleepTrackingLive.totalScreenOffMinutes(),
            micEnabled = uiState.activeSleep.micEnabled,
            currentDb = uiState.noiseState.currentDb,
            noiseEventsCount = uiState.noiseState.noiseEventsCount,
            recordedClipsCount = uiState.noiseState.recordedClipsCount,
            onWakeUp = {
                onWakeUpAndSave()
                onShowMessage(context.getString(R.string.sleep_saved_toast))
            },
            onCancel = onCancelSleep,
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 600.dp)) {
                MoonightTopBar(
                    title = stringResource(R.string.sleep_title),
                    subtitle = stringResource(R.string.sleep_subtitle),
                    onAboutClick = onNavigateToAbout
                )

                IdleSleepSetupView(
                    todaySummary = uiState.todaySummary,
                    isMooAwake = uiState.isMooAwake,
                    snoreRecordings = uiState.snoreRecordings,
                    playingClipId = uiState.playingSnoreClipId,
                    bedtimeEnabled = uiState.activeSleep.bedtimeReminderEnabled,
                    bedtimeHour = uiState.activeSleep.bedtimeHour,
                    bedtimeMinute = uiState.activeSleep.bedtimeMinute,
                    targetMinutes = uiState.activeSleep.targetMinutes,
                    tagKey = uiState.activeSleep.tagKey,
                    micEnabled = uiState.activeSleep.micEnabled,
                    onToggleBedtime = { enable ->
                        if (!enable) {
                            onSaveBedtimeReminder(
                                false,
                                uiState.activeSleep.bedtimeHour,
                                uiState.activeSleep.bedtimeMinute
                            )
                            onShowMessage(context.getString(R.string.sleep_bedtime_disabled_toast))
                        } else {
                            runWithNotifPermission(SleepNotifPurpose.BEDTIME_REMINDER) {
                                onSaveBedtimeReminder(
                                    true,
                                    uiState.activeSleep.bedtimeHour,
                                    uiState.activeSleep.bedtimeMinute
                                )
                                val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(
                                    uiState.activeSleep.bedtimeHour,
                                    uiState.activeSleep.bedtimeMinute
                                )
                                onShowMessage(
                                    context.getString(
                                        R.string.sleep_bedtime_saved_toast,
                                        BedtimeReminderScheduler.formatClock(remH, remM)
                                    )
                                )
                            }
                        }
                    },
                    onEditBedtime = { showBedtimeDialog = true },
                    onSelectTarget = onSelectTargetMinutes,
                    onSelectTag = onSelectTag,
                    onMicCheckedChange = { wantEnable ->
                        if (!wantEnable) {
                            onMicToggle(false)
                        } else if (hasMicPermission()) {
                            onMicToggle(true)
                        } else {
                            showMicRationale = true
                        }
                    },
                    onStartSleep = {
                        runWithNotifPermission(SleepNotifPurpose.SLEEP_TRACKING) {
                            onStartSleep()
                        }
                    },
                    onOpenManual = { showManualDialog = true },
                    onPlaySnoreClip = { clip ->
                        onPlaySnoreClip(clip) {
                            onShowMessage(context.getString(R.string.sleep_snore_play_error))
                        }
                    },
                    onDeleteSnoreClip = { clip ->
                        onDeleteSnoreClip(clip)
                        onShowMessage(context.getString(R.string.sleep_snore_deleted_toast))
                    }
                )
            }
        }
    }

    if (notifPurpose != SleepNotifPurpose.NONE) {
        val descRes = if (notifPurpose == SleepNotifPurpose.BEDTIME_REMINDER) {
            R.string.perm_notif_bedtime_desc
        } else {
            R.string.perm_notif_sleep_desc
        }
        PermissionRationaleDialog(
            title = stringResource(R.string.perm_notif_title),
            description = stringResource(descRes),
            confirmLabel = stringResource(R.string.perm_allow),
            onConfirm = {
                notifPurpose = SleepNotifPurpose.NONE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val action = pendingNotifAction
                    pendingNotifAction = null
                    action?.invoke()
                }
            },
            onDismiss = {
                notifPurpose = SleepNotifPurpose.NONE
                val action = pendingNotifAction
                pendingNotifAction = null
                action?.invoke()
            }
        )
    }

    if (showMicRationale) {
        PermissionRationaleDialog(
            title = stringResource(R.string.perm_mic_title),
            description = stringResource(R.string.perm_mic_desc),
            confirmLabel = stringResource(R.string.perm_allow),
            onConfirm = {
                showMicRationale = false
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = {
                showMicRationale = false
                onMicToggle(false)
            }
        )
    }

    if (showBedtimeDialog) {
        BedtimePickerDialog(
            initialHour = uiState.activeSleep.bedtimeHour,
            initialMinute = uiState.activeSleep.bedtimeMinute,
            onDismiss = { showBedtimeDialog = false },
            onSave = { h, m ->
                showBedtimeDialog = false
                runWithNotifPermission(SleepNotifPurpose.BEDTIME_REMINDER) {
                    onSaveBedtimeReminder(true, h, m)
                    val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(h, m)
                    onShowMessage(
                        context.getString(
                            R.string.sleep_bedtime_saved_toast,
                            BedtimeReminderScheduler.formatClock(remH, remM)
                        )
                    )
                }
            }
        )
    }

    if (showManualDialog) {
        ManualSleepDialog(
            onDismiss = { showManualDialog = false },
            onSave = { sH, sM, eH, eM, q ->
                showManualDialog = false
                onSaveManualSleep(sH, sM, eH, eM, q)
                onShowMessage(context.getString(R.string.sleep_saved_toast))
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleSleepSetupView(
    todaySummary: SleepSessionEntity?,
    isMooAwake: Boolean,
    snoreRecordings: List<SnoreRecordingEntity>,
    playingClipId: Long?,
    bedtimeEnabled: Boolean,
    bedtimeHour: Int,
    bedtimeMinute: Int,
    targetMinutes: Int,
    tagKey: String,
    micEnabled: Boolean,
    onToggleBedtime: (Boolean) -> Unit,
    onEditBedtime: () -> Unit,
    onSelectTarget: (Int) -> Unit,
    onSelectTag: (String) -> Unit,
    onMicCheckedChange: (Boolean) -> Unit,
    onStartSleep: () -> Unit,
    onOpenManual: () -> Unit,
    onPlaySnoreClip: (SnoreRecordingEntity) -> Unit,
    onDeleteSnoreClip: (SnoreRecordingEntity) -> Unit
) {
    val targetOptions = listOf(
        360 to stringResource(R.string.sleep_target_hours, "6"),
        420 to stringResource(R.string.sleep_target_hours, "7"),
        450 to stringResource(R.string.sleep_target_hours, "7.5"),
        480 to stringResource(R.string.sleep_target_hours, "8"),
        25 to stringResource(R.string.sleep_target_nap)
    )

    val tagOptions = listOf(
        "calm" to stringResource(R.string.sleep_tag_calm),
        "study" to stringResource(R.string.sleep_tag_study),
        "tired" to stringResource(R.string.sleep_tag_tired),
        "nap" to stringResource(R.string.sleep_tag_nap)
    )

    val bedtimeStr = BedtimeReminderScheduler.formatClock(bedtimeHour, bedtimeMinute)
    val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(bedtimeHour, bedtimeMinute)
    val reminderStr = BedtimeReminderScheduler.formatClock(remH, remM)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Big primary Start Sleep button right at the top for sleepy convenience
        Button(
            onClick = onStartSleep,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MoonPurpleAccent,
                contentColor = CreamText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("start_sleep_session_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.sleep_start_button),
                style = MaterialTheme.typography.headlineMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sleep Summary Card (if user woke up today / has recent session)
        if (todaySummary != null) {
            TodaySleepSummaryCard(
                session = todaySummary,
                isMooAwake = isMooAwake,
                snoreRecordings = snoreRecordings,
                playingClipId = playingClipId,
                onPlaySnoreClip = onPlaySnoreClip,
                onDeleteSnoreClip = onDeleteSnoreClip
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Bedtime Reminder Card (30 mins before chosen bedtime)
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = NightCardSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (bedtimeEnabled) MoonPurpleAccent.copy(alpha = 0.45f) else NightBorder,
                    RoundedCornerShape(24.dp)
                )
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onEditBedtime)
                .testTag("bedtime_reminder_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = if (bedtimeEnabled) SleepGreen else MoonPurpleSoft,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sleep_bedtime_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (bedtimeEnabled) {
                            "$bedtimeStr • ${stringResource(R.string.sleep_bedtime_desc, reminderStr)}"
                        } else {
                            stringResource(R.string.sleep_bedtime_off)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = bedtimeEnabled,
                    onCheckedChange = onToggleBedtime,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CreamText,
                        checkedTrackColor = MoonPurpleAccent
                    ),
                    modifier = Modifier.testTag("bedtime_reminder_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Target Sleep Duration & Tag Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = NightCardSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.sleep_target_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    targetOptions.forEach { (mins, label) ->
                        FilterChip(
                            selected = targetMinutes == mins,
                            onClick = { onSelectTarget(mins) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleAccent,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.sleep_tag_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tagOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = tagKey == key,
                            onClick = { onSelectTag(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleContainer,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Optional Mic Snore/Noise Detection Toggle Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = NightCardSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = MoonPurpleSoft,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sleep_mic_toggle),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.sleep_mic_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = micEnabled,
                    onCheckedChange = onMicCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CreamText,
                        checkedTrackColor = MoonPurpleAccent
                    ),
                    modifier = Modifier.testTag("sleep_mic_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onOpenManual,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("manual_sleep_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.EditCalendar,
                contentDescription = null,
                tint = MoonPurpleSoft,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.sleep_manual_button),
                style = MaterialTheme.typography.titleMedium,
                color = CreamText
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun TodaySleepSummaryCard(
    session: SleepSessionEntity,
    modifier: Modifier = Modifier,
    isMooAwake: Boolean = false,
    snoreRecordings: List<SnoreRecordingEntity> = emptyList(),
    playingClipId: Long? = null,
    onPlaySnoreClip: (SnoreRecordingEntity) -> Unit = {},
    onDeleteSnoreClip: (SnoreRecordingEntity) -> Unit = {}
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val clipTimeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val bedtimeStr = timeFmt.format(Date(session.startTimeMillis))
    val waketimeStr = timeFmt.format(Date(session.endTimeMillis))
    val sessionClips = remember(snoreRecordings, session.startTimeMillis) {
        snoreRecordings
            .filter { it.sessionStartMillis == session.startTimeMillis }
            .sortedBy { it.recordedAtMillis }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = NightCardSurface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MoonPurpleAccent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .testTag("today_sleep_summary_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sleep_summary_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CreamText,
                    modifier = Modifier.weight(1f)
                )
                if (isMooAwake) {
                    MooMascot(
                        isAwake = true,
                        size = 44.dp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.sleep_summary_duration_label),
                style = MaterialTheme.typography.labelMedium,
                color = MoonPurpleSoft
            )
            Text(
                text = formatDurationLongLabel(session.durationMinutes),
                style = MaterialTheme.typography.headlineLarge,
                color = CreamText
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NightCardElevated)
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sleep_summary_bedtime_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamTextMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = bedtimeStr,
                        style = MaterialTheme.typography.titleLarge,
                        color = CreamText
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NightCardElevated)
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sleep_summary_waketime_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamTextMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = waketimeStr,
                        style = MaterialTheme.typography.titleLarge,
                        color = SleepGreen
                    )
                }
            }

            if (session.movementCount > 0 || session.screenOffMinutes > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        R.string.sleep_summary_sensor_note,
                        session.movementCount,
                        session.screenOffMinutes
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamTextMuted
                )
            }

            if (sessionClips.isNotEmpty() || session.peakDecibel > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.sleep_snore_clips_title, sessionClips.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (sessionClips.isEmpty()) {
                    Text(
                        text = stringResource(R.string.sleep_snore_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sessionClips.forEach { clip ->
                            val isPlaying = playingClipId == clip.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(NightCardElevated)
                                    .border(
                                        1.dp,
                                        if (isPlaying) SleepGreen.copy(alpha = 0.65f) else NightBorder,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("snore_clip_item_${clip.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (isPlaying) SleepGreen else MoonPurpleSoft,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = clipTimeFmt.format(Date(clip.recordedAtMillis)),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CreamText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.sleep_snore_clip_meta,
                                            clip.durationSeconds,
                                            clip.peakDecibel
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CreamTextMuted
                                    )
                                }
                                IconButton(
                                    onClick = { onPlaySnoreClip(clip) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("play_snore_clip_${clip.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying) R.string.cd_stop else R.string.cd_play
                                        ),
                                        tint = if (isPlaying) SleepGreen else MoonPurpleSoft
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSnoreClip(clip) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_snore_clip_${clip.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = SleepRose.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerSavingSleepTrackingView(
    elapsedSeconds: Long,
    movementCount: Int,
    screenOffMinutes: Int,
    micEnabled: Boolean,
    currentDb: Int,
    noiseEventsCount: Int,
    recordedClipsCount: Int,
    onWakeUp: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "sleep_pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moon_breathe"
    )

    val currentClock = remember(elapsedSeconds) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val elapsedMinutes = (elapsedSeconds / 60L).toInt()
    val elapsedText = formatDurationLabel(elapsedMinutes)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PowerSavingDarkBg)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(PowerSavingCardBg)
                    .border(1.dp, MoonPurpleAccent.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                MooMascot(
                    isAwake = false,
                    size = 104.dp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = currentClock,
                style = MaterialTheme.typography.displayLarge,
                color = CreamText.copy(alpha = 0.85f)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.sleep_tracking_active),
                style = MaterialTheme.typography.titleMedium,
                color = MoonPurpleSoft.copy(alpha = 0.8f)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.sleep_tracking_elapsed, elapsedText),
                style = MaterialTheme.typography.bodyLarge,
                color = CreamTextMuted.copy(alpha = 0.75f)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(PowerSavingCardBg)
                    .border(1.dp, NightBorder.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = SleepGreen.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.sleep_tracking_sensors_status,
                            movementCount,
                            screenOffMinutes
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted.copy(alpha = 0.85f)
                    )
                }

                if (micEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${stringResource(R.string.sleep_mic_active, currentDb)} • ${
                            stringResource(R.string.sleep_mic_events, noiseEventsCount)
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SleepGreen.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.sleep_mic_clips_saved, recordedClipsCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MoonPurpleSoft.copy(alpha = 0.9f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.sleep_tracking_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = CreamTextMuted.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(34.dp))

            Button(
                onClick = onWakeUp,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MoonPurpleAccent,
                    contentColor = CreamText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("wake_and_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbTwilight,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.sleep_wake_button),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cancel_sleep_button")
            ) {
                Text(
                    text = stringResource(R.string.sleep_cancel_tracking),
                    color = CreamTextMuted.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
internal fun BedtimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int) -> Unit
) {
    var hour by remember { mutableIntStateOf(initialHour) }
    var minute by remember { mutableIntStateOf(initialMinute) }
    val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(hour, minute)
    val remStr = BedtimeReminderScheduler.formatClock(remH, remM)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightCardElevated,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.sleep_bedtime_dialog_title),
                style = MaterialTheme.typography.headlineMedium,
                color = CreamText
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_hour),
                        value = hour,
                        onIncrement = { hour = (hour + 1) % 24 },
                        onDecrement = { hour = (hour + 23) % 24 },
                        tagPrefix = "bedtime_hour"
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.displayMedium,
                        color = CreamText,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_minute),
                        value = minute,
                        onIncrement = { minute = (minute + 5) % 60 },
                        onDecrement = { minute = (minute + 55) % 60 },
                        tagPrefix = "bedtime_minute"
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.sleep_bedtime_preview, remStr),
                    style = MaterialTheme.typography.titleMedium,
                    color = SleepGreen,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(hour, minute) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MoonPurpleAccent,
                    contentColor = CreamText
                ),
                modifier = Modifier.testTag("save_bedtime_reminder_button")
            ) {
                Text(stringResource(R.string.sleep_bedtime_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.alarm_cancel), color = CreamTextMuted)
            }
        }
    )
}

@Composable
private fun ManualSleepDialog(
    onDismiss: () -> Unit,
    onSave: (startH: Int, startM: Int, endH: Int, endM: Int, quality: Int) -> Unit
) {
    var startHour by remember { mutableIntStateOf(23) }
    var startMin by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(6) }
    var endMin by remember { mutableIntStateOf(30) }
    var quality by remember { mutableIntStateOf(4) }

    val startTotal = startHour * 60 + startMin
    val endTotal = endHour * 60 + endMin
    val durationMins = if (endTotal > startTotal) endTotal - startTotal else (1440 - startTotal + endTotal)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightCardElevated,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.sleep_manual_title),
                style = MaterialTheme.typography.headlineMedium,
                color = CreamText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.sleep_manual_start),
                    style = MaterialTheme.typography.labelLarge,
                    color = MoonPurpleSoft
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_hour),
                        value = startHour,
                        onIncrement = { startHour = (startHour + 1) % 24 },
                        onDecrement = { startHour = (startHour + 23) % 24 },
                        tagPrefix = "manual_start_hour"
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.headlineLarge,
                        color = CreamText,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_minute),
                        value = startMin,
                        onIncrement = { startMin = (startMin + 15) % 60 },
                        onDecrement = { startMin = (startMin + 45) % 60 },
                        tagPrefix = "manual_start_min"
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.sleep_manual_end),
                    style = MaterialTheme.typography.labelLarge,
                    color = MoonPurpleSoft
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_hour),
                        value = endHour,
                        onIncrement = { endHour = (endHour + 1) % 24 },
                        onDecrement = { endHour = (endHour + 23) % 24 },
                        tagPrefix = "manual_end_hour"
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.headlineLarge,
                        color = CreamText,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_minute),
                        value = endMin,
                        onIncrement = { endMin = (endMin + 15) % 60 },
                        onDecrement = { endMin = (endMin + 45) % 60 },
                        tagPrefix = "manual_end_min"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(
                        R.string.sleep_manual_duration,
                        formatDurationLabel(durationMins)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = SleepGreen
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    (1..5).forEach { score ->
                        val active = score <= quality
                        IconButton(onClick = { quality = score }) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = score.toString(),
                                tint = if (active) SleepAmber else CreamTextMuted.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(startHour, startMin, endHour, endMin, quality) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MoonPurpleAccent,
                    contentColor = CreamText
                ),
                modifier = Modifier.testTag("save_manual_sleep_button")
            ) {
                Text(stringResource(R.string.sleep_save_session))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.alarm_cancel), color = CreamTextMuted)
            }
        }
    )
}
