package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CreamText
import com.example.ui.theme.CreamTextMuted
import com.example.ui.theme.MoonPurpleAccent
import com.example.ui.theme.MoonPurpleContainer
import com.example.ui.theme.MoonPurpleSoft
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightCardSurface
import com.example.ui.theme.NightDeepTop
import com.example.ui.viewmodel.DailyBarData
import java.util.Calendar
import java.util.Locale

@Composable
fun SleepingCrescentMoon(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Subtle purple glow behind moon
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    MoonPurpleAccent.copy(alpha = 0.28f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.52f
            ),
            radius = w * 0.52f,
            center = Offset(w * 0.5f, h * 0.5f)
        )

        val outerCircle = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = w * 0.14f,
                    top = h * 0.14f,
                    right = w * 0.86f,
                    bottom = h * 0.86f
                )
            )
        }
        val innerCut = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = w * 0.37f,
                    top = h * 0.08f,
                    right = w * 1.02f,
                    bottom = h * 0.74f
                )
            )
        }
        val crescent = Path.combine(PathOperation.Difference, outerCircle, innerCut)
        drawPath(path = crescent, color = CreamText)

        // Sleeping closed eye arc on crescent body
        val eyePath = Path().apply {
            moveTo(w * 0.27f, h * 0.51f)
            quadraticTo(w * 0.34f, h * 0.59f, w * 0.41f, h * 0.51f)
        }
        drawPath(
            path = eyePath,
            color = NightDeepTop,
            style = Stroke(width = w * 0.038f, cap = StrokeCap.Round)
        )

        // Tiny stars
        drawCircle(color = MoonPurpleSoft, radius = w * 0.025f, center = Offset(w * 0.76f, h * 0.26f))
        drawCircle(color = CreamText.copy(alpha = 0.7f), radius = w * 0.018f, center = Offset(w * 0.82f, h * 0.42f))
    }
}

@Composable
fun MooMascot(
    modifier: Modifier = Modifier,
    isAwake: Boolean = false,
    size: Dp = 88.dp
) {
    Crossfade(
        targetState = isAwake,
        label = "moo_eye_state",
        modifier = modifier.size(size)
    ) { awake ->
        Image(
            painter = painterResource(
                id = if (awake) R.drawable.ic_moo_awake else R.drawable.ic_moo_sleeping
            ),
            contentDescription = stringResource(
                if (awake) R.string.cd_moo_awake else R.string.cd_moo_sleeping
            ),
            modifier = Modifier
                .size(size)
                .testTag(if (awake) "moo_mascot_awake" else "moo_mascot_sleeping")
        )
    }
}

@Composable
fun MoonightTopBar(
    title: String,
    subtitle: String,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier,
    showMoo: Boolean = false,
    isMooAwake: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showMoo) {
                MooMascot(
                    isAwake = isMooAwake,
                    size = 64.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamTextMuted
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        IconButton(
            onClick = onAboutClick,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(NightCardSurface)
                .border(1.dp, NightBorder, CircleShape)
                .testTag("settings_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                tint = CreamText
            )
        }
    }
}

@Composable
fun PermissionRationaleDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightCardElevated,
        titleContentColor = CreamText,
        textContentColor = CreamTextMuted,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MoonPurpleAccent,
                    contentColor = CreamText
                ),
                modifier = Modifier.testTag("permission_confirm_button")
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("permission_dismiss_button")
            ) {
                Text(
                    text = stringResource(R.string.perm_later),
                    color = CreamTextMuted
                )
            }
        }
    )
}

@Composable
fun SleepDurationBarChart(
    bars: List<DailyBarData>,
    modifier: Modifier = Modifier
) {
    val maxHours = 10f
    val targetHours = 8f

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(top = 8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val canvasW = size.width
                val canvasH = size.height

                // Target 8h dashed line
                val targetY = canvasH * (1f - (targetHours / maxHours))
                drawLine(
                    color = MoonPurpleSoft.copy(alpha = 0.55f),
                    start = Offset(0f, targetY),
                    end = Offset(canvasW, targetY),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )

                if (bars.isNotEmpty()) {
                    val slotWidth = canvasW / bars.size
                    val barWidth = (slotWidth * 0.46f).coerceAtMost(56f)

                    bars.forEachIndexed { idx, bar ->
                        val ratio = (bar.hours / maxHours).coerceIn(0f, 1f)
                        val barHeight = (canvasH * ratio).coerceAtLeast(if (bar.hours > 0f) 10f else 4f)
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = canvasH - barHeight

                        val barColor = when {
                            bar.hours >= 7f -> MoonPurpleAccent
                            bar.hours > 0f -> MoonPurpleSoft.copy(alpha = 0.7f)
                            else -> NightBorder
                        }

                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { bar ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (bar.hours > 0f) stringResource(R.string.stats_hours_short_format, bar.hours) else "-",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.hours > 0f) CreamText else CreamTextMuted.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = shortDayName(bar.dayIndex),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamTextMuted,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun shortDayName(calendarDay: Int): String = when (calendarDay) {
    Calendar.MONDAY -> stringResource(R.string.day_mon)
    Calendar.TUESDAY -> stringResource(R.string.day_tue)
    Calendar.WEDNESDAY -> stringResource(R.string.day_wed)
    Calendar.THURSDAY -> stringResource(R.string.day_thu)
    Calendar.FRIDAY -> stringResource(R.string.day_fri)
    Calendar.SATURDAY -> stringResource(R.string.day_sat)
    Calendar.SUNDAY -> stringResource(R.string.day_sun)
    else -> ""
}

@Composable
fun formatDurationLabel(totalMinutes: Int): String {
    if (totalMinutes < 60) {
        return stringResource(R.string.stats_duration_mins_format, totalMinutes)
    }
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return stringResource(R.string.stats_duration_format, h, m)
}

@Composable
fun formatDurationLongLabel(totalMinutes: Int): String {
    if (totalMinutes < 60) {
        return stringResource(R.string.sleep_summary_duration_mins_long, totalMinutes)
    }
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return stringResource(R.string.sleep_summary_duration_long, h, m)
}

