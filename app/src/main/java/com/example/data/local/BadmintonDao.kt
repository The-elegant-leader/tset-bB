package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.PlayerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BadmintonDao {
    @Query("SELECT * FROM court_records ORDER BY date DESC, id ASC")
    fun observeAllRecords(): Flow<List<CourtRecordEntity>>

    @Query("SELECT * FROM court_records")
    suspend fun getAllRecordsSnapshot(): List<CourtRecordEntity>

    @Query("SELECT * FROM court_records WHERE date = :date")
    suspend fun getRecordsForDate(date: String): List<CourtRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: CourtRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<CourtRecordEntity>)

    @Query("DELETE FROM court_records WHERE id = :id")
    suspend fun deleteRecordById(id: String)

    @Query("DELETE FROM court_records WHERE date = :date")
    suspend fun deleteAllForDate(date: String)

    @Query("DELETE FROM court_records")
    suspend fun deleteAllRecords()

    @Query("SELECT * FROM players ORDER BY sortOrder ASC, name ASC")
    fun observePlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players ORDER BY sortOrder ASC, name ASC")
    suspend fun getPlayersSnapshot(): List<PlayerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayers(players: List<PlayerEntity>)

    @Query("DELETE FROM players WHERE name = :name")
    suspend fun deletePlayer(name: String)

    @Query("DELETE FROM players")
    suspend fun deleteAllPlayers()

    @Query("SELECT COUNT(*) FROM players")
    suspend fun getPlayerCount(): Int

    @Query("SELECT COUNT(*) FROM court_records")
    suspend fun getRecordCount(): Int

    // Offline Match Scores & Upcoming Matches
    @Query("SELECT * FROM match_scores ORDER BY isUpcoming DESC, date DESC, updatedAt DESC")
    fun observeMatchScores(): Flow<List<MatchScoreEntity>>

    @Query("SELECT * FROM match_scores")
    suspend fun getMatchScoresSnapshot(): List<MatchScoreEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchScore(match: MatchScoreEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchScores(matches: List<MatchScoreEntity>)

    @Query("DELETE FROM match_scores WHERE id = :id")
    suspend fun deleteMatchScore(id: String)

    @Query("DELETE FROM match_scores")
    suspend fun deleteAllMatchScores()

    @Query("SELECT COUNT(*) FROM match_scores")
    suspend fun getMatchScoreCount(): Int
}
