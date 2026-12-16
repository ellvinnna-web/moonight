package com.example.sleep

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SleepTrackingLiveState(
    val isServiceRunning: Boolean = false,
    val movementCount: Int = 0,
    val screenOffMillis: Long = 0L,
    val screenOffStartedAt: Long? = null,
    val isScreenOff: Boolean = false,
    val lastWakeUpMillis: Long? = null
) {
    fun totalScreenOffMinutes(nowMillis: Long = System.currentTimeMillis()): Int {
        val ongoing = screenOffStartedAt?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
        return ((screenOffMillis + ongoing) / 60_000L).toInt()
    }
}

object SleepTrackingStateHolder {
    private val _state = MutableStateFlow(SleepTrackingLiveState())
    val state: StateFlow<SleepTrackingLiveState> = _state.asStateFlow()

    fun resetForStart(isCurrentlyScreenOff: Boolean, nowMillis: Long) {
        _state.value = SleepTrackingLiveState(
            isServiceRunning = true,
            movementCount = 0,
            screenOffMillis = 0L,
            screenOffStartedAt = if (isCurrentlyScreenOff) nowMillis else null,
            isScreenOff = isCurrentlyScreenOff,
            lastWakeUpMillis = null
        )
    }

    fun recordMovement() {
        _state.update { it.copy(movementCount = it.movementCount + 1) }
    }

    fun onScreenOff(nowMillis: Long) {
        _state.update { current ->
            if (current.isScreenOff) current
            else current.copy(isScreenOff = true, screenOffStartedAt = nowMillis)
        }
    }

    fun onScreenOn(nowMillis: Long) {
        _state.update { current ->
            val added = current.screenOffStartedAt?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
            current.copy(
                isScreenOff = false,
                screenOffStartedAt = null,
                screenOffMillis = current.screenOffMillis + added
            )
        }
    }

    fun snapshotAndClear(nowMillis: Long = System.currentTimeMillis()): Pair<Int, Int> {
        val current = _state.value
        val movements = current.movementCount
        val screenOffMins = current.totalScreenOffMinutes(nowMillis)
        _state.value = SleepTrackingLiveState(lastWakeUpMillis = nowMillis)
        return Pair(movements, screenOffMins)
    }

    fun clear() {
        _state.value = SleepTrackingLiveState()
    }
}
