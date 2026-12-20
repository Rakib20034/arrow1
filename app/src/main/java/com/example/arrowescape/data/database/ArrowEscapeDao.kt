package com.example.arrowescape.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ArrowEscapeDao {

    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM level_records ORDER BY levelNumber ASC")
    fun observeLevelRecords(): Flow<List<LevelRecordEntity>>

    @Query("SELECT * FROM level_records WHERE levelNumber = :levelNumber")
    suspend fun getLevelRecord(levelNumber: Int): LevelRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLevelRecord(record: LevelRecordEntity)

    @Query("SELECT * FROM daily_completions ORDER BY dateKey DESC")
    fun observeDailyCompletions(): Flow<List<DailyCompletionEntity>>

    @Query("SELECT * FROM daily_completions WHERE dateKey = :dateKey")
    suspend fun getDailyCompletion(dateKey: String): DailyCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyCompletion(completion: DailyCompletionEntity)

    @Query("SELECT * FROM active_snapshot WHERE id = 1")
    fun observeActiveSnapshot(): Flow<ActiveSnapshotEntity?>

    @Query("SELECT * FROM active_snapshot WHERE id = 1")
    suspend fun getActiveSnapshotOnce(): ActiveSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveSnapshot(snapshot: ActiveSnapshotEntity)

    @Query("DELETE FROM active_snapshot")
    suspend fun clearActiveSnapshot()

    @Query("DELETE FROM level_records")
    suspend fun clearAllLevelRecords()

    @Query("DELETE FROM daily_completions")
    suspend fun clearAllDailyCompletions()

    @Query("DELETE FROM player_profile")
    suspend fun clearProfile()

    @Transaction
    suspend fun resetAllProgress() {
        clearActiveSnapshot()
        clearAllLevelRecords()
        clearAllDailyCompletions()
        upsertProfile(PlayerProfileEntity())
    }
}
