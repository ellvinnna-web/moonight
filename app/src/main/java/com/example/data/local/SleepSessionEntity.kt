package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sleep_sessions")
data class SleepSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMinutes: Int,
    val qualityScore: Int, // 1..5
    val targetMinutes: Int,
    val noiseEventsCount: Int = 0,
    val peakDecibel: Int = 0,
    val tagKey: String = "calm",
    val movementCount: Int = 0,
    val screenOffMinutes: Int = 0,
    val dateKey: String = ""
)
