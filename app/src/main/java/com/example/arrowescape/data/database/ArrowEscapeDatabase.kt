package com.example.arrowescape.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerProfileEntity::class,
        LevelRecordEntity::class,
        DailyCompletionEntity::class,
        ActiveSnapshotEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ArrowEscapeDatabase : RoomDatabase() {
    abstract fun arrowEscapeDao(): ArrowEscapeDao

    companion object {
        @Volatile
        private var INSTANCE: ArrowEscapeDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE player_profile ADD COLUMN autoClearsRemaining INTEGER NOT NULL DEFAULT 100"
                )
                db.execSQL(
                    "ALTER TABLE player_profile ADD COLUMN xRaysRemaining INTEGER NOT NULL DEFAULT 100"
                )
                db.execSQL(
                    "ALTER TABLE player_profile ADD COLUMN heartRefillsRemaining INTEGER NOT NULL DEFAULT 100"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE player_profile SET hintsRemaining = 100, autoClearsRemaining = 100, xRaysRemaining = 100, heartRefillsRemaining = 100"
                )
            }
        }

        fun getInstance(context: Context): ArrowEscapeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArrowEscapeDatabase::class.java,
                    "arrow_escape.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
