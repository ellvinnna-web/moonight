package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomAudioDao {
    @Query("SELECT * FROM custom_audio_tracks ORDER BY addedAtMillis DESC")
    fun observeAll(): Flow<List<CustomAudioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(track: CustomAudioEntity): Long

    @Query("DELETE FROM custom_audio_tracks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
