package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.sleep.BedtimeReminderScheduler
import com.example.ui.components.MooMascot
import com.example.ui.components.PermissionRationaleDialog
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
import com.example.ui.viewmodel.MoonightUiState
import com.example.util.LocaleHelper

private data class DevicePermissionSnapshot(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val microphoneGranted: Boolean
)

@Composable
fun SettingsScreen(
    uiState: MoonightUiState,
    onSelectLanguage: (String) -> Unit,
    onSaveBedtimeReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissions by remember { mutableStateOf(readPermissionSnapshot(context)) }
    var showNotifRationale by remember { mutableStateOf(false) }
    var showBedtimeDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = readPermissionSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissions = readPermissionSnapshot(context)
        if (granted) {
            val h = uiState.activeSleep.bedtimeHour
            val m = uiState.activeSleep.bedtimeMinute
            onSaveBedtimeReminder(true, h, m)
            val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(h, m)
            onShowMessage(
                context.getString(
                    R.string.sleep_bedtime_saved_toast,
                    BedtimeReminderScheduler.formatClock(remH, remM)
                )
            )
        } else {
            openAppNotificationSettings(context)
        }
    }

    val currentLanguage = remember(uiState.activeSleep.appLanguage) {
        LocaleHelper.normalizeLanguage(LocaleHelper.getPersistedLanguage(context))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(NightCardSurface)
                        .border(1.dp, NightBorder, CircleShape)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = CreamText
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = CreamText
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 1) Bahasa / Language
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MoonPurpleAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_language_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = CreamText
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_language_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LanguageChoiceChip(
                            label = stringResource(R.string.settings_lang_id),
                            selected = currentLanguage == LocaleHelper.LANG_INDONESIAN,
                            onClick = {
                                if (currentLanguage != LocaleHelper.LANG_INDONESIAN) {
                                    onSelectLanguage(LocaleHelper.LANG_INDONESIAN)
                                }
                            },
                            testTag = "settings_lang_id_button",
                            modifier = Modifier.weight(1f)
                        )
                        LanguageChoiceChip(
                            label = stringResource(R.string.settings_lang_en),
                            selected = currentLanguage == LocaleHelper.LANG_ENGLISH,
                            onClick = {
                                if (currentLanguage != LocaleHelper.LANG_ENGLISH) {
                                    onSelectLanguage(LocaleHelper.LANG_ENGLISH)
                                }
                            },
                            testTag = "settings_lang_en_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2) Izin / Permissions
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MoonPurpleAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_permissions_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = CreamText
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_permissions_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    PermissionStatusRow(
                        icon = Icons.Rounded.NotificationsActive,
                        label = stringResource(R.string.settings_perm_notif),
                        isGranted = permissions.notificationsGranted,
                        onOpenSettings = { openAppNotificationSettings(context) },
                        testTag = "settings_perm_notif_button"
                    )

                    HorizontalDivider(
                        color = NightBorder,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    PermissionStatusRow(
                        icon = Icons.Rounded.AlarmOn,
                        label = stringResource(R.string.settings_perm_exact_alarm),
                        isGranted = permissions.exactAlarmGranted,
                        onOpenSettings = { openExactAlarmSettings(context) },
                        testTag = "settings_perm_alarm_button"
                    )

                    HorizontalDivider(
                        color = NightBorder,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    PermissionStatusRow(
                        icon = Icons.Rounded.Mic,
                        label = stringResource(R.string.settings_perm_mic),
                        isGranted = permissions.microphoneGranted,
                        onOpenSettings = { openAppDetailsSettings(context) },
                        testTag = "settings_perm_mic_button"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3) Notifikasi / Bedtime Reminder
            val bedtimeEnabled = uiState.activeSleep.bedtimeReminderEnabled
            val bedClock = BedtimeReminderScheduler.formatClock(
                uiState.activeSleep.bedtimeHour,
                uiState.activeSleep.bedtimeMinute
            )
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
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
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MoonPurpleAccent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_notifications_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CreamText
                                )
                                Text(
                                    text = stringResource(R.string.settings_bedtime_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MoonPurpleSoft
                                )
                            }
                        }
                        Switch(
                            checked = bedtimeEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    if (needsNotif) {
                                        showNotifRationale = true
                                    } else {
                                        val h = uiState.activeSleep.bedtimeHour
                                        val m = uiState.activeSleep.bedtimeMinute
                                        onSaveBedtimeReminder(true, h, m)
                                        val (remH, remM) = BedtimeReminderScheduler.computeReminderClock(h, m)
                                        onShowMessage(
                                            context.getString(
                                                R.string.sleep_bedtime_saved_toast,
                                                BedtimeReminderScheduler.formatClock(remH, remM)
                                            )
                                        )
                                    }
                                } else {
                                    onSaveBedtimeReminder(
                                        false,
                                        uiState.activeSleep.bedtimeHour,
                                        uiState.activeSleep.bedtimeMinute
                                    )
                                    onShowMessage(context.getString(R.string.sleep_bedtime_disabled_toast))
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CreamText,
                                checkedTrackColor = MoonPurpleAccent
                            ),
                            modifier = Modifier.testTag("settings_bedtime_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (bedtimeEnabled) {
                            stringResource(R.string.settings_bedtime_desc_on, bedClock)
                        } else {
                            stringResource(R.string.settings_bedtime_desc_off)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamTextMuted
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    TextButton(
                        onClick = { showBedtimeDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_bedtime_adjust_button")
                    ) {
                        Text(
                            text = "${stringResource(R.string.settings_bedtime_adjust)} ($bedClock)",
                            color = MoonPurpleSoft
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4) Tentang Aplikasi
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MooMascot(
                            isAwake = uiState.isMooAwake,
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.about_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = CreamText
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MoonPurpleSoft
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    SettingsInfoRow(
                        label = stringResource(R.string.about_version_label),
                        value = stringResource(R.string.about_version_value)
                    )
                    HorizontalDivider(
                        color = NightBorder,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SettingsInfoRow(
                        label = stringResource(R.string.about_group_label),
                        value = stringResource(R.string.about_group_value)
                    )
                    HorizontalDivider(
                        color = NightBorder,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SettingsInfoRow(
                        label = stringResource(R.string.about_package_label),
                        value = stringResource(R.string.about_package_value)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(NightCardElevated)
                            .padding(14.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MoonPurpleAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.about_privacy_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CreamText
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.about_privacy_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CreamTextMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showNotifRationale) {
        PermissionRationaleDialog(
            title = stringResource(R.string.perm_notif_title),
            description = stringResource(R.string.perm_notif_bedtime_desc),
            confirmLabel = stringResource(R.string.perm_allow),
            onConfirm = {
                showNotifRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showNotifRationale = false }
        )
    }

    if (showBedtimeDialog) {
        BedtimePickerDialog(
            initialHour = uiState.activeSleep.bedtimeHour,
            initialMinute = uiState.activeSleep.bedtimeMinute,
            onDismiss = { showBedtimeDialog = false },
            onSave = { h, m ->
                showBedtimeDialog = false
                val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                if (needsNotif) {
                    onSaveBedtimeReminder(false, h, m)
                    showNotifRationale = true
                } else {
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
}

@Composable
private fun LanguageChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MoonPurpleContainer else NightCardElevated)
            .border(
                width = 1.5.dp,
                color = if (selected) MoonPurpleAccent else NightBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MoonPurpleSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = CreamText
        )
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    label: String,
    isGranted: Boolean,
    onOpenSettings: () -> Unit,
    testTag: String
) {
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
                imageVector = icon,
                contentDescription = null,
                tint = if (isGranted) SleepGreen else SleepAmber,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (isGranted) R.string.settings_perm_active else R.string.settings_perm_inactive
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isGranted) SleepGreen else SleepAmber
                )
            }
        }

        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Text(
                text = stringResource(R.string.settings_perm_manage),
                color = CreamText
            )
        }
    }
}

@Composable
private fun SettingsInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = CreamTextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = CreamText
        )
    }
}

private fun readPermissionSnapshot(context: Context): DevicePermissionSnapshot {
    val notifRuntimeOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val notifEnabled = notifRuntimeOk && NotificationManagerCompat.from(context).areNotificationsEnabled()

    val exactAlarmEnabled = AlarmScheduler.canScheduleExact(context)

    val micGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    return DevicePermissionSnapshot(
        notificationsGranted = notifEnabled,
        exactAlarmGranted = exactAlarmEnabled,
        microphoneGranted = micGranted
    )
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetailsSettings(context)
    }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        try {
            context.startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
    openAppDetailsSettings(context)
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
