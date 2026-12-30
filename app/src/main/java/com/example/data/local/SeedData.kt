package com.example.data.local

import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.PlayerEntity
import com.example.data.model.RecordTypes

/**
 * Exact club roster and September 2026 sheet data ported verbatim from
 * https://badmintonapp-delta.vercel.app/
 */
object SeedData {
    const val SEED_MONTH = "2026-09"

    val DEFAULT_PEOPLE: List<String> = listOf(
        "AYAPPA",
        "BABA PRASAD",
        "GANESH",
        "HARI",
        "MURALI",
        "RK",
        "Raj",
        "Sukhdev",
        "SHASTRI",
        "SIDHU",
        "VINOD",
        "Saurav",
        "Hari Trifecta",
    )

    private val SEPTEMBER_2026_ATTENDANCE: Map<String, List<Int>> = mapOf(
        "AYAPPA" to listOf(1, 1, 1, 0, 0, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1),
        "BABA PRASAD" to listOf(1, 1, 1, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 1),
        "GANESH" to listOf(1, 1, 1, 1, 0, 1, 1, 1, 1, 0, 0, 0, 0, 1, 0),
        "HARI" to listOf(1, 1, 1, 1, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
        "MURALI" to listOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
        "RK" to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 0),
        "Raj" to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        "Sukhdev" to listOf(1, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1, 0, 0),
        "SHASTRI" to listOf(1, 0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0),
        "SIDHU" to listOf(2, 1, 1, 0, 0, 1, 0, 1, 2, 2, 1, 2, 2, 2, 1),
        "VINOD" to listOf(0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 1, 1, 1, 0, 0),
    )

    private val SEPTEMBER_20_PARTICIPANTS = listOf("HARI", "Hari Trifecta", "RK", "SIDHU")

    fun defaultPlayers(): List<PlayerEntity> =
        DEFAULT_PEOPLE.mapIndexed { index, name ->
            val (role, skill, note) = when (name) {
                "MURALI" -> Triple("Doubles", "Advanced", "Court booking organizer & regular sponsor")
                "SIDHU" -> Triple("Singles / Doubles", "Advanced", "Frequent double-session player")
                "HARI" -> Triple("Doubles", "Intermediate", "Net play specialist")
                "AYAPPA" -> Triple("Doubles", "Intermediate", "Steady back-court smasher")
                "BABA PRASAD" -> Triple("Doubles", "Intermediate", "Consistent morning player")
                "GANESH" -> Triple("Doubles", "Club", "Prefers fast rallies")
                else -> Triple("Doubles", "Club", "")
            }
            PlayerEntity(
                name = name,
                sortOrder = index,
                preferredRole = role,
                skillLevel = skill,
                notes = note,
            )
        }

    fun sampleMatchScores(): List<MatchScoreEntity> = listOf(
        MatchScoreEntity(
            id = "match:2026-09-20:1",
            date = "2026-09-20",
            timeLabel = "06:30 AM",
            courtLabel = "Court 01",
            matchType = "Doubles",
            teamA = "HARI & SIDHU",
            teamB = "RK & Hari Trifecta",
            set1Score = "21-17",
            set2Score = "18-21",
            set3Score = "21-16",
            winner = "HARI & SIDHU",
            isUpcoming = false,
            notes = "Tight three-setter decided at net exchanges.",
        ),
        MatchScoreEntity(
            id = "match:2026-09-15:1",
            date = "2026-09-15",
            timeLabel = "06:15 AM",
            courtLabel = "Court 01",
            matchType = "Doubles",
            teamA = "MURALI & AYAPPA",
            teamB = "BABA PRASAD & HARI",
            set1Score = "21-19",
            set2Score = "21-15",
            set3Score = "",
            winner = "MURALI & AYAPPA",
            isUpcoming = false,
            notes = "Clean straight sets with strong drop shots.",
        ),
        MatchScoreEntity(
            id = "match:2026-09-21:upcoming",
            date = "2026-09-21",
            timeLabel = "06:30 AM",
            courtLabel = "Court 01",
            matchType = "Doubles",
            teamA = "MURALI & SIDHU",
            teamB = "AYAPPA & HARI",
            isUpcoming = true,
            notes = "Morning court booked — arrive 10 min early for warm-up.",
        ),
    )

    fun september2026Records(): List<CourtRecordEntity> {
        val records = mutableListOf<CourtRecordEntity>()

        SEPTEMBER_2026_ATTENDANCE.forEach { (name, values) ->
            values.forEachIndexed { index, value ->
                if (value > 0) {
                    val day = (index + 1).toString().padStart(2, '0')
                    val date = "2026-09-$day"
                    records.add(
                        CourtRecordEntity(
                            id = CourtRecordEntity.participationId(date, name),
                            date = date,
                            recordType = RecordTypes.PARTICIPATION,
                            name = name,
                            value = value,
                        ),
                    )
                }
            }
        }

        // Restored September 20 participants from website migration
        SEPTEMBER_20_PARTICIPANTS.forEach { name ->
            val date = "2026-09-20"
            records.add(
                CourtRecordEntity(
                    id = CourtRecordEntity.participationId(date, name),
                    date = date,
                    recordType = RecordTypes.PARTICIPATION,
                    name = name,
                    value = 1,
                ),
            )
        }

        // Sep 1–19 court booking expenses (Rs 340/day, sponsored by MURALI)
        for (day in 1..19) {
            val dayStr = day.toString().padStart(2, '0')
            val date = "2026-09-$dayStr"
            records.add(
                CourtRecordEntity(
                    id = CourtRecordEntity.expenseId(date, "MURALI"),
                    date = date,
                    recordType = RecordTypes.EXPENSE,
                    amount = 340.0,
                    sponsor = "MURALI",
                ),
            )
        }

        // Sep 1 shuttle purchase (Rs 5750)
        records.add(
            CourtRecordEntity(
                id = "shuttle:2026-09-01",
                date = "2026-09-01",
                recordType = RecordTypes.SHUTTLE,
                amount = 5750.0,
                sponsor = RecordTypes.ALL_PARTICIPANTS,
            ),
        )

        return records
    }
}
