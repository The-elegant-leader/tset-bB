package com.example.data.repository

import com.example.data.local.BadmintonDao
import com.example.data.local.SeedData
import com.example.data.local.SessionPreferences
import com.example.data.model.CloudSession
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.NotificationSettings
import com.example.data.model.PlayerEntity
import com.example.data.model.RecordTypes
import com.example.data.remote.BadmintonApiFactory
import com.example.data.remote.LoginRequest
import com.example.data.remote.toDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

sealed interface SyncResult {
    data class Success(val message: String) : SyncResult
    data class Error(val message: String) : SyncResult
}

class BadmintonRepository(
    private val dao: BadmintonDao,
    private val prefs: SessionPreferences,
) {
    val allRecords: Flow<List<CourtRecordEntity>> = dao.observeAllRecords()
    val players: Flow<List<PlayerEntity>> = dao.observePlayers()
    val playerNames: Flow<List<String>> = players.map { list -> list.map { it.name } }
    val matchScores: Flow<List<MatchScoreEntity>> = dao.observeMatchScores()
    val cloudSession: Flow<CloudSession> = prefs.cloudSession
    val notificationSettings: Flow<NotificationSettings> = prefs.notificationSettings

    suspend fun ensureSeeded() {
        val alreadySeeded = prefs.isInitialSeeded.first()
        if (dao.getPlayerCount() == 0) {
            dao.upsertPlayers(SeedData.defaultPlayers())
        }
        if (!alreadySeeded && dao.getRecordCount() == 0) {
            dao.upsertRecords(SeedData.september2026Records())
        }
        if (!alreadySeeded && dao.getMatchScoreCount() == 0) {
            dao.upsertMatchScores(SeedData.sampleMatchScores())
        }
        if (!alreadySeeded) {
            prefs.markInitialSeeded()
        }
    }

    suspend fun getLatestRecordDate(): String? =
        dao.getAllRecordsSnapshot().maxByOrNull { it.date }?.date

    suspend fun loadSeptemberSampleData() {
        if (dao.getPlayerCount() == 0) {
            dao.upsertPlayers(SeedData.defaultPlayers())
        } else {
            val existing = dao.getPlayersSnapshot().map { it.name }.toSet()
            val missing = SeedData.defaultPlayers().filter { it.name !in existing }
            if (missing.isNotEmpty()) dao.upsertPlayers(missing)
        }
        dao.upsertRecords(SeedData.september2026Records())
        dao.upsertMatchScores(SeedData.sampleMatchScores())
    }

    suspend fun savePlayerProfile(player: PlayerEntity) {
        dao.upsertPlayer(player)
    }

    suspend fun saveMatchScore(match: MatchScoreEntity) {
        dao.upsertMatchScore(match)
    }

    suspend fun deleteMatchScore(id: String) {
        dao.deleteMatchScore(id)
    }

    suspend fun setNotifyMatches(enabled: Boolean) {
        prefs.setNotifyMatches(enabled)
    }

    suspend fun setNotifyBookings(enabled: Boolean) {
        prefs.setNotifyBookings(enabled)
    }

    suspend fun saveFcmToken(token: String) {
        prefs.saveFcmToken(token)
    }

    suspend fun clearAllLocalRecords() {
        dao.deleteAllRecords()
    }

    suspend fun setParticipation(date: String, playerName: String, value: Int): SyncResult {
        val id = CourtRecordEntity.participationId(date, playerName)
        return if (value <= 0) {
            dao.deleteRecordById(id)
            pushDeleteIfAdmin(id)
        } else {
            val entity = CourtRecordEntity(
                id = id,
                date = date,
                recordType = RecordTypes.PARTICIPATION,
                name = playerName,
                value = value,
            )
            dao.upsertRecord(entity)
            pushUpsertIfAdmin(entity)
        }
    }

    suspend fun saveExpense(date: String, amount: Double?, sponsor: String): SyncResult {
        val cleanSponsor = sponsor.trim()
        val id = CourtRecordEntity.expenseId(date, cleanSponsor)
        // Also remove any conflicting blank-sponsor entry on the same date if setting a named sponsor
        val existingDayExpenses = dao.getRecordsForDate(date)
            .filter { it.recordType == RecordTypes.EXPENSE }
        if (amount == null || amount <= 0.0) {
            dao.deleteRecordById(id)
            if (cleanSponsor.isNotEmpty()) {
                val fallback = existingDayExpenses.firstOrNull { it.sponsor == cleanSponsor || it.id == "expense:$date" }
                if (fallback != null && fallback.id != id) {
                    dao.deleteRecordById(fallback.id)
                    pushDeleteIfAdmin(fallback.id)
                }
            }
            return pushDeleteIfAdmin(id)
        } else {
            val entity = CourtRecordEntity(
                id = id,
                date = date,
                recordType = RecordTypes.EXPENSE,
                amount = amount,
                sponsor = cleanSponsor.ifBlank { RecordTypes.ALL_PARTICIPANTS },
            )
            dao.upsertRecord(entity)
            return pushUpsertIfAdmin(entity)
        }
    }

    suspend fun saveShuttle(date: String, amount: Double?, sponsor: String): SyncResult {
        val cleanSponsor = sponsor.trim()
        val id = CourtRecordEntity.shuttleId(date, cleanSponsor)
        if (amount == null || amount <= 0.0) {
            dao.deleteRecordById(id)
            return pushDeleteIfAdmin(id)
        } else {
            val entity = CourtRecordEntity(
                id = id,
                date = date,
                recordType = RecordTypes.SHUTTLE,
                amount = amount,
                sponsor = cleanSponsor.ifBlank { RecordTypes.ALL_PARTICIPANTS },
            )
            dao.upsertRecord(entity)
            return pushUpsertIfAdmin(entity)
        }
    }

    suspend fun deleteRecord(id: String): SyncResult {
        dao.deleteRecordById(id)
        return pushDeleteIfAdmin(id)
    }

    suspend fun clearDate(date: String): SyncResult {
        val toDelete = dao.getRecordsForDate(date).map { it.id }
        dao.deleteAllForDate(date)
        val session = prefs.cloudSession.first()
        if (!session.isConnected || !session.isAdmin) return SyncResult.Success("Cleared $date")
        return runCatching {
            val api = BadmintonApiFactory.create(session.serverUrl)
            toDelete.forEach { id ->
                api.deleteRecord("Bearer ${session.token}", id)
            }
            SyncResult.Success("Cleared $date on cloud")
        }.getOrElse { err ->
            SyncResult.Error("Cleared locally (cloud sync failed: ${err.localizedMessage ?: "network error"})")
        }
    }

    suspend fun addPlayer(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val current = dao.getPlayersSnapshot()
        if (current.any { it.name.equals(trimmed, ignoreCase = true) }) return false
        val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
        dao.upsertPlayer(PlayerEntity(name = trimmed, sortOrder = nextOrder))
        return true
    }

    suspend fun removePlayer(name: String) {
        dao.deletePlayer(name)
    }

    suspend fun connectCloud(serverUrl: String, username: String, password: String): SyncResult {
        val trimmedUrl = serverUrl.trim().trimEnd('/').ifEmpty { CloudSession.DEFAULT_SERVER_URL }
        val trimmedUser = username.trim()
        if (trimmedUser.isEmpty() || password.isEmpty()) {
            return SyncResult.Error("Enter both username and password.")
        }
        return runCatching {
            val api = BadmintonApiFactory.create(trimmedUrl)
            val health = api.health()
            if (!health.isSuccessful || health.body()?.ok != true) {
                return SyncResult.Error("Server health check failed (${health.code()}).")
            }
            val loginResp = api.login(LoginRequest(username = trimmedUser, password = password))
            val body = loginResp.body()
            if (!loginResp.isSuccessful || body == null || body.token.isBlank()) {
                return SyncResult.Error("Invalid username or password.")
            }
            val session = CloudSession(
                username = body.username.ifBlank { trimmedUser },
                role = body.role.ifBlank { "viewer" },
                token = body.token,
                serverUrl = trimmedUrl,
            )
            prefs.saveSession(session)
            pullFromCloud(session)
        }.getOrElse { err ->
            SyncResult.Error("Could not connect: ${err.localizedMessage ?: "network error"}")
        }
    }

    suspend fun syncFromCloud(): SyncResult {
        val session = prefs.cloudSession.first()
        if (!session.isConnected) return SyncResult.Error("Not signed in to cloud.")
        return pullFromCloud(session)
    }

    private suspend fun pullFromCloud(session: CloudSession): SyncResult {
        return runCatching {
            val api = BadmintonApiFactory.create(session.serverUrl)
            val response = api.getRecords("Bearer ${session.token}")
            if (response.code() == 401) {
                prefs.clearSession()
                return SyncResult.Error("Cloud session expired. Please sign in again.")
            }
            val dtos = response.body()
            if (!response.isSuccessful || dtos == null) {
                return SyncResult.Error("Failed to fetch cloud records (${response.code()}).")
            }
            val entities = dtos.map { it.toEntity() }
            dao.deleteAllRecords()
            if (entities.isNotEmpty()) {
                dao.upsertRecords(entities)
            }
            // Ensure any player appearing in cloud records exists in local roster
            val existingPlayers = dao.getPlayersSnapshot().map { it.name }.toMutableSet()
            var nextOrder = (dao.getPlayersSnapshot().maxOfOrNull { it.sortOrder } ?: -1) + 1
            val newPlayers = mutableListOf<PlayerEntity>()
            entities.filter { it.isParticipation }.mapNotNull { it.name }.forEach { name ->
                if (existingPlayers.add(name)) {
                    newPlayers.add(PlayerEntity(name = name, sortOrder = nextOrder++))
                }
            }
            if (newPlayers.isNotEmpty()) {
                dao.upsertPlayers(newPlayers)
            }
            SyncResult.Success("Synced ${entities.size} records from cloud")
        }.getOrElse { err ->
            SyncResult.Error("Sync failed: ${err.localizedMessage ?: "network error"}")
        }
    }

    suspend fun pushLocalToCloud(): SyncResult {
        val session = prefs.cloudSession.first()
        if (!session.isConnected) return SyncResult.Error("Sign in to cloud first.")
        if (!session.isAdmin) return SyncResult.Error("Read-only account cannot push changes.")
        return runCatching {
            val api = BadmintonApiFactory.create(session.serverUrl)
            val local = dao.getAllRecordsSnapshot().map { it.toDto() }
            val resp = api.upsertBatch("Bearer ${session.token}", local)
            if (resp.code() == 401) {
                prefs.clearSession()
                return SyncResult.Error("Session expired. Sign in again.")
            }
            if (!resp.isSuccessful) {
                return SyncResult.Error("Push failed (${resp.code()}).")
            }
            SyncResult.Success("Pushed ${local.size} records to cloud")
        }.getOrElse { err ->
            SyncResult.Error("Push failed: ${err.localizedMessage ?: "network error"}")
        }
    }

    suspend fun disconnectCloud() {
        prefs.clearSession()
    }

    private suspend fun pushUpsertIfAdmin(entity: CourtRecordEntity): SyncResult {
        val session = prefs.cloudSession.first()
        if (!session.isConnected || !session.isAdmin) return SyncResult.Success("Saved locally")
        return runCatching {
            val api = BadmintonApiFactory.create(session.serverUrl)
            val resp = api.upsertRecord("Bearer ${session.token}", entity.toDto())
            if (resp.code() == 401) {
                prefs.clearSession()
                return SyncResult.Error("Saved locally; cloud session expired.")
            }
            if (!resp.isSuccessful) {
                return SyncResult.Error("Saved locally; cloud returned ${resp.code()}.")
            }
            SyncResult.Success("Saved & synced")
        }.getOrElse {
            SyncResult.Error("Saved locally (offline)")
        }
    }

    private suspend fun pushDeleteIfAdmin(id: String): SyncResult {
        val session = prefs.cloudSession.first()
        if (!session.isConnected || !session.isAdmin) return SyncResult.Success("Removed locally")
        return runCatching {
            val api = BadmintonApiFactory.create(session.serverUrl)
            val resp = api.deleteRecord("Bearer ${session.token}", id)
            if (resp.code() == 401) {
                prefs.clearSession()
                return SyncResult.Error("Removed locally; cloud session expired.")
            }
            if (!resp.isSuccessful && resp.code() != 404) {
                return SyncResult.Error("Removed locally; cloud returned ${resp.code()}.")
            }
            SyncResult.Success("Removed & synced")
        }.getOrElse {
            SyncResult.Error("Removed locally (offline)")
        }
    }
}
