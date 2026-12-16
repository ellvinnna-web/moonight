package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_audio_tracks")
data class CustomAudioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val uriString: String,
    val addedAtMillis: Long = System.currentTimeMillis()
)
