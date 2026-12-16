package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "snore_recordings")
data class SnoreRecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionStartMillis: Long,
    val recordedAtMillis: Long,
    val durationSeconds: Int,
    val peakDecibel: Int,
    val filePath: String
)
