package com.example.arrowescape

import com.example.arrowescape.data.database.ActiveSnapshotEntity
import com.example.arrowescape.data.database.ArrowEscapeDao
import com.example.arrowescape.data.database.DailyCompletionEntity
import com.example.arrowescape.data.database.LevelRecordEntity
import com.example.arrowescape.data.database.PlayerProfileEntity
import com.example.arrowescape.game.engine.GameEngine
import com.example.arrowescape.game.generation.HandcraftedLevels
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.SavedGameplaySnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure JVM test for persistence DAO contract, snapshot restoration into GameEngine,
 * and transactional progress reset without requiring external Android SDK downloads.
 */
class GameRepositoryLogicTest {

    private class FakeArrowEscapeDao : ArrowEscapeDao {
        private val profile = MutableStateFlow<PlayerProfileEntity?>(null)
        private val records = MutableStateFlow<List<LevelRecordEntity>>(emptyList())
        private val dailies = MutableStateFlow<List<DailyCompletionEntity>>(emptyList())
        private val snapshot = MutableStateFlow<ActiveSnapshotEntity?>(null)

        override fun observeProfile(): Flow<PlayerProfileEntity?> = profile
        override suspend fun getProfileOnce(): PlayerProfileEntity? = profile.value
        override suspend fun upsertProfile(profile: PlayerProfileEntity) {
            this.profile.value = profile
        }

        override fun observeLevelRecords(): Flow<List<LevelRecordEntity>> = records
        override suspend fun getLevelRecord(levelNumber: Int): LevelRecordEntity? =
            records.value.firstOrNull { it.levelNumber == levelNumber }

        override suspend fun upsertLevelRecord(record: LevelRecordEntity) {
            val next = records.value.filterNot { it.levelNumber == record.levelNumber } + record
            records.value = next.sortedBy { it.levelNumber }
        }

        override fun observeDailyCompletions(): Flow<List<DailyCompletionEntity>> = dailies
        override suspend fun getDailyCompletion(dateKey: String): DailyCompletionEntity? =
            dailies.value.firstOrNull { it.dateKey == dateKey }

        override suspend fun upsertDailyCompletion(completion: DailyCompletionEntity) {
            val next = dailies.value.filterNot { it.dateKey == completion.dateKey } + completion
            dailies.value = next.sortedByDescending { it.dateKey }
        }

        override fun observeActiveSnapshot(): Flow<ActiveSnapshotEntity?> = snapshot
        override suspend fun getActiveSnapshotOnce(): ActiveSnapshotEntity? = snapshot.value
        override suspend fun upsertActiveSnapshot(snapshot: ActiveSnapshotEntity) {
            this.snapshot.value = snapshot
        }

        override suspend fun clearActiveSnapshot() {
            snapshot.value = null
        }

        override suspend fun clearAllLevelRecords() {
            records.value = emptyList()
        }

        override suspend fun clearAllDailyCompletions() {
            dailies.value = emptyList()
        }

        override suspend fun clearProfile() {
            profile.value = null
        }
    }

    @Test
    fun `snapshot save and engine restore preserves interrupted level state`() = runBlocking {
        val dao = FakeArrowEscapeDao()
        val level = HandcraftedLevels.levels.first()
        val engine = GameEngine()
        engine.loadLevel(level, GameMode.CAMPAIGN)

        // Extract arrow 1 and save snapshot
        engine.tapArrow(1)
        engine.onExtractionAnimationFinished()
        val snap = engine.toSnapshot()
        assertNotNull(snap)

        dao.upsertActiveSnapshot(
            ActiveSnapshotEntity(
                modeName = snap!!.mode.name,
                levelNumber = snap.levelNumber,
                remainingArrowIdsCsv = snap.remainingArrowIds.joinToString(","),
                heartsRemaining = snap.heartsRemaining,
                maxHearts = snap.maxHearts,
                mistakesMade = snap.mistakesMade,
                movesCount = snap.movesCount,
                hintsUsed = snap.hintsUsed
            )
        )

        val loaded = dao.getActiveSnapshotOnce()
        assertNotNull(loaded)
        val restoredEngine = GameEngine()
        restoredEngine.restoreFromSnapshot(
            level,
            SavedGameplaySnapshot(
                mode = GameMode.valueOf(loaded!!.modeName),
                levelNumber = loaded.levelNumber,
                remainingArrowIds = loaded.remainingArrowIdsCsv.split(",").map { it.toInt() },
                heartsRemaining = loaded.heartsRemaining,
                maxHearts = loaded.maxHearts,
                mistakesMade = loaded.mistakesMade,
                movesCount = loaded.movesCount,
                hintsUsed = loaded.hintsUsed
            )
        )

        assertEquals(level.arrows.size - 1, restoredEngine.state.value.remainingArrows.size)
        assertEquals(1, restoredEngine.state.value.movesCount)

        dao.resetAllProgress()
        assertNull(dao.getActiveSnapshotOnce())
        assertEquals(1, dao.observeProfile().first()?.currentCampaignLevel)
    }
}
