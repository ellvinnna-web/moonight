package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SnoreRecordingDao {
    @Query("SELECT * FROM snore_recordings ORDER BY recordedAtMillis DESC")
    fun observeAll(): Flow<List<SnoreRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: SnoreRecordingEntity): Long

    @Query("SELECT * FROM snore_recordings WHERE sessionStartMillis = :sessionStartMillis ORDER BY recordedAtMillis ASC")
    suspend fun getBySessionStart(sessionStartMillis: Long): List<SnoreRecordingEntity>

    @Query("DELETE FROM snore_recordings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM snore_recordings WHERE sessionStartMillis = :sessionStartMillis")
    suspend fun deleteBySessionStart(sessionStartMillis: Long)
}
