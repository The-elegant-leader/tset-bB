package com.example.data.repository

import com.example.data.local.BadmintonDao
import com.example.data.local.SessionPreferences
import com.example.data.model.CloudSession
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.NotificationSettings
import com.example.data.model.PlayerEntity
import com.example.data.model.RecordTypes
import com.example.data.remote.BadmintonApiFactory
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.LoginRequest
import com.example.data.remote.toDto
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
    private val firestoreRepository: FirestoreRepository? = null,
) {
    val allRecords: Flow<List<CourtRecordEntity>> = dao.observeAllRecords()
    val players: Flow<List<PlayerEntity>> = dao.observePlayers()
    val playerNames: Flow<List<String>> = players.map { list -> list.map { it.name } }
    val matchScores: Flow<List<MatchScoreEntity>> = dao.observeMatchScores()
    val cloudSession: Flow<CloudSession> = prefs.cloudSession
    val offlineModeAccepted: Flow<Boolean> = prefs.offlineModeAccepted
    val notificationSettings: Flow<NotificationSettings> = prefs.notificationSettings

    private fun isGoogleCloudActive(): Boolean =
        firestoreRepository != null && runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)

    suspend fun setOfflineModeAccepted(accepted: Boolean) {
        prefs.setOfflineModeAccepted(accepted)
    }

    suspend fun getLatestRecordDate(): String? =
        dao.getAllRecordsSnapshot().maxByOrNull { it.date }?.date

    suspend fun savePlayerProfile(player: PlayerEntity): SyncResult {
        dao.upsertPlayer(player)
        return pushPlayerToFirestoreIfActive(player)
    }

    suspend fun saveMatchScore(match: MatchScoreEntity): SyncResult {
        dao.upsertMatchScore(match)
        return pushMatchToFirestoreIfActive(match)
    }

    suspend fun deleteMatchScore(id: String): SyncResult {
        dao.deleteMatchScore(id)
        if (!isGoogleCloudActive()) return SyncResult.Success("Removed locally")
        val fs = firestoreRepository ?: return SyncResult.Success("Removed locally")
        return fs.deleteMatch(id).fold(
            onSuccess = { SyncResult.Success("Removed & synced") },
            onFailure = { SyncResult.Error("Removed locally (cloud sync pending)") },
        )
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

    suspend fun clearAllLocalUserData() {
        dao.deleteAllRecords()
        dao.deleteAllPlayers()
        dao.deleteAllMatchScores()
    }

    suspend fun hasLocalData(): Boolean =
        dao.getRecordCount() > 0 || dao.getPlayerCount() > 0 || dao.getMatchScoreCount() > 0

    // Mirror remote Firestore snapshots into local Room cache
    suspend fun replaceLocalRecordsFromCloud(records: List<CourtRecordEntity>) {
        dao.deleteAllRecords()
        if (records.isNotEmpty()) dao.upsertRecords(records)
    }

    suspend fun replaceLocalPlayersFromCloud(players: List<PlayerEntity>) {
        dao.deleteAllPlayers()
        if (players.isNotEmpty()) dao.upsertPlayers(players)
    }

    suspend fun replaceLocalMatchesFromCloud(matches: List<MatchScoreEntity>) {
        dao.deleteAllMatchScores()
        if (matches.isNotEmpty()) dao.upsertMatchScores(matches)
    }

    suspend fun bootstrapFirestoreOnSignIn(uid: String): SyncResult {
        val fs = firestoreRepository ?: return SyncResult.Error("Firestore is unavailable.")
        val remoteHasData = fs.hasAnyRemoteData(uid).getOrElse { err ->
            return SyncResult.Error("Could not reach cloud: ${err.localizedMessage ?: "network error"}")
        }
        return if (!remoteHasData && hasLocalData()) {
            pushAllLocalToFirestore()
        } else {
            pullAllFromFirestore(uid)
        }
    }

    suspend fun pullAllFromFirestore(uid: String): SyncResult {
        val fs = firestoreRepository ?: return SyncResult.Error("Firestore is unavailable.")
        return fs.fetchAllOnce(uid).fold(
            onSuccess = { (records, players, matches) ->
                replaceLocalRecordsFromCloud(records)
                replaceLocalPlayersFromCloud(players)
                replaceLocalMatchesFromCloud(matches)
                SyncResult.Success("Synced ${records.size} records & ${players.size} players")
            },
            onFailure = { err ->
                SyncResult.Error("Cloud sync failed: ${err.localizedMessage ?: "network error"}")
            },
        )
    }

    suspend fun pushAllLocalToFirestore(): SyncResult {
        val fs = firestoreRepository ?: return SyncResult.Error("Firestore is unavailable.")
        val records = dao.getAllRecordsSnapshot()
        val players = dao.getPlayersSnapshot()
        val matches = dao.getMatchScoresSnapshot()
        return fs.pushAllLocal(records, players, matches).fold(
            onSuccess = { count -> SyncResult.Success("Uploaded $count items to your cloud club") },
            onFailure = { err -> SyncResult.Error("Cloud upload failed: ${err.localizedMessage ?: "network error"}") },
        )
    }

    suspend fun setParticipation(date: String, playerName: String, value: Int): SyncResult {
        val id = CourtRecordEntity.participationId(date, playerName)
        return if (value <= 0) {
            dao.deleteRecordById(id)
            pushDeleteRecord(id)
        } else {
            val entity = CourtRecordEntity(
                id = id,
                date = date,
                recordType = RecordTypes.PARTICIPATION,
                name = playerName,
                value = value,
            )
            dao.upsertRecord(entity)
            pushUpsertRecord(entity)
        }
    }

    suspend fun saveExpense(date: String, amount: Double?, sponsor: String): SyncResult {
        val cleanSponsor = sponsor.trim()
        val id = CourtRecordEntity.expenseId(date, cleanSponsor)
        val existingDayExpenses = dao.getRecordsForDate(date)
            .filter { it.recordType == RecordTypes.EXPENSE }
        return if (amount == null || amount <= 0.0) {
            dao.deleteRecordById(id)
            if (cleanSponsor.isNotEmpty()) {
                val fallback = existingDayExpenses.firstOrNull {
                    it.sponsor == cleanSponsor || it.id == "expense:$date"
                }
                if (fallback != null && fallback.id != id) {
                    dao.deleteRecordById(fallback.id)
                    pushDeleteRecord(fallback.id)
                }
            }
            pushDeleteRecord(id)
        } else {
            val entity = CourtRecordEntity(
                id = id,
                date = date,
                recordType = RecordTypes.EXPENSE,
                amount = amount,
                sponsor = cleanSponsor.ifBlank { RecordTypes.ALL_PARTICIPANTS },
            )
            dao.upsertRecord(entity)
            pushUpsertRecord(entity)
        }
    }

    suspend fun saveShuttle(date: String, amount: Double?, sponsor: String): SyncResult {
        val cleanSponsor = sponsor.trim()
        val id = CourtRecordEntity.shuttleId(date, cleanSponsor)
        return if (amount == null || amount <= 0.0) {
            dao.deleteRecordById(id)
            pushDeleteRecord(id)
        } else {
            val entity = CourtRecordEntity(
                id = id,
                date = date,
                recordType = RecordTypes.SHUTTLE,
                amount = amount,
                sponsor = cleanSponsor.ifBlank { RecordTypes.ALL_PARTICIPANTS },
            )
            dao.upsertRecord(entity)
            pushUpsertRecord(entity)
        }
    }

    suspend fun deleteRecord(id: String): SyncResult {
        dao.deleteRecordById(id)
        return pushDeleteRecord(id)
    }

    suspend fun clearDate(date: String): SyncResult {
        val toDelete = dao.getRecordsForDate(date).map { it.id }
        dao.deleteAllForDate(date)
        if (isGoogleCloudActive()) {
            val fs = firestoreRepository
            if (fs != null) {
                return fs.deleteRecords(toDelete).fold(
                    onSuccess = { SyncResult.Success("Cleared $date in cloud") },
                    onFailure = { SyncResult.Error("Cleared locally (cloud sync pending)") },
                )
            }
        }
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
        val player = PlayerEntity(name = trimmed, sortOrder = nextOrder)
        dao.upsertPlayer(player)
        pushPlayerToFirestoreIfActive(player)
        return true
    }

    suspend fun removePlayer(name: String) {
        dao.deletePlayer(name)
        if (isGoogleCloudActive()) {
            firestoreRepository?.deletePlayer(name)
        }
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
            val existingPlayers = dao.getPlayersSnapshot().map { it.name }.toMutableSet()
            var nextOrder = (dao.getPlayersSnapshot().maxOfOrNull { it.sortOrder } ?: -1) + 1
            val discoveredNames = sortedSetOf<String>()
            entities.forEach { rec ->
                if (rec.isParticipation && !rec.name.isNullOrBlank()) {
                    discoveredNames.add(rec.name.trim())
                }
                val sponsor = rec.sponsor?.trim()
                if (!sponsor.isNullOrEmpty() && !sponsor.equals(RecordTypes.ALL_PARTICIPANTS, ignoreCase = true)) {
                    discoveredNames.add(sponsor)
                }
            }
            val newPlayers = mutableListOf<PlayerEntity>()
            discoveredNames.forEach { name ->
                if (existingPlayers.add(name)) {
                    newPlayers.add(PlayerEntity(name = name, sortOrder = nextOrder++))
                }
            }
            if (newPlayers.isNotEmpty()) {
                dao.upsertPlayers(newPlayers)
            }
            SyncResult.Success("Synced ${entities.size} records & ${discoveredNames.size} players")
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
        clearAllLocalUserData()
    }

    private suspend fun pushPlayerToFirestoreIfActive(player: PlayerEntity): SyncResult {
        if (!isGoogleCloudActive()) return SyncResult.Success("Saved locally")
        val fs = firestoreRepository ?: return SyncResult.Success("Saved locally")
        return fs.upsertPlayer(player).fold(
            onSuccess = { SyncResult.Success("Saved & synced") },
            onFailure = { SyncResult.Error("Saved locally (cloud sync pending)") },
        )
    }

    private suspend fun pushMatchToFirestoreIfActive(match: MatchScoreEntity): SyncResult {
        if (!isGoogleCloudActive()) return SyncResult.Success("Saved locally")
        val fs = firestoreRepository ?: return SyncResult.Success("Saved locally")
        return fs.upsertMatch(match).fold(
            onSuccess = { SyncResult.Success("Saved & synced") },
            onFailure = { SyncResult.Error("Saved locally (cloud sync pending)") },
        )
    }

    private suspend fun pushUpsertRecord(entity: CourtRecordEntity): SyncResult {
        if (isGoogleCloudActive()) {
            val fs = firestoreRepository
            if (fs != null) {
                return fs.upsertRecord(entity).fold(
                    onSuccess = { SyncResult.Success("Saved & synced") },
                    onFailure = { SyncResult.Error("Saved locally (cloud sync pending)") },
                )
            }
        }
        return pushUpsertIfAdmin(entity)
    }

    private suspend fun pushDeleteRecord(id: String): SyncResult {
        if (isGoogleCloudActive()) {
            val fs = firestoreRepository
            if (fs != null) {
                return fs.deleteRecord(id).fold(
                    onSuccess = { SyncResult.Success("Removed & synced") },
                    onFailure = { SyncResult.Error("Removed locally (cloud sync pending)") },
                )
            }
        }
        return pushDeleteIfAdmin(id)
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
