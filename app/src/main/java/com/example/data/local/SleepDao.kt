package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {
    @Query("SELECT * FROM sleep_sessions ORDER BY endTimeMillis DESC")
    fun observeAllSessions(): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_sessions WHERE endTimeMillis >= :sinceMillis ORDER BY endTimeMillis DESC")
    fun observeSessionsSince(sinceMillis: Long): Flow<List<SleepSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SleepSessionEntity): Long

    @Query("DELETE FROM sleep_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)
}
