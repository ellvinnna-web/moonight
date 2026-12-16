package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.alarm.AiBedtimeItem
import com.example.alarm.AlarmScheduler
import com.example.alarm.BedtimeRecommendationSource
import com.example.alarm.BedtimeRecommendationUiState
import com.example.alarm.GeminiBedtimeAdvisor
import com.example.alarm.SleepCycleCalculator
import com.example.data.local.AlarmEntity
import com.example.data.local.SleepSessionEntity
import com.example.ui.components.MoonightTopBar
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleContainer
import com.example.ui.theme.MoonPurpleSoft
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightCardSurface
import com.example.ui.theme.SleepGreen
import com.example.ui.theme.SleepRose
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AlarmPermStep { NONE, NOTIFICATIONS, EXACT_ALARM }

@Composable
fun AlarmScreen(
    alarms: List<AlarmEntity>,
    sessions: List<SleepSessionEntity>,
    bedtimeRecState: BedtimeRecommendationUiState,
    onRequestBedtimeAi: (targetHour: Int, targetMinute: Int, wakeWindowMinutes: Int, forceRefresh: Boolean) -> Unit,
    onSaveAlarm: (id: Int, hour: Int, minute: Int, label: String, repeatMask: Int, gentleWake: Boolean, soundKey: String, wakeWindowMinutes: Int) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onScheduleTestAlarm: (String) -> Long,
    onShowMessage: (String) -> Unit,
    onNavigateToAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    var pendingActionAfterPerm by remember { mutableStateOf<(() -> Unit)?>(null) }
    var permStep by remember { mutableStateOf(AlarmPermStep.NONE) }

    fun proceedWithExactAlarmCheck(action: () -> Unit) {
        if (!AlarmScheduler.canScheduleExact(context)) {
            pendingActionAfterPerm = action
            permStep = AlarmPermStep.EXACT_ALARM
        } else {
            action()
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val action = pendingActionAfterPerm
        pendingActionAfterPerm = null
        if (action != null) {
            proceedWithExactAlarmCheck(action)
        }
    }

    val exactAlarmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val action = pendingActionAfterPerm
        pendingActionAfterPerm = null
        action?.invoke()
    }

    fun runWithAlarmPermissions(action: () -> Unit) {
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotif) {
            pendingActionAfterPerm = action
            permStep = AlarmPermStep.NOTIFICATIONS
        } else {
            proceedWithExactAlarmCheck(action)
        }
    }

    val previewTargetAlarm = remember(alarms) {
        alarms.firstOrNull { it.isEnabled } ?: alarms.firstOrNull()
    }
    val cycleTargetHour = previewTargetAlarm?.hour ?: 6
    val cycleTargetMinute = previewTargetAlarm?.minute ?: 30
    val cycleWakeWindow = previewTargetAlarm?.wakeWindowMinutes ?: 20
    val historySignature = remember(sessions) {
        GeminiBedtimeAdvisor.buildSevenDayHistoryLines(sessions).joinToString("|")
    }

    LaunchedEffect(cycleTargetHour, cycleTargetMinute, cycleWakeWindow, historySignature) {
        onRequestBedtimeAi(cycleTargetHour, cycleTargetMinute, cycleWakeWindow, false)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            MoonightTopBar(
                title = stringResource(R.string.alarm_title),
                subtitle = stringResource(R.string.alarm_subtitle),
                onAboutClick = onNavigateToAbout
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Gemini AI Bedtime Recommendation Card (with 90-Min Cycle Fallback)
                item {
                    SleepCycleRecommendationCard(
                        targetHour = cycleTargetHour,
                        targetMinute = cycleTargetMinute,
                        wakeWindowMinutes = cycleWakeWindow,
                        sessionsCountLast7Days = remember(sessions) {
                            GeminiBedtimeAdvisor.buildSevenDayHistoryLines(sessions).size
                        },
                        bedtimeRecState = bedtimeRecState,
                        onRefresh = {
                            onRequestBedtimeAi(cycleTargetHour, cycleTargetMinute, cycleWakeWindow, true)
                        }
                    )
                }

                if (alarms.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(26.dp),
                            colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NightBorder, RoundedCornerShape(26.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = MoonPurpleSoft,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.alarm_empty_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CreamText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.alarm_empty_desc),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = CreamTextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(alarms, key = { it.id }) { alarm ->
                        AlarmItemCard(
                            alarm = alarm,
                            onClick = {
                                editingAlarm = alarm
                                showEditorDialog = true
                            },
                            onToggle = { enabled ->
                                if (enabled) {
                                    runWithAlarmPermissions {
                                        onToggleAlarm(alarm, true)
                                        val targetStr = String.format(
                                            Locale.getDefault(),
                                            "%02d:%02d",
                                            alarm.hour,
                                            alarm.minute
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
                                        onShowMessage(
                                            context.getString(
                                                R.string.alarm_scheduled_toast,
                                                targetStr,
                                                startStr
                                            )
                                        )
                                    }
                                } else {
                                    onToggleAlarm(alarm, false)
                                    onShowMessage(context.getString(R.string.alarm_disabled_toast))
                                }
                            },
                            onDelete = { onDeleteAlarm(alarm) }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        editingAlarm = null
                        showEditorDialog = true
                    },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MoonPurpleAccent,
                        contentColor = CreamText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("add_alarm_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_add_alarm)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.alarm_add_button),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                val testLabel = stringResource(R.string.alarm_test_label)
                OutlinedButton(
                    onClick = {
                        runWithAlarmPermissions {
                            val triggerMillis = onScheduleTestAlarm(testLabel)
                            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault())
                                .format(Date(triggerMillis))
                            onShowMessage(
                                context.getString(R.string.alarm_test_scheduled_toast, timeStr)
                            )
                        }
                    },
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("test_alarm_1min_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = SleepGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.alarm_test_button),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                }
            }
        }
    }

    if (showEditorDialog) {
        val defaultLabel = stringResource(R.string.alarm_default_label)
        AlarmEditorDialog(
            initialAlarm = editingAlarm,
            defaultLabel = defaultLabel,
            onDismiss = { showEditorDialog = false },
            onSave = { hour, minute, label, mask, gentle, sound, wakeWindow ->
                showEditorDialog = false
                val targetId = editingAlarm?.id ?: 0
                runWithAlarmPermissions {
                    onSaveAlarm(targetId, hour, minute, label, mask, gentle, sound, wakeWindow)
                    val targetStr = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
                    val (startH, startM) = SleepCycleCalculator.computeWakeWindowStart(
                        hour,
                        minute,
                        wakeWindow
                    )
                    val startStr = String.format(Locale.getDefault(), "%02d:%02d", startH, startM)
                    onShowMessage(
                        context.getString(R.string.alarm_scheduled_toast, targetStr, startStr)
                    )
                }
            }
        )
    }

    when (permStep) {
        AlarmPermStep.NOTIFICATIONS -> {
            PermissionRationaleDialog(
                title = stringResource(R.string.perm_notif_title),
                description = stringResource(R.string.perm_notif_desc),
                confirmLabel = stringResource(R.string.perm_allow),
                onConfirm = {
                    permStep = AlarmPermStep.NONE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val action = pendingActionAfterPerm
                        pendingActionAfterPerm = null
                        if (action != null) proceedWithExactAlarmCheck(action)
                    }
                },
                onDismiss = {
                    permStep = AlarmPermStep.NONE
                    val action = pendingActionAfterPerm
                    pendingActionAfterPerm = null
                    if (action != null) proceedWithExactAlarmCheck(action)
                }
            )
        }

        AlarmPermStep.EXACT_ALARM -> {
            PermissionRationaleDialog(
                title = stringResource(R.string.perm_alarm_title),
                description = stringResource(R.string.perm_alarm_desc),
                confirmLabel = stringResource(R.string.perm_open_settings),
                onConfirm = {
                    permStep = AlarmPermStep.NONE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}")
                        )
                        exactAlarmLauncher.launch(intent)
                    } else {
                        val action = pendingActionAfterPerm
                        pendingActionAfterPerm = null
                        action?.invoke()
                    }
                },
                onDismiss = {
                    permStep = AlarmPermStep.NONE
                    val action = pendingActionAfterPerm
                    pendingActionAfterPerm = null
                    action?.invoke()
                }
            )
        }

        AlarmPermStep.NONE -> Unit
    }
}

