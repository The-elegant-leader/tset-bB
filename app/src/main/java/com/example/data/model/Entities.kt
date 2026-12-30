package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object RecordTypes {
    const val PARTICIPATION = "participation"
    const val EXPENSE = "expense"
    const val SHUTTLE = "shuttle"
    const val ALL_PARTICIPANTS = "All participants"
}

@Entity(tableName = "court_records")
data class CourtRecordEntity(
    @PrimaryKey val id: String,
    val date: String,
    val recordType: String = RecordTypes.PARTICIPATION,
    val name: String? = null,
    val value: Int = 1,
    val amount: Double = 0.0,
    val sponsor: String? = null,
    val person: String? = null,
) {
    val isParticipation: Boolean
        get() = recordType != RecordTypes.EXPENSE && recordType != RecordTypes.SHUTTLE

    companion object {
        fun participationId(date: String, name: String): String = "$date:$name"

        fun expenseId(date: String, sponsor: String): String =
            if (sponsor.isNotBlank()) "expense:$date:$sponsor" else "expense:$date"

        fun shuttleId(date: String, sponsor: String): String =
            if (sponsor.isNotBlank()) "shuttle:$date:$sponsor" else "shuttle:$date"
    }
}

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val name: String,
    val sortOrder: Int,
    val nickname: String = "",
    val preferredRole: String = "Doubles",
    val skillLevel: String = "Club",
    val phone: String = "",
    val notes: String = "",
)

@Entity(tableName = "match_scores")
data class MatchScoreEntity(
    @PrimaryKey val id: String,
    val date: String,
    val timeLabel: String = "06:30 AM",
    val courtLabel: String = "Court 01",
    val matchType: String = "Doubles",
    val teamA: String,
    val teamB: String,
    val set1Score: String = "",
    val set2Score: String = "",
    val set3Score: String = "",
    val winner: String = "",
    val isUpcoming: Boolean = false,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

data class CloudSession(
    val username: String = "",
    val role: String = "viewer",
    val token: String = "",
    val serverUrl: String = DEFAULT_SERVER_URL,
) {
    val isConnected: Boolean get() = token.isNotBlank() && username.isNotBlank()
    val isAdmin: Boolean get() = role.equals("admin", ignoreCase = true)

    companion object {
        const val DEFAULT_SERVER_URL = "https://badmintonapp-delta.vercel.app"
    }
}

data class NotificationSettings(
    val matchesEnabled: Boolean = true,
    val bookingsEnabled: Boolean = true,
    val fcmToken: String = "",
)
