package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.PlayerEntity
import com.example.data.model.RecordTypes
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

private val ALLOWED_ROLES = setOf("Singles", "Doubles", "Mixed")
private val ALLOWED_SKILLS = setOf("Club", "Intermediate", "Advanced")
private val ALLOWED_RECORD_TYPES = setOf(
    RecordTypes.PARTICIPATION,
    RecordTypes.EXPENSE,
    RecordTypes.SHUTTLE,
)
private val ISO_DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

fun firestoreDocId(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

private fun sanitizeIsoDate(date: String): String =
    if (ISO_DATE_REGEX.matches(date)) date else "2026-01-01"

private fun sanitizeRole(role: String): String =
    if (role in ALLOWED_ROLES) role else "Doubles"

private fun sanitizeSkill(skill: String): String =
    if (skill in ALLOWED_SKILLS) skill else "Club"

private fun sanitizeRecordType(type: String): String =
    if (type in ALLOWED_RECORD_TYPES) type else RecordTypes.PARTICIPATION

@Keep
@IgnoreExtraProperties
data class CourtRecordFirestore(
    @DocumentId val id: String = "",
    val entityId: String = "",
    val date: String = "",
    val recordType: String = RecordTypes.PARTICIPATION,
    val name: String? = null,
    val value: Int = 1,
    val amount: Double = 0.0,
    val sponsor: String? = null,
    val person: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): CourtRecordEntity = CourtRecordEntity(
        id = entityId.ifBlank { id },
        date = date,
        recordType = recordType,
        name = name,
        value = value,
        amount = amount,
        sponsor = sponsor,
        person = person,
    )
}

@Keep
@IgnoreExtraProperties
data class PlayerProfileFirestore(
    @DocumentId val id: String = "",
    val name: String = "",
    val sortOrder: Int = 0,
    val nickname: String = "",
    val preferredRole: String = "Doubles",
    val skillLevel: String = "Club",
    val phone: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): PlayerEntity = PlayerEntity(
        name = name,
        sortOrder = sortOrder,
        nickname = nickname,
        preferredRole = preferredRole,
        skillLevel = skillLevel,
        phone = phone,
        notes = notes,
    )
}

@Keep
@IgnoreExtraProperties
data class MatchScoreFirestore(
    @DocumentId val id: String = "",
    val entityId: String = "",
    val date: String = "",
    val timeLabel: String = "06:30 AM",
    val courtLabel: String = "Court 01",
    val matchType: String = "Doubles",
    val teamA: String = "",
    val teamB: String = "",
    val set1Score: String = "",
    val set2Score: String = "",
    val set3Score: String = "",
    val winner: String = "",
    val upcoming: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): MatchScoreEntity = MatchScoreEntity(
        id = entityId.ifBlank { id },
        date = date,
        timeLabel = timeLabel,
        courtLabel = courtLabel,
        matchType = matchType,
        teamA = teamA,
        teamB = teamB,
        set1Score = set1Score,
        set2Score = set2Score,
        set3Score = set3Score,
        winner = winner,
        isUpcoming = upcoming,
        notes = notes,
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

fun CourtRecordEntity.toFirestoreCreateMap(): Map<String, Any> = buildMap {
    put("entityId", id.take(200))
    put("date", sanitizeIsoDate(date))
    put("recordType", sanitizeRecordType(recordType))
    name?.take(100)?.let { put("name", it) }
    put("value", value.coerceIn(0, 100))
    put("amount", amount.coerceIn(0.0, 10_000_000.0))
    sponsor?.take(100)?.let { put("sponsor", it) }
    person?.take(100)?.let { put("person", it) }
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
}

fun CourtRecordEntity.toFirestoreUpdateMap(): Map<String, Any?> = mapOf(
    "date" to sanitizeIsoDate(date),
    "recordType" to sanitizeRecordType(recordType),
    "name" to name?.take(100),
    "value" to value.coerceIn(0, 100),
    "amount" to amount.coerceIn(0.0, 10_000_000.0),
    "sponsor" to sponsor?.take(100),
    "person" to person?.take(100),
    "updatedAt" to FieldValue.serverTimestamp(),
)

fun PlayerEntity.toFirestoreCreateMap(): Map<String, Any> = mapOf(
    "name" to name.trim().take(100),
    "sortOrder" to sortOrder.coerceIn(0, 10_000),
    "nickname" to nickname.trim().take(60),
    "preferredRole" to sanitizeRole(preferredRole),
    "skillLevel" to sanitizeSkill(skillLevel),
    "phone" to phone.trim().take(40),
    "notes" to notes.trim().take(500),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
)

fun PlayerEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "sortOrder" to sortOrder.coerceIn(0, 10_000),
    "nickname" to nickname.trim().take(60),
    "preferredRole" to sanitizeRole(preferredRole),
    "skillLevel" to sanitizeSkill(skillLevel),
    "phone" to phone.trim().take(40),
    "notes" to notes.trim().take(500),
    "updatedAt" to FieldValue.serverTimestamp(),
)

fun MatchScoreEntity.toFirestoreCreateMap(): Map<String, Any> = mapOf(
    "entityId" to id.take(200),
    "date" to sanitizeIsoDate(date),
    "timeLabel" to timeLabel.trim().take(40),
    "courtLabel" to courtLabel.trim().take(60),
    "matchType" to matchType.trim().take(40),
    "teamA" to teamA.trim().ifBlank { "Team A" }.take(120),
    "teamB" to teamB.trim().ifBlank { "Team B" }.take(120),
    "set1Score" to set1Score.trim().take(40),
    "set2Score" to set2Score.trim().take(40),
    "set3Score" to set3Score.trim().take(40),
    "winner" to winner.trim().take(120),
    "upcoming" to isUpcoming,
    "notes" to notes.trim().take(500),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
)

fun MatchScoreEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "date" to sanitizeIsoDate(date),
    "timeLabel" to timeLabel.trim().take(40),
    "courtLabel" to courtLabel.trim().take(60),
    "matchType" to matchType.trim().take(40),
    "teamA" to teamA.trim().ifBlank { "Team A" }.take(120),
    "teamB" to teamB.trim().ifBlank { "Team B" }.take(120),
    "set1Score" to set1Score.trim().take(40),
    "set2Score" to set2Score.trim().take(40),
    "set3Score" to set3Score.trim().take(40),
    "winner" to winner.trim().take(120),
    "upcoming" to isUpcoming,
    "notes" to notes.trim().take(500),
    "updatedAt" to FieldValue.serverTimestamp(),
)
