package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val hour: Int,
    val minute: Int,
    val label: String,
    val isEnabled: Boolean = true,
    val repeatDaysMask: Int = 0, // Bitmask: bit 0=Mon .. bit 6=Sun; 0 = once
    val gentleWake: Boolean = true,
    val soundKey: String = "chime",
    val wakeWindowMinutes: Int = 20 // 10, 20, or 30 minutes before target
)
