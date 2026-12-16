package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.SleepSoundId
import com.example.data.local.CustomAudioEntity
import com.example.network.YouTubeSearchUiState
import com.example.network.YouTubeVideoResult
import com.example.ui.components.MoonightTopBar
import com.example.ui.components.YouTubeEmbedPlayer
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
import java.util.Locale

private data class SoundItemUi(
    val id: SleepSoundId,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundScreen(
    uiState: MoonightUiState,
    onToggleSound: (SleepSoundId) -> Unit,
    onAddLocalAudioUri: (android.net.Uri) -> Unit,
    onToggleLocalAudio: (CustomAudioEntity, () -> Unit) -> Unit,
    onDeleteLocalAudio: (CustomAudioEntity) -> Unit,
    onSearchYouTube: (String) -> Unit,
    onSelectYouTubeVideo: (YouTubeVideoResult) -> Unit,
    onYouTubePlaybackChanged: (Boolean) -> Unit,
    onCloseYouTubePlayer: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSelectTimer: (Int?) -> Unit,
    onShowMessage: (String) -> Unit,
    onNavigateToAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val soundState = uiState.soundState
    var ytQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(soundState.timerExpiredNonce) {
        if (soundState.timerExpiredNonce > 0) {
            onShowMessage(context.getString(R.string.sound_timer_expired_toast))
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAddLocalAudioUri(uri)
            onShowMessage(context.getString(R.string.sound_local_added_toast))
        }
    }

    val natureSounds = listOf(
        SoundItemUi(SleepSoundId.RAIN, R.string.sound_rain_title, R.string.sound_rain_desc, Icons.Rounded.WaterDrop),
        SoundItemUi(SleepSoundId.WAVES, R.string.sound_waves_title, R.string.sound_waves_desc, Icons.Rounded.Waves),
        SoundItemUi(SleepSoundId.FOREST, R.string.sound_forest_title, R.string.sound_forest_desc, Icons.Rounded.Forest),
        SoundItemUi(SleepSoundId.CAMPFIRE, R.string.sound_campfire_title, R.string.sound_campfire_desc, Icons.Rounded.LocalFireDepartment),
        SoundItemUi(SleepSoundId.WIND, R.string.sound_wind_title, R.string.sound_wind_desc, Icons.Rounded.Air),
        SoundItemUi(SleepSoundId.FAN, R.string.sound_fan_title, R.string.sound_fan_desc, Icons.Rounded.GraphicEq)
    )

    val timerOptions = listOf(
        null to stringResource(R.string.sound_timer_off),
        15 to stringResource(R.string.sound_timer_15),
        20 to stringResource(R.string.sound_timer_20),
        30 to stringResource(R.string.sound_timer_30),
        45 to stringResource(R.string.sound_timer_45)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            MoonightTopBar(
                title = stringResource(R.string.sound_title),
                subtitle = stringResource(R.string.sound_subtitle),
                onAboutClick = onNavigateToAbout
            )

            // Active Sleep Timer Countdown Banner (for Nature, Local Audio, and YouTube)
            val remaining = soundState.remainingSeconds
            if (soundState.isAnySourcePlaying && remaining != null) {
                val mins = remaining / 60
                val secs = remaining % 60
                val formatted = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MoonPurpleContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("sound_timer_banner"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = SleepGreen
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.sound_timer_remaining, formatted),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Sleep Timer & Volume Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.sound_timer_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        timerOptions.forEach { (mins, label) ->
                            FilterChip(
                                selected = soundState.timerMinutes == mins,
                                onClick = { onSelectTimer(mins) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MoonPurpleAccent,
                                    selectedLabelColor = CreamText,
                                    labelColor = CreamTextMuted
                                ),
                                modifier = Modifier.testTag("timer_chip_${mins ?: "off"}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MoonPurpleSoft
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sound_volume_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = CreamText
                        )
                    }
                    Slider(
                        value = soundState.volume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = CreamText,
                            activeTrackColor = MoonPurpleAccent,
                            inactiveTrackColor = NightCardElevated
                        ),
                        modifier = Modifier.testTag("sound_volume_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Section 1: Royalty-free Built-in Nature Sounds
            Text(
                text = stringResource(R.string.sound_builtin_title),
                style = MaterialTheme.typography.titleLarge,
                color = CreamText,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                natureSounds.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { item ->
                            val isActive = soundState.activeSound == item.id && soundState.isPlaying
                            SoundTileCard(
                                item = item,
                                isPlaying = isActive,
                                onClick = { onToggleSound(item.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section 2: Local Phone Audio ("Tambah file audio dari HP")
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.sound_local_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = CreamText
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("add_local_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircleOutline,
                            contentDescription = null,
                            tint = MoonPurpleSoft
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sound_add_local_audio),
                            style = MaterialTheme.typography.titleMedium,
                            color = CreamText
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (uiState.customAudioTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sound_local_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CreamTextMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            uiState.customAudioTracks.forEach { track ->
                                val isTrackPlaying =
                                    soundState.activeLocalAudioId == track.id && soundState.isPlaying
                                LocalAudioTrackRow(
                                    track = track,
                                    isPlaying = isTrackPlaying,
                                    onTogglePlay = {
                                        onToggleLocalAudio(track) {
                                            onShowMessage(context.getString(R.string.sound_local_play_error))
                                        }
                                    },
                                    onDelete = { onDeleteLocalAudio(track) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section 3: YouTube Data API Search & Official Embedded Player
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NightCardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(1.dp, NightBorder, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.OndemandVideo,
                            contentDescription = null,
                            tint = MoonPurpleAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.sound_yt_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = CreamText
                            )
                            Text(
                                text = stringResource(R.string.sound_yt_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CreamTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = ytQuery,
                            onValueChange = { ytQuery = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.sound_yt_search_hint),
                                    color = CreamTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    onSearchYouTube(ytQuery)
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = CreamText,
                                unfocusedTextColor = CreamText,
                                focusedBorderColor = MoonPurpleAccent,
                                unfocusedBorderColor = NightBorder,
                                focusedContainerColor = NightCardElevated,
                                unfocusedContainerColor = NightCardElevated
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("youtube_search_input")
                        )

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                onSearchYouTube(ytQuery)
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoonPurpleAccent,
                                contentColor = CreamText
                            ),
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .testTag("youtube_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.sound_yt_search_cta)
                            )
                        }
                    }

                    // Active Official Embedded YouTube Player
                    val activeYt = soundState.activeYouTube
                    if (activeYt != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeYt.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CreamText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onCloseYouTubePlayer,
                                modifier = Modifier.testTag("youtube_close_player_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = CreamTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.sound_yt_close_player),
                                    color = CreamTextMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        YouTubeEmbedPlayer(
                            videoId = activeYt.videoId,
                            volume = soundState.volume,
                            stopAllNonce = soundState.stopAllNonce,
                            onPlaybackChanged = onYouTubePlaybackChanged
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (val ytState = uiState.youtubeSearchState) {
                        YouTubeSearchUiState.Idle -> Unit
                        YouTubeSearchUiState.Loading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    color = MoonPurpleAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.sound_yt_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CreamTextMuted
                                )
                            }
                        }

                        YouTubeSearchUiState.MissingApiKey -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(NightCardElevated)
                                    .border(1.dp, SleepAmber.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.sound_yt_missing_key),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SleepAmber
                                )
                            }
                        }

                        is YouTubeSearchUiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(NightCardElevated)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.sound_yt_error, ytState.message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SleepRose
                                )
                            }
                        }

                        is YouTubeSearchUiState.Success -> {
                            if (ytState.items.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.sound_yt_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CreamTextMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ytState.items.forEach { video ->
                                        val isSelected = activeYt?.videoId == video.videoId
                                        YouTubeResultRow(
                                            video = video,
                                            isSelected = isSelected,
                                            onClick = { onSelectYouTubeVideo(video) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))
        }
    }
}

@Composable
private fun LocalAudioTrackRow(
    track: CustomAudioEntity,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isPlaying) MoonPurpleContainer else NightCardElevated)
            .border(
                width = 1.dp,
                color = if (isPlaying) MoonPurpleAccent else NightBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onTogglePlay)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("local_audio_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AudioFile,
            contentDescription = null,
            tint = if (isPlaying) SleepGreen else MoonPurpleSoft,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
            color = CreamText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                tint = if (isPlaying) SleepGreen else CreamText
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete),
                tint = SleepRose.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun YouTubeResultRow(
    video: YouTubeVideoResult,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) MoonPurpleContainer else NightCardElevated)
            .border(
                width = 1.dp,
                color = if (isSelected) MoonPurpleAccent else NightBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("youtube_result_${video.videoId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = stringResource(R.string.cd_youtube_thumb),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(88.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(NightCardSurface)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                color = CreamText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = video.channelTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = CreamTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.cd_play),
            tint = if (isSelected) SleepGreen else MoonPurpleSoft
        )
    }
}

@Composable
private fun SoundTileCard(
    item: SoundItemUi,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPlaying) MoonPurpleContainer else NightCardSurface
        ),
        modifier = modifier
            .border(
                width = if (isPlaying) 1.5.dp else 1.dp,
                color = if (isPlaying) MoonPurpleAccent else NightBorder,
                shape = RoundedCornerShape(24.dp)
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("sound_tile_${item.id.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) MoonPurpleAccent else NightCardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = CreamText,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(NightCardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                        tint = if (isPlaying) SleepGreen else CreamText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(item.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = CreamText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(item.descRes),
                style = MaterialTheme.typography.bodyMedium,
                color = CreamTextMuted
            )
        }
    }
}
