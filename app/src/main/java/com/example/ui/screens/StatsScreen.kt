package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SleepSessionEntity
import com.example.ui.components.MooMascot
import com.example.ui.components.MoonightTopBar
import com.example.ui.components.SleepDurationBarChart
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
import com.example.ui.viewmodel.ThirtyDayRecap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    uiState: MoonightUiState,
    onSelectPeriodDays: (Int) -> Unit,
    onDeleteSession: (SleepSessionEntity) -> Unit,
    onNavigateToAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.statsSummary
    val avgQualityText = if (summary.totalSessions == 0) {
        "-"
    } else {
        String.format(Locale.getDefault(), "%.1f", summary.avgQuality)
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
                title = stringResource(R.string.stats_title),
                subtitle = stringResource(R.string.stats_subtitle),
                onAboutClick = onNavigateToAbout
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dedicated 30-Day Recap Card
                item {
                    ThirtyDayRecapCard(recap = uiState.thirtyDayRecap)
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = uiState.statsPeriodDays == 30,
                            onClick = { onSelectPeriodDays(30) },
                            label = { Text(stringResource(R.string.stats_period_30d)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleAccent,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            ),
                            modifier = Modifier.testTag("stats_filter_30d")
                        )
                        FilterChip(
                            selected = uiState.statsPeriodDays == 7,
                            onClick = { onSelectPeriodDays(7) },
                            label = { Text(stringResource(R.string.stats_period_7d)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoonPurpleAccent,
                                selectedLabelColor = CreamText,
                                labelColor = CreamTextMuted
                            ),
                            modifier = Modifier.testTag("stats_filter_7d")
                        )
                    }
                }

                // 2x2 Summary KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatKpiCard(
                                label = stringResource(R.string.stats_avg_duration),
                                value = if (summary.totalSessions == 0) "-" else formatDurationLabel(summary.avgDurationMinutes),
                                modifier = Modifier.weight(1f)
                            )
                            StatKpiCard(
                                label = stringResource(R.string.stats_avg_quality),
                                value = if (summary.totalSessions == 0) "-" else stringResource(R.string.stats_quality_format, avgQualityText),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatKpiCard(
                                label = stringResource(R.string.stats_total_sessions),
                                value = summary.totalSessions.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StatKpiCard(
                                label = stringResource(R.string.stats_target_met),
                                value = "${summary.targetMetCount}/${summary.totalSessions}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 7-day Bar Chart
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.stats_chart_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CreamText
                                )
                                Text(
                                    text = stringResource(R.string.stats_chart_target),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MoonPurpleSoft
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            SleepDurationBarChart(bars = summary.weeklyBars)
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.stats_history_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = CreamText,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (uiState.sessions.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MooMascot(
                                    isAwake = false,
                                    size = 128.dp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.stats_empty_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CreamText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.stats_empty_desc),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = CreamTextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.sessions, key = { it.id }) { session ->
                        SleepHistoryCard(
                            session = session,
                            onDelete = { onDeleteSession(session) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ThirtyDayRecapCard(
    recap: ThirtyDayRecap
) {
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MoonPurpleContainer),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MoonPurpleAccent.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
            .testTag("recap_30d_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.stats_recap_30d_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CreamText
                )
                Text(
                    text = stringResource(R.string.stats_recap_nights, recap.nightsRecorded),
                    style = MaterialTheme.typography.labelLarge,
                    color = SleepGreen
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NightCardSurface)
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.stats_recap_total_sleep),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (recap.nightsRecorded == 0) "-" else formatDurationLabel(recap.totalDurationMinutes),
                        style = MaterialTheme.typography.titleLarge,
                        color = CreamText
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NightCardSurface)
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.stats_recap_avg_bed),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = recap.avgBedtimeClock ?: "-",
                        style = MaterialTheme.typography.titleLarge,
                        color = MoonPurpleSoft
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NightCardSurface)
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.stats_recap_avg_wake),
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = recap.avgWaketimeClock ?: "-",
                        style = MaterialTheme.typography.titleLarge,
                        color = SleepGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = NightCardSurface),
        modifier = modifier.border(1.dp, NightBorder, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = CreamTextMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = CreamText
            )
        }
    }
}

@Composable
private fun SleepHistoryCard(
    session: SleepSessionEntity,
    onDelete: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("EEE, dd MMM", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val tagLabel = when (session.tagKey) {
        "study" -> stringResource(R.string.sleep_tag_study)
        "tired" -> stringResource(R.string.sleep_tag_tired)
        "nap" -> stringResource(R.string.sleep_tag_nap)
        else -> stringResource(R.string.sleep_tag_calm)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = NightCardSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NightBorder, RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateFmt.format(Date(session.endTimeMillis)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MoonPurpleSoft
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatDurationLongLabel(session.durationMinutes),
                    style = MaterialTheme.typography.titleLarge,
                    color = CreamText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${timeFmt.format(Date(session.startTimeMillis))} - ${timeFmt.format(Date(session.endTimeMillis))} • $tagLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamTextMuted
                )

                if (session.movementCount > 0 || session.noiseEventsCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (session.movementCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NightCardElevated)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sensors,
                                    contentDescription = null,
                                    tint = MoonPurpleSoft,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.stats_motion_badge, session.movementCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CreamTextMuted
                                )
                            }
                        }
                        if (session.noiseEventsCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NightCardElevated)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = SleepGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.stats_noise_badge, session.noiseEventsCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CreamTextMuted
                                )
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NightCardElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = SleepAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = session.qualityScore.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_sleep_${session.id}")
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
