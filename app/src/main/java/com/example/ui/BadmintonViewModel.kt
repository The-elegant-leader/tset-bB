package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BadmintonDatabase
import com.example.data.local.SessionPreferences
import com.example.data.model.CloudSession
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.NotificationSettings
import com.example.data.model.PlayerEntity
import com.example.data.model.RecordTypes
import com.example.data.remote.FirestoreRepository
import com.example.data.repository.BadmintonRepository
import com.example.data.repository.SyncResult
import com.example.domain.BadmintonCalculator
import com.example.domain.DateHelper
import com.example.domain.MonthlyAnalysis
import com.example.notifications.CourtNotificationHelper
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.auth.GoogleUserInfo
import com.example.ui.auth.currentFirebaseGoogleUser
import com.example.util.ConnectivityMonitor
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppTab(val label: String) {
    COURT("Court"),
    SCORES("Scores"),
    ANALYSIS("Stats"),
    SETTLE("Settle"),
    CLUB("Club"),
}

data class BadmintonUiState(
    val isLoading: Boolean = true,
    val isOnline: Boolean = true,
    val isFirebaseConfigured: Boolean = false,
    val selectedDate: String = DateHelper.todayIso(),
    val selectedMonth: String = DateHelper.currentMonth(),
    val players: List<String> = emptyList(),
    val playerProfiles: List<PlayerEntity> = emptyList(),
    val matchScores: List<MatchScoreEntity> = emptyList(),
    val allRecords: List<CourtRecordEntity> = emptyList(),
    val playerSearchQuery: String = "",
    val googleUser: GoogleUserInfo? = null,
    val cloudSession: CloudSession = CloudSession(),
    val offlineModeAccepted: Boolean = false,
    val notificationSettings: NotificationSettings = NotificationSettings(),
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val analysis: MonthlyAnalysis = BadmintonCalculator.calculateMonthlyAnalysis(
        emptyList(),
        emptyList(),
        DateHelper.currentMonth(),
    ),
) {
    val requiresSignIn: Boolean
        get() = !isLoading && googleUser == null && !cloudSession.isConnected && !offlineModeAccepted

    val isReadOnly: Boolean
        get() = googleUser == null && cloudSession.isConnected && !cloudSession.isAdmin

    val accountScopeKey: String
        get() = googleUser?.uid ?: cloudSession.username.takeIf { cloudSession.isConnected } ?: "local"

    val upcomingMatches: List<MatchScoreEntity>
        get() = matchScores.filter { it.isUpcoming }

    val completedMatches: List<MatchScoreEntity>
        get() = matchScores.filter { !it.isUpcoming }

    val dayRecords: List<CourtRecordEntity>
        get() = allRecords.filter { it.date == selectedDate }

    val dayParticipationMap: Map<String, Int>
        get() = dayRecords
            .filter { it.isParticipation && !it.name.isNullOrBlank() }
            .associate { it.name!! to maxOf(1, it.value) }

    val dayCourtExpenses: List<CourtRecordEntity>
        get() = dayRecords.filter { it.recordType == RecordTypes.EXPENSE }

    val dayShuttleExpenses: List<CourtRecordEntity>
        get() = dayRecords.filter { it.recordType == RecordTypes.SHUTTLE }

    val monthExpenses: List<CourtRecordEntity>
        get() = allRecords
            .filter { it.date.startsWith(selectedMonth) && !it.isParticipation }
            .sortedWith(compareByDescending<CourtRecordEntity> { it.date }.thenBy { it.recordType })

    val filteredPlayers: List<String>
        get() = if (playerSearchQuery.isBlank()) {
            players
        } else {
            players.filter { it.contains(playerSearchQuery.trim(), ignoreCase = true) }
        }
}

class BadmintonViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = BadmintonDatabase.getInstance(application)
    private val prefs = SessionPreferences(application)
    private val firebaseConfigured = CourtNotificationHelper.isFirebaseConfigured(appContext)
    private val firestoreRepository: FirestoreRepository? =
        if (firebaseConfigured) runCatching { FirestoreRepository(appContext) }.getOrNull() else null
    private val repository = BadmintonRepository(database.dao(), prefs, firestoreRepository)

    private val selectedDate = MutableStateFlow(DateHelper.todayIso())
    private val selectedMonth = MutableStateFlow(DateHelper.currentMonth())
    private val searchQuery = MutableStateFlow("")
    private val isLoading = MutableStateFlow(true)
    private val isSyncing = MutableStateFlow(false)
    private val syncStatus = MutableStateFlow<String?>(null)
    private val googleUser = MutableStateFlow<GoogleUserInfo?>(
        if (firebaseConfigured) runCatching { currentFirebaseGoogleUser() }.getOrNull() else null,
    )

    private var firestoreSyncJob: Job? = null
    private var autoSignInAttempted = false

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private data class ControlState(
        val selectedDate: String,
        val selectedMonth: String,
        val searchQuery: String,
        val isLoading: Boolean,
        val isSyncing: Boolean,
        val syncStatus: String?,
        val isOnline: Boolean,
        val googleUser: GoogleUserInfo?,
    )

    private data class DataSnapshot(
        val profiles: List<PlayerEntity>,
        val records: List<CourtRecordEntity>,
        val matches: List<MatchScoreEntity>,
        val session: CloudSession,
        val offlineAccepted: Boolean,
        val notifySettings: NotificationSettings,
    )

    private val controlFlow = combine(
        combine(selectedDate, selectedMonth, searchQuery) { date, month, q -> Triple(date, month, q) },
        combine(isLoading, isSyncing, syncStatus) { loading, syncing, msg -> Triple(loading, syncing, msg) },
        ConnectivityMonitor.observeIsOnline(appContext),
        googleUser,
    ) { left, right, online, gUser ->
        ControlState(
            selectedDate = left.first,
            selectedMonth = left.second,
            searchQuery = left.third,
            isLoading = right.first,
            isSyncing = right.second,
            syncStatus = right.third,
            isOnline = online,
            googleUser = gUser,
        )
    }

    private val dataFlow = combine(
        combine(repository.players, repository.allRecords, repository.matchScores) { p, r, m -> Triple(p, r, m) },
        combine(repository.cloudSession, repository.offlineModeAccepted, repository.notificationSettings) { s, o, n ->
            Triple(s, o, n)
        },
    ) { left, right ->
        DataSnapshot(left.first, left.second, left.third, right.first, right.second, right.third)
    }

    val uiState: StateFlow<BadmintonUiState> = combine(
        dataFlow,
        controlFlow,
    ) { data, ctrl ->
        val names = data.profiles.map { it.name }
        BadmintonUiState(
            isLoading = ctrl.isLoading,
            isOnline = ctrl.isOnline,
            isFirebaseConfigured = firebaseConfigured,
            selectedDate = ctrl.selectedDate,
            selectedMonth = ctrl.selectedMonth,
            players = names,
            playerProfiles = data.profiles,
            matchScores = data.matches,
            allRecords = data.records,
            playerSearchQuery = ctrl.searchQuery,
            googleUser = ctrl.googleUser,
            cloudSession = data.session,
            offlineModeAccepted = data.offlineAccepted,
            notificationSettings = data.notifySettings,
            isSyncing = ctrl.isSyncing,
            syncStatusMessage = ctrl.syncStatus,
            analysis = BadmintonCalculator.calculateMonthlyAnalysis(names, data.records, ctrl.selectedMonth),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BadmintonUiState(isFirebaseConfigured = firebaseConfigured),
    )

    init {
        CourtNotificationHelper.ensureChannels(appContext)
        viewModelScope.launch {
            if (firebaseConfigured) {
                val token = CourtNotificationHelper.fetchFcmTokenIfConfigured(appContext)
                if (!token.isNullOrBlank()) {
                    repository.saveFcmToken(token)
                }
            }
            val existingGoogle = googleUser.value
            if (existingGoogle != null) {
                startFirestoreSync(existingGoogle.uid, bootstrapFirst = false)
            }
            isLoading.value = false
        }
    }

    override fun onCleared() {
        firestoreSyncJob?.cancel()
        super.onCleared()
    }

    fun attemptAutoGoogleSignIn(activityContext: Context) {
        if (!firebaseConfigured || autoSignInAttempted) return
        autoSignInAttempted = true
        viewModelScope.launch {
            if (googleUser.value != null) return@launch
            val session = repository.cloudSession.first()
            val offlineAccepted = repository.offlineModeAccepted.first()
            if (session.isConnected || offlineAccepted) return@launch
            val silentUser = GoogleAuthHelper.attemptAutoSignIn(activityContext) ?: return@launch
            activateGoogleUser(silentUser)
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (!firebaseConfigured) {
            emitToast("Cloud sign-in is unavailable in this build.")
            return
        }
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            syncStatus.value = "Signing in with Google..."
            val result = GoogleAuthHelper.signInInteractive(activityContext)
            result.fold(
                onSuccess = { user ->
                    activateGoogleUser(user)
                },
                onFailure = { err ->
                    isSyncing.value = false
                    val msg = err.message ?: "Google sign-in failed."
                    syncStatus.value = msg
                    emitToast(msg)
                },
            )
        }
    }

    private suspend fun activateGoogleUser(user: GoogleUserInfo) {
        isSyncing.value = true
        syncStatus.value = "Connecting to your private cloud club..."
        // Disconnect any previous Vercel server session when switching to Google Cloud
        if (repository.cloudSession.first().isConnected) {
            prefsClearOnlyIfVercel()
        }
        repository.setOfflineModeAccepted(false)
        googleUser.value = user
        startFirestoreSync(user.uid, bootstrapFirst = true)
    }

    private suspend fun prefsClearOnlyIfVercel() {
        val session = repository.cloudSession.first()
        if (session.isConnected) {
            SessionPreferences(appContext).clearSession()
        }
    }

    private fun startFirestoreSync(uid: String, bootstrapFirst: Boolean) {
        val fs = firestoreRepository ?: run {
            isSyncing.value = false
            return
        }
        firestoreSyncJob?.cancel()
        firestoreSyncJob = viewModelScope.launch {
            if (bootstrapFirst) {
                when (val result = repository.bootstrapFirestoreOnSignIn(uid)) {
                    is SyncResult.Success -> {
                        val latest = repository.getLatestRecordDate()
                        if (latest != null && !latest.startsWith(DateHelper.currentMonth())) {
                            selectedDate.value = latest
                            selectedMonth.value = latest.take(7)
                        }
                        syncStatus.value = result.message
                        emitToast(result.message)
                    }
                    is SyncResult.Error -> {
                        syncStatus.value = result.message
                        emitToast(result.message)
                    }
                }
                isSyncing.value = false
            }

            launch {
                fs.observeRecords(uid)
                    .catch { emitToast("Cloud sync paused (offline or permission error)") }
                    .collect { records ->
                        repository.replaceLocalRecordsFromCloud(records)
                    }
            }
            launch {
                fs.observePlayers(uid)
                    .catch { /* logged by repository */ }
                    .collect { players ->
                        repository.replaceLocalPlayersFromCloud(players)
                    }
            }
            launch {
                fs.observeMatches(uid)
                    .catch { /* logged by repository */ }
                    .collect { matches ->
                        repository.replaceLocalMatchesFromCloud(matches)
                    }
            }
        }
    }

    fun selectDate(iso: String) {
        selectedDate.value = iso
        selectedMonth.value = iso.take(7)
    }

    fun shiftDate(deltaDays: Int) {
        selectDate(DateHelper.shiftDay(selectedDate.value, deltaDays))
    }

    fun jumpToToday() {
        selectDate(DateHelper.todayIso())
    }

    fun shiftMonth(deltaMonths: Int) {
        selectedMonth.value = DateHelper.shiftMonth(selectedMonth.value, deltaMonths)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun togglePlayer(name: String) {
        if (uiState.value.isReadOnly) {
            emitToast("Read-only cloud session")
            return
        }
        val current = uiState.value.dayParticipationMap[name] ?: 0
        setPlayerSessions(name, if (current > 0) 0 else 1)
    }

    fun setPlayerSessions(name: String, count: Int) {
        if (uiState.value.isReadOnly) {
            emitToast("Read-only cloud session")
            return
        }
        val clamped = count.coerceIn(0, 9)
        val date = selectedDate.value
        viewModelScope.launch {
            val result = repository.setParticipation(date, name, clamped)
            if (result is SyncResult.Error) emitToast(result.message)
        }
    }

    fun saveCourtExpense(amountText: String, sponsor: String, dateOverride: String? = null) {
        if (uiState.value.isReadOnly) {
            emitToast("Read-only cloud session")
            return
        }
        val date = dateOverride ?: selectedDate.value
        val amount = amountText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        if (amountText.isNotBlank() && (amount == null || amount < 0.0)) {
            emitToast("Enter a valid court amount")
            return
        }
        viewModelScope.launch {
            val result = repository.saveExpense(date, amount, sponsor)
            when (result) {
                is SyncResult.Success -> emitToast(
                    if (amount == null || amount <= 0.0) "Court expense removed for $date"
                    else "Court expense saved (${BadmintonCalculator.formatRs(amount)})",
                )
                is SyncResult.Error -> emitToast(result.message)
            }
        }
    }

    fun saveShuttleExpense(amountText: String, sponsor: String, dateOverride: String? = null) {
        if (uiState.value.isReadOnly) {
            emitToast("Read-only cloud session")
            return
        }
        val date = dateOverride ?: selectedDate.value
        val amount = amountText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        if (amountText.isNotBlank() && (amount == null || amount < 0.0)) {
            emitToast("Enter a valid shuttle amount")
            return
        }
        viewModelScope.launch {
            val result = repository.saveShuttle(date, amount, sponsor)
            when (result) {
                is SyncResult.Success -> emitToast(
                    if (amount == null || amount <= 0.0) "Shuttle entry removed for $date"
                    else "Shuttle purchase saved (${BadmintonCalculator.formatRs(amount)})",
                )
                is SyncResult.Error -> emitToast(result.message)
            }
        }
    }

    fun deleteExpenseRecord(id: String) {
        if (uiState.value.isReadOnly) {
            emitToast("Read-only cloud session")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteRecord(id)
            when (result) {
                is SyncResult.Success -> emitToast("Expense entry deleted")
                is SyncResult.Error -> emitToast(result.message)
            }
        }
    }

    fun clearSelectedDate() {
        if (uiState.value.isReadOnly) {
            emitToast("Read-only cloud session")
            return
        }
        val date = selectedDate.value
        viewModelScope.launch {
            val result = repository.clearDate(date)
            when (result) {
                is SyncResult.Success -> emitToast(result.message)
                is SyncResult.Error -> emitToast(result.message)
            }
        }
    }

    fun addPlayer(name: String) {
        viewModelScope.launch {
            val added = repository.addPlayer(name)
            emitToast(if (added) "Added ${name.trim()} to club roster" else "Player already exists or name is empty")
        }
    }

    fun savePlayerProfile(profile: PlayerEntity) {
        viewModelScope.launch {
            val result = repository.savePlayerProfile(profile)
            emitToast(
                if (result is SyncResult.Success) "Saved profile for ${profile.name}"
                else (result as SyncResult.Error).message,
            )
        }
    }

    fun removePlayer(name: String) {
        viewModelScope.launch {
            repository.removePlayer(name)
            emitToast("Removed $name from active roster")
        }
    }

    fun saveMatchScore(
        existingId: String?,
        date: String,
        timeLabel: String,
        courtLabel: String,
        matchType: String,
        teamA: String,
        teamB: String,
        set1: String,
        set2: String,
        set3: String,
        winner: String,
        isUpcoming: Boolean,
        notes: String,
    ) {
        if (teamA.isBlank() || teamB.isBlank()) {
            emitToast("Enter both players or teams")
            return
        }
        viewModelScope.launch {
            val entity = MatchScoreEntity(
                id = existingId ?: "match:$date:${UUID.randomUUID().toString().take(8)}",
                date = date,
                timeLabel = timeLabel.trim().ifBlank { "06:30 AM" },
                courtLabel = courtLabel.trim().ifBlank { "Court 01" },
                matchType = matchType,
                teamA = teamA.trim(),
                teamB = teamB.trim(),
                set1Score = set1.trim(),
                set2Score = set2.trim(),
                set3Score = set3.trim(),
                winner = winner.trim(),
                isUpcoming = isUpcoming,
                notes = notes.trim(),
                updatedAt = System.currentTimeMillis(),
            )
            val result = repository.saveMatchScore(entity)
            emitToast(
                if (result is SyncResult.Error) result.message
                else if (isUpcoming) "Scheduled match saved"
                else "Match score saved",
            )
        }
    }

    fun deleteMatchScore(id: String) {
        viewModelScope.launch {
            val result = repository.deleteMatchScore(id)
            emitToast(
                if (result is SyncResult.Error) result.message
                else "Match deleted",
            )
        }
    }

    fun setNotifyMatches(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotifyMatches(enabled)
            if (firebaseConfigured) {
                CourtNotificationHelper.updateTopicSubscription(
                    appContext,
                    CourtNotificationHelper.TOPIC_MATCHES,
                    enabled,
                )
            }
            emitToast(
                if (enabled) "Subscribed to upcoming match alerts"
                else "Muted upcoming match alerts",
            )
        }
    }

    fun setNotifyBookings(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotifyBookings(enabled)
            if (firebaseConfigured) {
                CourtNotificationHelper.updateTopicSubscription(
                    appContext,
                    CourtNotificationHelper.TOPIC_BOOKINGS,
                    enabled,
                )
            }
            emitToast(
                if (enabled) "Subscribed to court booking alerts"
                else "Muted court booking alerts",
            )
        }
    }

    fun sendTestMatchNotification() {
        val upcoming = uiState.value.upcomingMatches.firstOrNull()
        val title = upcoming?.let { "Upcoming Match · ${it.courtLabel}" } ?: "Upcoming Badminton Match"
        val body = upcoming?.let {
            "${it.teamA} vs ${it.teamB} on ${it.date} at ${it.timeLabel}."
        } ?: "Morning doubles match scheduled on Court 01 at 06:30 AM."
        val posted = CourtNotificationHelper.showNotification(
            context = appContext,
            channelId = CourtNotificationHelper.CHANNEL_MATCHES,
            notificationId = 1001,
            title = title,
            body = body,
            targetTab = CourtNotificationHelper.TAB_SCORES,
        )
        emitToast(if (posted) "Match alert sent" else "Grant notification permission first")
    }

    fun sendTestBookingNotification() {
        val latestDate = uiState.value.selectedDate
        val posted = CourtNotificationHelper.showNotification(
            context = appContext,
            channelId = CourtNotificationHelper.CHANNEL_BOOKINGS,
            notificationId = 1002,
            title = "Court Booking Confirmed · Court 01",
            body = "Slot confirmed for $latestDate (06:30 AM). Check attendance and split fees in Court Log.",
            targetTab = CourtNotificationHelper.TAB_COURT,
        )
        emitToast(if (posted) "Booking alert sent" else "Grant notification permission first")
    }

    fun continueOffline() {
        viewModelScope.launch {
            syncStatus.value = null
            repository.setOfflineModeAccepted(true)
        }
    }

    fun clearAllLocalRecords() {
        viewModelScope.launch {
            repository.clearAllLocalRecords()
            emitToast("Cleared local attendance & expense logs")
        }
    }

    fun connectCloud(serverUrl: String, username: String, password: String) {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            syncStatus.value = "Signing in..."
            val result = repository.connectCloud(serverUrl, username, password)
            isSyncing.value = false
            syncStatus.value = when (result) {
                is SyncResult.Success -> {
                    val latest = repository.getLatestRecordDate()
                    if (latest != null && !latest.startsWith(DateHelper.currentMonth())) {
                        selectedDate.value = latest
                        selectedMonth.value = latest.take(7)
                    }
                    result.message
                }
                is SyncResult.Error -> result.message
            }
            emitToast(syncStatus.value ?: "")
        }
    }

    fun syncFromCloud() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            syncStatus.value = "Syncing from cloud..."
            val gUser = googleUser.value
            val result = if (gUser != null) {
                repository.pullAllFromFirestore(gUser.uid)
            } else {
                repository.syncFromCloud()
            }
            isSyncing.value = false
            syncStatus.value = when (result) {
                is SyncResult.Success -> result.message
                is SyncResult.Error -> result.message
            }
            emitToast(syncStatus.value ?: "")
        }
    }

    fun pushLocalToCloud() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            syncStatus.value = "Uploading local records..."
            val result = if (googleUser.value != null) {
                repository.pushAllLocalToFirestore()
            } else {
                repository.pushLocalToCloud()
            }
            isSyncing.value = false
            syncStatus.value = when (result) {
                is SyncResult.Success -> result.message
                is SyncResult.Error -> result.message
            }
            emitToast(syncStatus.value ?: "")
        }
    }

    fun disconnectCloud(context: Context = appContext) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                firestoreSyncJob?.cancel()
                firestoreSyncJob = null
                if (googleUser.value != null) {
                    GoogleAuthHelper.signOut(context)
                    googleUser.value = null
                }
                repository.disconnectCloud()
            }
            syncStatus.value = "Switched to local mode"
            emitToast("Signed out of cloud sync")
        }
    }

    fun buildDailyWhatsAppMessage(): String =
        BadmintonCalculator.buildDailyWhatsAppMessage(selectedDate.value, uiState.value.dayRecords)

    fun buildMonthlyWhatsAppMessage(): String =
        BadmintonCalculator.buildMonthlyWhatsAppMessage(uiState.value.analysis)

    fun buildMonthlyExcelHtml(): String =
        BadmintonCalculator.buildMonthlyExcelHtml(
            month = uiState.value.selectedMonth,
            players = uiState.value.players,
            allRecords = uiState.value.allRecords,
            analysis = uiState.value.analysis,
        )

    private fun emitToast(message: String) {
        if (message.isNotBlank()) _toastMessage.tryEmit(message)
    }
}