@Composable
private fun SleepCycleRecommendationCard(
    targetHour: Int,
    targetMinute: Int,
    wakeWindowMinutes: Int,
    sessionsCountLast7Days: Int,
    bedtimeRecState: BedtimeRecommendationUiState,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val targetStr = String.format(Locale.getDefault(), "%02d:%02d", targetHour, targetMinute)
    val localFallbackItems = remember(targetHour, targetMinute) {
        GeminiBedtimeAdvisor.buildCycleFallbackItems(context, targetHour, targetMinute)
    }

    val isLoading = bedtimeRecState is BedtimeRecommendationUiState.Loading
    val readyState = bedtimeRecState as? BedtimeRecommendationUiState.Ready
    val items: List<AiBedtimeItem> = when (bedtimeRecState) {
        is BedtimeRecommendationUiState.Ready -> bedtimeRecState.items
        is BedtimeRecommendationUiState.Loading -> bedtimeRecState.previewItems
        BedtimeRecommendationUiState.Idle -> localFallbackItems
    }
    val isCycleFallback = readyState?.source == BedtimeRecommendationSource.CYCLE_FALLBACK
    val historyUsed = readyState?.historyNightsUsed ?: sessionsCountLast7Days

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = NightCardSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            .testTag("sleep_cycle_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = MoonPurpleAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.alarm_ai_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_ai_bedtime_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.alarm_ai_refresh_cd),
                        tint = if (isLoading) CreamTextMuted else MoonPurpleSoft
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MoonPurpleContainer)
                        .border(1.dp, MoonPurpleAccent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("ai_recommendation_badge")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MoonPurpleSoft,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.alarm_ai_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamText,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (isCycleFallback) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(NightCardElevated)
                            .border(1.dp, NightBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("cycle_fallback_badge")
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_ai_fallback_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = CreamTextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.alarm_ai_subtitle, targetStr, wakeWindowMinutes),
                style = MaterialTheme.typography.bodyMedium,
                color = CreamText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (historyUsed > 0) {
                    stringResource(R.string.alarm_ai_history_note, historyUsed)
                } else {
                    stringResource(R.string.alarm_ai_no_history_note)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MoonPurpleSoft
            )

            if (isLoading) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MoonPurpleAccent,
                    trackColor = NightCardElevated
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.alarm_ai_loading),
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamTextMuted
                )
            } else if (isCycleFallback) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (readyState?.isOfflineFallback == true) {
                        stringResource(R.string.alarm_ai_fallback_offline_note)
                    } else {
                        stringResource(R.string.alarm_ai_fallback_error_note)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamTextMuted
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { index, rec ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (rec.isIdeal) MoonPurpleContainer else NightCardElevated)
                            .border(
                                width = 1.dp,
                                color = if (rec.isIdeal) MoonPurpleAccent else NightBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("bedtime_recommendation_$index")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = rec.bedtimeClock,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CreamText,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = rec.cyclesSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MoonPurpleSoft
                                )
                            }
                            if (rec.isIdeal) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SleepGreen.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.alarm_cycle_best),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SleepGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = rec.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CreamTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmItemCard(
    alarm: AlarmEntity,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val timeText = String.format(Locale.getDefault(), "%02d:%02d", alarm.hour, alarm.minute)
    val (startH, startM) = SleepCycleCalculator.computeWakeWindowStart(
        alarm.hour,
        alarm.minute,
        alarm.wakeWindowMinutes
    )
    val startStr = String.format(Locale.getDefault(), "%02d:%02d", startH, startM)
    val repeatSummary = formatRepeatSummary(alarm.repeatDaysMask)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (alarm.isEnabled) NightCardSurface else NightCardSurface.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (alarm.isEnabled) MoonPurpleAccent.copy(alpha = 0.45f) else NightBorder,
                RoundedCornerShape(24.dp)
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("alarm_card_${alarm.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayMedium,
                    color = if (alarm.isEnabled) CreamText else CreamTextMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${alarm.label} • $repeatSummary",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (alarm.isEnabled) CreamText else CreamTextMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.alarm_wake_window_badge,
                        alarm.wakeWindowMinutes,
                        startStr
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MoonPurpleSoft
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_alarm_${alarm.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete),
                        tint = SleepRose.copy(alpha = 0.85f)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CreamText,
                        checkedTrackColor = MoonPurpleAccent,
                        uncheckedThumbColor = CreamTextMuted,
                        uncheckedTrackColor = NightCardElevated
                    ),
                    modifier = Modifier.testTag("toggle_alarm_${alarm.id}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorDialog(
    initialAlarm: AlarmEntity?,
    defaultLabel: String,
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int, label: String, mask: Int, gentleWake: Boolean, soundKey: String, wakeWindowMinutes: Int) -> Unit
) {
    var hour by remember { mutableIntStateOf(initialAlarm?.hour ?: 6) }
    var minute by remember { mutableIntStateOf(initialAlarm?.minute ?: 30) }
    var wakeWindowMinutes by remember { mutableIntStateOf(initialAlarm?.wakeWindowMinutes ?: 20) }
    var label by remember { mutableStateOf(initialAlarm?.label ?: defaultLabel) }
    var repeatMask by remember { mutableIntStateOf(initialAlarm?.repeatDaysMask ?: 0) }
    var gentleWake by remember { mutableStateOf(initialAlarm?.gentleWake ?: true) }
    var soundKey by remember { mutableStateOf(initialAlarm?.soundKey ?: "chime") }

    val wakeWindowOptions = listOf(10, 20, 30)
    val targetStr = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    val (startH, startM) = SleepCycleCalculator.computeWakeWindowStart(hour, minute, wakeWindowMinutes)
    val startStr = String.format(Locale.getDefault(), "%02d:%02d", startH, startM)
    val cycleRecs = remember(hour, minute) {
        SleepCycleCalculator.computeBedtimeRecommendations(hour, minute)
    }

    val dayLabels = listOf(
        stringResource(R.string.day_mon),
        stringResource(R.string.day_tue),
        stringResource(R.string.day_wed),
        stringResource(R.string.day_thu),
        stringResource(R.string.day_fri),
        stringResource(R.string.day_sat),
        stringResource(R.string.day_sun)
    )

    val presetLabels = listOf(
        stringResource(R.string.alarm_preset_class),
        stringResource(R.string.alarm_preset_exam),
        stringResource(R.string.alarm_preset_nap),
        stringResource(R.string.alarm_preset_routine)
    )

    val soundOptions = listOf(
        "chime" to stringResource(R.string.alarm_sound_chime),
        "morning" to stringResource(R.string.alarm_sound_morning),
        "classic" to stringResource(R.string.alarm_sound_classic)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightCardElevated,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (initialAlarm == null) {
                    stringResource(R.string.alarm_new_title)
                } else {
                    stringResource(R.string.alarm_edit_title)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = CreamText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.alarm_target_time_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MoonPurpleSoft,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimeStepperColumn(
                        label = stringResource(R.string.alarm_hour),
                        value = hour,
                        onIncrement = { hour = (hour + 1) % 24 },
                        onDecrement = { hour = (hour + 23) % 24 },
                        tagPrefix = "alarm_hour"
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
                        tagPrefix = "alarm_minute"
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Wake Window Selector (10, 20, 30 min)
                Text(
                    text = stringResource(R.string.alarm_wake_window_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.alarm_wake_window_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamTextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    wakeWindowOptions.forEach { mins ->
                        FilterChip(
                            selected = wakeWindowMinutes == mins,
                            onClick = { wakeWindowMinutes = mins },
                            label = {
                                Text(stringResource(R.string.alarm_wake_window_option, mins))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleAccent,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            ),
                            modifier = Modifier.testTag("wake_window_$mins")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.alarm_ring_starts_at,
                        startStr,
                        wakeWindowMinutes,
                        targetStr
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = SleepGreen
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Live 90-min cycle bedtime preview inside editor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NightCardSurface)
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.alarm_cycle_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MoonPurpleSoft
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        cycleRecs.forEach { rec ->
                            val bStr = String.format(
                                Locale.getDefault(),
                                "%02d:%02d",
                                rec.bedtimeHour,
                                rec.bedtimeMinute
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = bStr,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (rec.isRecommendedBest) SleepGreen else CreamText
                                )
                                Text(
                                    text = stringResource(R.string.alarm_cycle_item_cycles, rec.cyclesCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CreamTextMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.alarm_label_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CreamText,
                        unfocusedTextColor = CreamText,
                        focusedBorderColor = MoonPurpleAccent,
                        unfocusedBorderColor = NightBorder,
                        focusedLabelColor = MoonPurpleSoft,
                        unfocusedLabelColor = CreamTextMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alarm_label_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetLabels.forEach { preset ->
                        FilterChip(
                            selected = label == preset,
                            onClick = { label = preset },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleContainer,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.alarm_repeat_days),
                    style = MaterialTheme.typography.labelLarge,
                    color = CreamTextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, dayText ->
                        val selected = (repeatMask and (1 shl idx)) != 0
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (selected) MoonPurpleAccent else NightCardSurface)
                                .border(1.dp, if (selected) MoonPurpleAccent else NightBorder, CircleShape)
                                .clickable {
                                    repeatMask = repeatMask xor (1 shl idx)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayText.take(2),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) CreamText else CreamTextMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.alarm_sound_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = CreamTextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    soundOptions.forEach { (key, title) ->
                        FilterChip(
                            selected = soundKey == key,
                            onClick = { soundKey = key },
                            label = { Text(title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleContainer,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.alarm_gentle_wake),
                            style = MaterialTheme.typography.titleMedium,
                            color = CreamText
                        )
                        Text(
                            text = stringResource(R.string.alarm_gentle_wake_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CreamTextMuted
                        )
                    }
                    Switch(
                        checked = gentleWake,
                        onCheckedChange = { gentleWake = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CreamText,
                            checkedTrackColor = MoonPurpleAccent
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalLabel = label.trim().ifEmpty { defaultLabel }
                    onSave(hour, minute, finalLabel, repeatMask, gentleWake, soundKey, wakeWindowMinutes)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MoonPurpleAccent,
                    contentColor = CreamText
                ),
                modifier = Modifier.testTag("save_alarm_button")
            ) {
                Text(stringResource(R.string.alarm_save))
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
fun TimeStepperColumn(
    label: String,
    value: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    tagPrefix: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = CreamTextMuted
        )
        IconButton(
            onClick = onIncrement,
            modifier = Modifier
                .size(48.dp)
                .testTag("${tagPrefix}_inc")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(R.string.cd_increase),
                tint = MoonPurpleSoft,
                modifier = Modifier.size(30.dp)
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(NightCardSurface)
                .border(1.dp, NightBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format(Locale.getDefault(), "%02d", value),
                style = MaterialTheme.typography.displayMedium,
                color = CreamText
            )
        }
        IconButton(
            onClick = onDecrement,
            modifier = Modifier
                .size(48.dp)
                .testTag("${tagPrefix}_dec")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cd_decrease),
                tint = MoonPurpleSoft,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun formatRepeatSummary(mask: Int): String {
    if (mask == 0) return stringResource(R.string.alarm_once)
    if (mask == 0b1111111) return stringResource(R.string.alarm_everyday)
    if (mask == 0b0011111) return stringResource(R.string.alarm_weekdays)
    val names = listOf(
        stringResource(R.string.day_mon),
        stringResource(R.string.day_tue),
        stringResource(R.string.day_wed),
        stringResource(R.string.day_thu),
        stringResource(R.string.day_fri),
        stringResource(R.string.day_sat),
        stringResource(R.string.day_sun)
    )
    return names.filterIndexed { index, _ -> (mask and (1 shl index)) != 0 }.joinToString(", ")
}
