package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MoonightApp
import com.example.alarm.AlarmAudioPlayer
import com.example.alarm.AlarmScheduler
import com.example.alarm.BedtimeRecommendationUiState
import com.example.alarm.GeminiBedtimeAdvisor
import com.example.alarm.SleepCycleCalculator
import com.example.audio.ActiveYouTubeTrack
import com.example.audio.NoiseMonitorState
import com.example.audio.SleepSoundId
import com.example.audio.SnoreClipPlayer
import com.example.audio.SoundPlaybackState
import com.example.data.local.ActiveSleepPrefs
import com.example.data.local.AlarmEntity
import com.example.data.local.CustomAudioEntity
import com.example.data.local.SleepSessionEntity
import com.example.data.local.SnoreRecordingEntity
import com.example.network.YouTubeSearchRepository
import com.example.network.YouTubeSearchUiState
import com.example.network.YouTubeVideoResult
import com.example.sleep.BedtimeReminderScheduler
import com.example.sleep.SleepTrackingLiveState
import com.example.sleep.SleepTrackingService
import com.example.sleep.SleepTrackingStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class DailyBarData(
    val dayIndex: Int,
    val hours: Float
)

data class NextAlarmInfo(
    val alarm: AlarmEntity,
    val triggerAtMillis: Long,
    val recommendedBedHour: Int,
    val recommendedBedMinute: Int
)

data class SleepStatsSummary(
    val avgDurationMinutes: Int,
    val avgQuality: Float,
    val totalSessions: Int,
    val targetMetCount: Int,
    val weeklyBars: List<DailyBarData>
)

data class ThirtyDayRecap(
    val nightsRecorded: Int = 0,
    val totalDurationMinutes: Int = 0,
    val avgDurationMinutes: Int = 0,
    val avgQuality: Float = 0f,
    val targetMetCount: Int = 0,
    val avgBedtimeClock: String? = null,
    val avgWaketimeClock: String? = null
)

data class MoonightUiState(
    val alarms: List<AlarmEntity> = emptyList(),
    val sessions: List<SleepSessionEntity> = emptyList(),
    val activeSleep: ActiveSleepPrefs = ActiveSleepPrefs(),
    val sleepTrackingLive: SleepTrackingLiveState = SleepTrackingLiveState(),
    val elapsedSleepSeconds: Long = 0L,
    val soundState: SoundPlaybackState = SoundPlaybackState(),
    val noiseState: NoiseMonitorState = NoiseMonitorState(),
    val nextAlarm: NextAlarmInfo? = null,
    val todaySummary: SleepSessionEntity? = null,
    val thirtyDayRecap: ThirtyDayRecap = ThirtyDayRecap(),
    val statsPeriodDays: Int = 30,
    val statsSummary: SleepStatsSummary = SleepStatsSummary(0, 0f, 0, 0, emptyList()),
    val isMooAwake: Boolean = false,
    val customAudioTracks: List<CustomAudioEntity> = emptyList(),
    val youtubeSearchState: YouTubeSearchUiState = YouTubeSearchUiState.Idle,
    val bedtimeRecommendations: BedtimeRecommendationUiState = BedtimeRecommendationUiState.Idle,
    val snoreRecordings: List<SnoreRecordingEntity> = emptyList(),
    val playingSnoreClipId: Long? = null
)

class MoonightViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MoonightApp
    private val repository = app.repository
    private val soundEngine = app.soundEngine
    private val noiseMonitor = app.noiseMonitor
    private val snoreClipPlayer = SnoreClipPlayer()
    private val youtubeRepository = YouTubeSearchRepository()

    private val statsPeriodDays = MutableStateFlow(30)
    private val tickerMillis = MutableStateFlow(System.currentTimeMillis())
    private val youtubeSearchState = MutableStateFlow<YouTubeSearchUiState>(YouTubeSearchUiState.Idle)
    private val bedtimeRecState = MutableStateFlow<BedtimeRecommendationUiState>(BedtimeRecommendationUiState.Idle)
    private var bedtimeJob: Job? = null
    private var lastBedtimeRequestKey: String? = null

    init {
        viewModelScope.launch {
            while (isActive) {
                tickerMillis.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val uiState: StateFlow<MoonightUiState> = combine(
        repository.allAlarms,
        repository.allSleepSessions,
        repository.activeSleepPrefs,
        SleepTrackingStateHolder.state,
        soundEngine.state,
        noiseMonitor.state,
        statsPeriodDays,
        tickerMillis,
        repository.allCustomAudio,
        youtubeSearchState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val alarms = values[0] as List<AlarmEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[1] as List<SleepSessionEntity>
        val activeSleep = values[2] as ActiveSleepPrefs
        val liveTracking = values[3] as SleepTrackingLiveState
        val soundState = values[4] as SoundPlaybackState
        val noiseState = values[5] as NoiseMonitorState
        val periodDays = values[6] as Int
        val now = values[7] as Long
        @Suppress("UNCHECKED_CAST")
        val customTracks = values[8] as List<CustomAudioEntity>
        val ytSearch = values[9] as YouTubeSearchUiState

        val elapsedSeconds = activeSleep.startTimeMillis?.let { start ->
            ((now - start) / 1000L).coerceAtLeast(0L)
        } ?: 0L

        val nextAlarmInfo = computeNextAlarmInfo(alarms, now)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        val todaySummary = sessions.firstOrNull { session ->
            val key = session.dateKey.ifEmpty {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(session.endTimeMillis))
            }
            key == todayKey
        } ?: sessions.firstOrNull()

        val summary = computeStatsSummary(sessions, periodDays, now)
        val thirtyDayRecap = computeThirtyDayRecap(sessions, now)
        val wakeUpTs = liveTracking.lastWakeUpMillis
        val recentlyWokeUp = wakeUpTs != null && (now - wakeUpTs) in 0L..(15 * 60_000L)
        val isMooAwake = AlarmAudioPlayer.isRinging.value || recentlyWokeUp

        val baseState = MoonightUiState(
            alarms = alarms,
            sessions = sessions,
            activeSleep = activeSleep,
            sleepTrackingLive = liveTracking,
            elapsedSleepSeconds = elapsedSeconds,
            soundState = soundState,
            noiseState = noiseState,
            nextAlarm = nextAlarmInfo,
            todaySummary = todaySummary,
            thirtyDayRecap = thirtyDayRecap,
            statsPeriodDays = periodDays,
            statsSummary = summary,
            isMooAwake = isMooAwake,
            customAudioTracks = customTracks,
            youtubeSearchState = ytSearch
        )
        baseState
    }.combine(bedtimeRecState) { baseState, recState ->
        baseState.copy(bedtimeRecommendations = recState)
    }.combine(repository.allSnoreRecordings) { baseState, snoreClips ->
        baseState.copy(snoreRecordings = snoreClips)
    }.combine(snoreClipPlayer.playingClipId) { baseState, playingClipId ->
        baseState.copy(playingSnoreClipId = playingClipId)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MoonightUiState()
    )

    fun setStatsPeriodDays(days: Int) {
        statsPeriodDays.value = days
    }

    fun saveAlarm(
        id: Int,
        hour: Int,
        minute: Int,
        label: String,
        repeatDaysMask: Int,
        gentleWake: Boolean,
        soundKey: String,
        wakeWindowMinutes: Int
    ) {
        viewModelScope.launch {
            val entity = AlarmEntity(
                id = id,
                hour = hour,
                minute = minute,
                label = label,
                isEnabled = true,
                repeatDaysMask = repeatDaysMask,
                gentleWake = gentleWake,
                soundKey = soundKey,
                wakeWindowMinutes = wakeWindowMinutes
            )
            val savedId = if (id == 0) {
                repository.saveAlarm(entity).toInt()
            } else {
                repository.updateAlarm(entity)
                id
            }
            AlarmScheduler.schedule(app, entity.copy(id = savedId))
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = alarm.copy(isEnabled = enabled)
            repository.updateAlarm(updated)
            if (enabled) {
                AlarmScheduler.schedule(app, updated)
            } else {
                AlarmScheduler.cancel(app, updated.id)
            }
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancel(app, alarm.id)
            repository.deleteAlarm(alarm.id)
        }
    }

    fun scheduleTestAlarmOneMinute(label: String): Long {
        return AlarmScheduler.scheduleTestAlarmInOneMinute(app, label = label)
    }

    fun requestBedtimeRecommendations(
        targetHour: Int,
        targetMinute: Int,
        wakeWindowMinutes: Int,
        forceRefresh: Boolean = false
    ) {
        val currentSessions = uiState.value.sessions
        val recentLines = GeminiBedtimeAdvisor.buildSevenDayHistoryLines(currentSessions)
        val requestKey = "$targetHour:$targetMinute:$wakeWindowMinutes:${recentLines.joinToString("|")}"
        if (!forceRefresh && lastBedtimeRequestKey == requestKey &&
            bedtimeRecState.value !is BedtimeRecommendationUiState.Idle
        ) {
            return
        }
        lastBedtimeRequestKey = requestKey
        bedtimeJob?.cancel()
        val previewItems = GeminiBedtimeAdvisor.buildCycleFallbackItems(app, targetHour, targetMinute)
        bedtimeRecState.value = BedtimeRecommendationUiState.Loading(
            targetHour = targetHour,
            targetMinute = targetMinute,
            wakeWindowMinutes = wakeWindowMinutes,
            previewItems = previewItems
        )
        bedtimeJob = viewModelScope.launch {
            bedtimeRecState.value = GeminiBedtimeAdvisor.generateRecommendations(
                context = app,
                targetHour = targetHour,
                targetMinute = targetMinute,
                wakeWindowMinutes = wakeWindowMinutes,
                sessions = currentSessions
            )
        }
    }

    fun saveBedtimeReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateBedtimeReminder(enabled, hour, minute)
            if (enabled) {
                BedtimeReminderScheduler.schedule(app, hour, minute)
            } else {
                BedtimeReminderScheduler.cancel(app)
            }
        }
    }

    fun setAppLanguage(languageCode: String) {
        val normalized = com.example.util.LocaleHelper.persistLanguage(app, languageCode)
        app.refreshNotificationChannelsForLocale()
        viewModelScope.launch {
            repository.updateAppLanguage(normalized)
        }
    }

    fun updateTargetMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateTargetMinutes(minutes)
        }
    }

    fun updateTagKey(tagKey: String) {
        viewModelScope.launch {
            repository.updateTagKey(tagKey)
        }
    }

    fun setMicEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateMicEnabled(enabled)
            val activeStart = uiState.value.activeSleep.startTimeMillis
            if (!enabled) {
                noiseMonitor.stopMonitoring()
            } else if (activeStart != null && noiseMonitor.hasMicPermission()) {
                SleepTrackingService.start(app, useMic = true, sessionStartMillis = activeStart)
                noiseMonitor.startMonitoring(recordSnoreClips = true, sessionStartMillis = activeStart)
            }
        }
    }

    fun startSleepTracking() {
        viewModelScope.launch {
            val current = uiState.value.activeSleep
            val now = System.currentTimeMillis()
            val useMic = current.micEnabled && noiseMonitor.hasMicPermission()
            repository.startSleep(
                startMillis = now,
                targetMinutes = current.targetMinutes,
                tagKey = current.tagKey,
                micEnabled = current.micEnabled
            )
            SleepTrackingService.start(app, useMic = useMic, sessionStartMillis = now)
            if (useMic) {
                noiseMonitor.startMonitoring(recordSnoreClips = true, sessionStartMillis = now)
            }
        }
    }

    fun stopSleepTrackingAndSave() {
        if (SleepTrackingStateHolder.state.value.isServiceRunning) {
            SleepTrackingService.stopAndSave(app)
            return
        }
        viewModelScope.launch {
            val active = uiState.value.activeSleep
            val startMillis = active.startTimeMillis ?: return@launch
            val endMillis = System.currentTimeMillis()
            val durationMinutes = (((endMillis - startMillis) / 60_000L).toInt()).coerceAtLeast(1)
            val noiseSnapshot = noiseMonitor.stopMonitoring()
            val (movements, screenOffMins) = SleepTrackingStateHolder.snapshotAndClear(endMillis)
            val quality = SleepTrackingService.computeAutoQuality(
                durationMinutes = durationMinutes,
                targetMinutes = active.targetMinutes,
                movementCount = movements
            )
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(endMillis))

            val session = SleepSessionEntity(
                startTimeMillis = startMillis,
                endTimeMillis = endMillis,
                durationMinutes = durationMinutes,
                qualityScore = quality,
                targetMinutes = active.targetMinutes,
                noiseEventsCount = noiseSnapshot.noiseEventsCount,
                peakDecibel = noiseSnapshot.peakDb,
                tagKey = active.tagKey,
                movementCount = movements,
                screenOffMinutes = screenOffMins,
                dateKey = dateKey
            )
            repository.insertSleepSession(session)
            repository.clearActiveSleep()
        }
    }

    fun cancelSleepTracking() {
        SleepTrackingService.cancel(app)
        viewModelScope.launch {
            noiseMonitor.stopMonitoring()
            val activeStart = uiState.value.activeSleep.startTimeMillis
            if (activeStart != null && activeStart > 0L) {
                deleteSnoreClipsForSessionInternal(activeStart)
            }
            repository.clearActiveSleep()
        }
    }

    fun saveManualSleepSession(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        qualityScore: Int
    ) {
        viewModelScope.launch {
            val endCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, endHour)
                set(Calendar.MINUTE, endMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startCal = Calendar.getInstance().apply {
                timeInMillis = endCal.timeInMillis
                set(Calendar.HOUR_OF_DAY, startHour)
                set(Calendar.MINUTE, startMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!before(endCal)) {
                    add(Calendar.DAY_OF_YEAR, -1)
                }
            }

            val durationMinutes = (((endCal.timeInMillis - startCal.timeInMillis) / 60_000L).toInt())
                .coerceAtLeast(1)
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(endCal.timeInMillis))

            val session = SleepSessionEntity(
                startTimeMillis = startCal.timeInMillis,
                endTimeMillis = endCal.timeInMillis,
                durationMinutes = durationMinutes,
                qualityScore = qualityScore.coerceIn(1, 5),
                targetMinutes = uiState.value.activeSleep.targetMinutes,
                tagKey = uiState.value.activeSleep.tagKey,
                dateKey = dateKey
            )
            repository.insertSleepSession(session)
        }
    }

    fun deleteSleepSession(session: SleepSessionEntity) {
        viewModelScope.launch {
            deleteSnoreClipsForSessionInternal(session.startTimeMillis)
            repository.deleteSleepSession(session.id)
        }
    }

    fun togglePlaySnoreClip(clip: SnoreRecordingEntity, onError: () -> Unit) {
        if (uiState.value.soundState.isPlaying || uiState.value.soundState.isYouTubePlaying) {
            soundEngine.stop()
        }
        snoreClipPlayer.togglePlay(clip, onError)
    }

    fun deleteSnoreClip(clip: SnoreRecordingEntity) {
        snoreClipPlayer.stopIfPlaying(clip.id)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { File(clip.filePath).delete() }
            }
            repository.deleteSnoreRecording(clip.id)
        }
    }

    private suspend fun deleteSnoreClipsForSessionInternal(sessionStartMillis: Long) {
        val clips = repository.getSnoreRecordingsForSession(sessionStartMillis)
        for (clip in clips) {
            snoreClipPlayer.stopIfPlaying(clip.id)
            withContext(Dispatchers.IO) {
                runCatching { File(clip.filePath).delete() }
            }
        }
        repository.deleteSnoreRecordingsForSession(sessionStartMillis)
    }

    override fun onCleared() {
        snoreClipPlayer.stop()
        super.onCleared()
    }

    fun toggleSound(soundId: SleepSoundId) {
        soundEngine.toggleSound(soundId)
    }

    fun toggleLocalAudio(track: CustomAudioEntity, onError: () -> Unit) {
        soundEngine.toggleLocalAudio(track.id, track.title, track.uriString, onError)
    }

    fun addCustomAudioTrack(uri: Uri) {
        try {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }
        val displayTitle = resolveAudioDisplayName(uri)
        viewModelScope.launch {
            repository.insertCustomAudio(
                CustomAudioEntity(
                    title = displayTitle,
                    uriString = uri.toString()
                )
            )
        }
    }

    fun deleteCustomAudioTrack(track: CustomAudioEntity) {
        if (uiState.value.soundState.activeLocalAudioId == track.id) {
            soundEngine.stop()
        }
        viewModelScope.launch {
            repository.deleteCustomAudio(track.id)
        }
    }

    fun searchYouTube(query: String) {
        if (query.isBlank()) return
        youtubeSearchState.value = YouTubeSearchUiState.Loading
        viewModelScope.launch {
            youtubeSearchState.value = youtubeRepository.search(query)
        }
    }

    fun selectYouTubeVideo(video: YouTubeVideoResult) {
        soundEngine.selectYouTubeVideo(
            ActiveYouTubeTrack(
                videoId = video.videoId,
                title = video.title,
                channelTitle = video.channelTitle
            )
        )
    }

    fun onYouTubePlaybackChanged(isPlaying: Boolean) {
        soundEngine.onYouTubePlaybackChanged(isPlaying)
    }

    fun closeYouTubePlayer() {
        soundEngine.closeYouTubePlayer()
    }

    fun setSoundVolume(volume: Float) {
        soundEngine.setVolume(volume)
    }

    fun setSoundTimer(minutes: Int?) {
        soundEngine.setTimerMinutes(minutes)
    }

    private fun resolveAudioDisplayName(uri: Uri): String {
        try {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) {
                                return name.substringBeforeLast('.')
                            }
                        }
                    }
                }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Audio"
    }

    fun hasMicPermission(): Boolean = noiseMonitor.hasMicPermission()

    private fun computeNextAlarmInfo(alarms: List<AlarmEntity>, now: Long): NextAlarmInfo? {
        val enabled = alarms.filter { it.isEnabled }
        if (enabled.isEmpty()) return null
        var bestAlarm: AlarmEntity? = null
        var bestTrigger = Long.MAX_VALUE
        for (alarm in enabled) {
            val trigger = AlarmScheduler.computeNextTriggerMillis(
                hour = alarm.hour,
                minute = alarm.minute,
                repeatDaysMask = alarm.repeatDaysMask,
                wakeWindowMinutes = alarm.wakeWindowMinutes,
                nowMillis = now
            )
            if (trigger < bestTrigger) {
                bestTrigger = trigger
                bestAlarm = alarm
            }
        }
        val chosen = bestAlarm ?: return null
        val idealBedtime = SleepCycleCalculator
            .computeBedtimeRecommendations(chosen.hour, chosen.minute)
            .firstOrNull { it.isRecommendedBest }
            ?: SleepCycleCalculator.computeBedtimeRecommendations(chosen.hour, chosen.minute).first()

        return NextAlarmInfo(
            alarm = chosen,
            triggerAtMillis = bestTrigger,
            recommendedBedHour = idealBedtime.bedtimeHour,
            recommendedBedMinute = idealBedtime.bedtimeMinute
        )
    }

    private fun computeThirtyDayRecap(
        sessions: List<SleepSessionEntity>,
        now: Long
    ): ThirtyDayRecap {
        val cutoff = now - 30L * 24L * 60L * 60L * 1000L
        val recent = sessions.filter { it.endTimeMillis >= cutoff }
        if (recent.isEmpty()) return ThirtyDayRecap()

        val totalMinutes = recent.sumOf { it.durationMinutes }
        val dailyTotals = recent.groupBy { s ->
            s.dateKey.ifEmpty {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(s.endTimeMillis))
            }
        }
        val nights = dailyTotals.size.coerceAtLeast(1)
        val avgDailyDuration = (totalMinutes.toFloat() / nights).roundToInt()
        val avgQuality = recent.map { it.qualityScore }.average().toFloat()
        val targetMet = recent.count { it.durationMinutes >= it.targetMinutes }

        val avgBed = computeCircularMeanClock(recent.map { it.startTimeMillis })
        val avgWake = computeCircularMeanClock(recent.map { it.endTimeMillis })

        return ThirtyDayRecap(
            nightsRecorded = nights,
            totalDurationMinutes = totalMinutes,
            avgDurationMinutes = avgDailyDuration,
            avgQuality = avgQuality,
            targetMetCount = targetMet,
            avgBedtimeClock = avgBed,
            avgWaketimeClock = avgWake
        )
    }

    private fun computeCircularMeanClock(timestamps: List<Long>): String? {
        if (timestamps.isEmpty()) return null
        var sumSin = 0.0
        var sumCos = 0.0
        val cal = Calendar.getInstance()
        for (ts in timestamps) {
            cal.timeInMillis = ts
            val minsOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val angle = 2.0 * PI * minsOfDay / 1440.0
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        var meanAngle = atan2(sumSin, sumCos)
        if (meanAngle < 0) meanAngle += 2.0 * PI
        val meanMinutes = ((meanAngle / (2.0 * PI)) * 1440.0).roundToInt() % 1440
        return String.format(Locale.getDefault(), "%02d:%02d", meanMinutes / 60, meanMinutes % 60)
    }

    private fun computeStatsSummary(
        sessions: List<SleepSessionEntity>,
        periodDays: Int,
        now: Long
    ): SleepStatsSummary {
        val cutoff = now - periodDays * 24L * 60L * 60L * 1000L
        val filtered = sessions.filter { it.endTimeMillis >= cutoff }

        val avgDuration = if (filtered.isEmpty()) 0 else {
            filtered.map { it.durationMinutes }.average().roundToInt()
        }
        val avgQuality = if (filtered.isEmpty()) 0f else {
            filtered.map { it.qualityScore }.average().toFloat()
        }
        val targetMet = filtered.count { it.durationMinutes >= it.targetMinutes }

        val dayBuckets = LinkedHashMap<Long, Pair<Int, Int>>()
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        for (i in 0..6) {
            dayBuckets[cal.timeInMillis] = Pair(cal.get(Calendar.DAY_OF_WEEK), 0)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        for (session in sessions) {
            val sCal = Calendar.getInstance().apply {
                timeInMillis = session.endTimeMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val existing = dayBuckets[sCal.timeInMillis]
            if (existing != null) {
                dayBuckets[sCal.timeInMillis] = existing.copy(second = existing.second + session.durationMinutes)
            }
        }

        val bars = dayBuckets.values.map { (dayOfWeek, mins) ->
            DailyBarData(dayIndex = dayOfWeek, hours = mins / 60f)
        }

        return SleepStatsSummary(
            avgDurationMinutes = avgDuration,
            avgQuality = avgQuality,
            totalSessions = filtered.size,
            targetMetCount = targetMet,
            weeklyBars = bars
        )
    }
}
