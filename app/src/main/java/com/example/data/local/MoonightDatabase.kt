package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SleepSessionEntity::class,
        AlarmEntity::class,
        CustomAudioEntity::class,
        SnoreRecordingEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MoonightDatabase : RoomDatabase() {
    abstract fun sleepDao(): SleepDao
    abstract fun alarmDao(): AlarmDao
    abstract fun customAudioDao(): CustomAudioDao
    abstract fun snoreRecordingDao(): SnoreRecordingDao

    companion object {
        @Volatile
        private var instance: MoonightDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE alarms ADD COLUMN wakeWindowMinutes INTEGER NOT NULL DEFAULT 20"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE sleep_sessions ADD COLUMN movementCount INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE sleep_sessions ADD COLUMN screenOffMinutes INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE sleep_sessions ADD COLUMN dateKey TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_audio_tracks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        uriString TEXT NOT NULL,
                        addedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS snore_recordings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionStartMillis INTEGER NOT NULL,
                        recordedAtMillis INTEGER NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        peakDecibel INTEGER NOT NULL,
                        filePath TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MoonightDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoonightDatabase::class.java,
                    "moonight_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
