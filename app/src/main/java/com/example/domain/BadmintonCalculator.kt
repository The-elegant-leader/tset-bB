package com.example.domain

import com.example.data.model.CourtRecordEntity
import com.example.data.model.RecordTypes
import java.util.Calendar
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

data class SponsorTotal(
    val sponsor: String,
    val amount: Double,
)

data class PlayerMonthlyStats(
    val player: String,
    val participationCount: Int,
    val totalUnits: Int,
    val attendanceRatePercent: Int,
    val courtOwed: Double,
    val shuttleOwed: Double,
    val shuttleEligible: Boolean,
    val totalOwed: Double,
    val settlements: List<SponsorTotal>,
    val settlementSummary: String,
)

data class MonthlyAnalysis(
    val month: String,
    val monthLabel: String,
    val sessionDates: List<String>,
    val sessionCount: Int,
    val totalParticipationMarks: Int,
    val averagePerSession: Double,
    val totalCourtExpense: Double,
    val unallocatedCourtExpense: Double,
    val totalShuttleExpense: Double,
    val shuttleEligibleCount: Int,
    val courtSponsors: List<SponsorTotal>,
    val shuttleSponsors: List<SponsorTotal>,
    val playerStats: List<PlayerMonthlyStats>,
    val monthDates: List<String>,
    val participationMatrix: Map<String, Int>,
)

object DateHelper {
    private val MONTH_NAMES = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    private val SHORT_MONTH_NAMES = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
    private val SHORT_WEEKDAYS = arrayOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun currentMonth(): String = todayIso().take(7)

    fun formatIso(year: Int, month1Based: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)

    fun parseDate(iso: String): Triple<Int, Int, Int>? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Triple(y, m, d)
    }

    fun parseMonth(month: String): Pair<Int, Int>? {
        val parts = month.split("-")
        if (parts.size < 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return y to m
    }

    fun shiftDay(iso: String, deltaDays: Int): String {
        val parsed = parseDate(iso) ?: return iso
        val cal = Calendar.getInstance().apply {
            clear()
            set(parsed.first, parsed.second - 1, parsed.third)
            add(Calendar.DAY_OF_MONTH, deltaDays)
        }
        return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun shiftMonth(month: String, deltaMonths: Int): String {
        val parsed = parseMonth(month) ?: return month
        val cal = Calendar.getInstance().apply {
            clear()
            set(parsed.first, parsed.second - 1, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(month: String): Int {
        val parsed = parseMonth(month) ?: return 30
        val cal = Calendar.getInstance().apply {
            clear()
            set(parsed.first, parsed.second - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun monthDates(month: String): List<String> {
        val count = daysInMonth(month)
        return (1..count).map { day -> "$month-${day.toString().padStart(2, '0')}" }
    }

    fun formatMonthLabel(month: String): String {
        val parsed = parseMonth(month) ?: return month
        val name = MONTH_NAMES.getOrElse(parsed.second - 1) { "" }
        return "$name ${parsed.first}"
    }

    fun formatShortMonthLabel(month: String): String {
        val parsed = parseMonth(month) ?: return month
        val name = SHORT_MONTH_NAMES.getOrElse(parsed.second - 1) { "" }
        return "$name ${parsed.first}"
    }

    fun formatFriendlyDate(iso: String): String {
        val parsed = parseDate(iso) ?: return iso
        val cal = Calendar.getInstance().apply {
            clear()
            set(parsed.first, parsed.second - 1, parsed.third)
        }
        val weekday = SHORT_WEEKDAYS.getOrElse(cal.get(Calendar.DAY_OF_WEEK)) { "" }
        val shortMonth = SHORT_MONTH_NAMES.getOrElse(parsed.second - 1) { "" }
        return "$weekday, ${parsed.third} $shortMonth ${parsed.first}"
    }

    fun toMillisUtc(iso: String): Long {
        val parsed = parseDate(iso) ?: return System.currentTimeMillis()
        return Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(parsed.first, parsed.second - 1, parsed.third)
        }.timeInMillis
    }

    fun fromMillisUtc(millis: Long): String {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }
}

object BadmintonCalculator {
    fun formatRs(amount: Double): String = String.format(Locale.US, "Rs %.2f", amount)

    fun formatRsCompact(amount: Double): String =
        if (amount % 1.0 == 0.0) String.format(Locale.US, "Rs %.0f", amount)
        else String.format(Locale.US, "Rs %.2f", amount)

    fun calculateMonthlyAnalysis(
        players: List<String>,
        allRecords: List<CourtRecordEntity>,
        month: String,
    ): MonthlyAnalysis {
        val monthRecords = if (month.isNotBlank()) {
            allRecords.filter { it.date.startsWith(month) }
        } else {
            allRecords
        }
        val marks = monthRecords.filter { it.isParticipation }
        val sessionDates = marks.map { it.date }.toSet().toList().sorted()
        val sessionTotal = sessionDates.size

        // Count participation marks per player (matches website: marks.forEach(m => counts[m.name]++))
        val counts = LinkedHashMap<String, Int>()
        val unitTotals = LinkedHashMap<String, Int>()
        val allPlayerNames = LinkedHashSet(players)
        marks.mapNotNull { it.name }.forEach { allPlayerNames.add(it) }
        allPlayerNames.forEach {
            counts[it] = 0
            unitTotals[it] = 0
        }
        marks.forEach { mark ->
            val name = mark.name ?: return@forEach
            counts[name] = (counts[name] ?: 0) + 1
            unitTotals[name] = (unitTotals[name] ?: 0) + maxOf(1, mark.value)
        }

        // Court expense shares
        val courtShares = LinkedHashMap<String, Double>()
        allPlayerNames.forEach { courtShares[it] = 0.0 }
        var totalCourtExpense = 0.0
        var unallocated = 0.0
        monthRecords.filter { it.recordType == RecordTypes.EXPENSE }.forEach { expense ->
            val participants = marks
                .filter { it.date == expense.date }
                .mapNotNull { it.name }
                .toSet()
            totalCourtExpense += expense.amount
            val directPerson = expense.person
            if (!directPerson.isNullOrBlank()) {
                courtShares[directPerson] = (courtShares[directPerson] ?: 0.0) + expense.amount
            } else if (participants.isNotEmpty()) {
                val perHead = expense.amount / participants.size
                participants.forEach { name ->
                    courtShares[name] = (courtShares[name] ?: 0.0) + perHead
                }
            } else {
                unallocated += expense.amount
            }
        }

        // Shuttle purchase shares (strictly participation > 5 in month)
        val totalShuttleExpense = monthRecords
            .filter { it.recordType == RecordTypes.SHUTTLE }
            .sumOf { it.amount }
        val eligibleForShuttle = allPlayerNames.filter { (counts[it] ?: 0) > 5 }.toSet()
        val shuttleShares = LinkedHashMap<String, Double>()
        allPlayerNames.forEach { name ->
            shuttleShares[name] = if (name in eligibleForShuttle && eligibleForShuttle.isNotEmpty()) {
                totalShuttleExpense / eligibleForShuttle.size
            } else {
                0.0
            }
        }

        // Sponsor totals
        val courtSponsorTotals = computeSponsorTotals(monthRecords, RecordTypes.EXPENSE)
        val shuttleSponsorTotals = computeSponsorTotals(monthRecords, RecordTypes.SHUTTLE)

        // Priority settlements (largest combined sponsor balance settled first)
        val combinedSponsorRemaining = LinkedHashMap<String, Double>()
        monthRecords
            .filter { (it.recordType == RecordTypes.EXPENSE || it.recordType == RecordTypes.SHUTTLE) && it.amount > 0.0 }
            .forEach { rec ->
                val sponsor = rec.sponsor?.takeIf { it.isNotBlank() } ?: RecordTypes.ALL_PARTICIPANTS
                combinedSponsorRemaining[sponsor] = (combinedSponsorRemaining[sponsor] ?: 0.0) + rec.amount
            }
        val sortedRemaining = combinedSponsorRemaining.entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }
            .toMutableMap()

        val playerStats = allPlayerNames.map { name ->
            val court = courtShares[name] ?: 0.0
            val shuttle = shuttleShares[name] ?: 0.0
            var owed = court + shuttle
            val allocations = mutableListOf<SponsorTotal>()
            for ((sponsor, available) in sortedRemaining.entries.toList()) {
                if (owed <= 0.0001 || available <= 0.0001) continue
                val take = min(owed, available)
                sortedRemaining[sponsor] = available - take
                owed -= take
                allocations.add(SponsorTotal(sponsor, take))
            }
            val count = counts[name] ?: 0
            val rate = if (sessionTotal > 0) ((count.toDouble() / sessionTotal) * 100.0).roundToInt() else 0
            val summary = if (allocations.isNotEmpty()) {
                allocations.joinToString(", ") { "${it.sponsor}: ${formatRs(it.amount)}" }
            } else {
                "None"
            }
            PlayerMonthlyStats(
                player = name,
                participationCount = count,
                totalUnits = unitTotals[name] ?: 0,
                attendanceRatePercent = rate,
                courtOwed = court,
                shuttleOwed = shuttle,
                shuttleEligible = name in eligibleForShuttle,
                totalOwed = court + shuttle,
                settlements = allocations,
                settlementSummary = summary,
            )
        }

        val matrix = HashMap<String, Int>()
        marks.forEach { mark ->
            val name = mark.name ?: return@forEach
            matrix["${mark.date}:$name"] = maxOf(1, mark.value)
        }

        val avg = if (sessionTotal > 0) marks.size.toDouble() / sessionTotal else 0.0

        return MonthlyAnalysis(
            month = month,
            monthLabel = DateHelper.formatMonthLabel(month),
            sessionDates = sessionDates,
            sessionCount = sessionTotal,
            totalParticipationMarks = marks.size,
            averagePerSession = avg,
            totalCourtExpense = totalCourtExpense,
            unallocatedCourtExpense = unallocated,
            totalShuttleExpense = totalShuttleExpense,
            shuttleEligibleCount = eligibleForShuttle.size,
            courtSponsors = courtSponsorTotals,
            shuttleSponsors = shuttleSponsorTotals,
            playerStats = playerStats,
            monthDates = DateHelper.monthDates(month),
            participationMatrix = matrix,
        )
    }

    private fun computeSponsorTotals(
        records: List<CourtRecordEntity>,
        recordType: String,
    ): List<SponsorTotal> {
        val map = LinkedHashMap<String, Double>()
        records
            .filter { it.recordType == recordType && it.amount > 0.0 }
            .forEach { rec ->
                val sponsor = rec.sponsor?.takeIf { it.isNotBlank() } ?: RecordTypes.ALL_PARTICIPANTS
                map[sponsor] = (map[sponsor] ?: 0.0) + rec.amount
            }
        return map.entries.map { SponsorTotal(it.key, it.value) }
    }

    fun buildDailyWhatsAppMessage(
        date: String,
        dayRecords: List<CourtRecordEntity>,
    ): String {
        val participants = dayRecords.filter { it.isParticipation }.mapNotNull { it.name }.sorted()
        val courtExpenses = dayRecords.filter { it.recordType == RecordTypes.EXPENSE }
        val sponsorTotals = LinkedHashMap<String, Double>()
        courtExpenses.forEach { rec ->
            val sponsor = rec.sponsor?.takeIf { it.isNotBlank() } ?: RecordTypes.ALL_PARTICIPANTS
            sponsorTotals[sponsor] = (sponsorTotals[sponsor] ?: 0.0) + rec.amount
        }
        val attendanceText = if (participants.isNotEmpty()) {
            val lines = participants.mapIndexed { idx, name -> "${idx + 1}. $name" }.joinToString("\n")
            "Badminton participation for $date:\n$lines"
        } else {
            "No participants recorded for badminton on $date."
        }
        val sponsorText = if (sponsorTotals.isNotEmpty()) {
            "Court sponsor(s): " + sponsorTotals.entries.joinToString(", ") {
                "${it.key} (${formatRs(it.value)})"
            }
        } else {
            "Court sponsor(s): None"
        }
        return "$attendanceText\n\n$sponsorText"
    }

    fun buildMonthlyWhatsAppMessage(analysis: MonthlyAnalysis): String {
        val header = "Player          Attn Rate   Court    Shuttle  Total"
        val divider = "---------------  ---- -----  -------  -------  -------"
        val attendanceLines = analysis.playerStats.map { stat ->
            val label = stat.player.padEnd(15).take(15)
            val attn = stat.participationCount.toString().padStart(4)
            val rate = "${stat.attendanceRatePercent}%".padStart(5)
            val court = String.format(Locale.US, "%7.2f", stat.courtOwed)
            val shuttle = String.format(Locale.US, "%7.2f", stat.shuttleOwed)
            val total = String.format(Locale.US, "%7.2f", stat.totalOwed)
            "$label $attn $rate  $court  $shuttle  $total"
        }
        val settlementLines = analysis.playerStats.map { stat ->
            val label = stat.player.padEnd(15).take(15)
            "$label ${stat.settlementSummary}"
        }
        val courtSponsorsText = if (analysis.courtSponsors.isNotEmpty()) {
            analysis.courtSponsors.joinToString(", ") { "${it.sponsor} (${formatRs(it.amount)})" }
        } else {
            "None"
        }
        val shuttleSponsorsText = if (analysis.shuttleSponsors.isNotEmpty()) {
            analysis.shuttleSponsors.joinToString(", ") { "${it.sponsor} (${formatRs(it.amount)})" }
        } else {
            "None"
        }
        return buildString {
            appendLine("Badminton attendance analysis - ${analysis.monthLabel}")
            appendLine("Sessions: ${analysis.sessionCount}")
            appendLine("Total participation: ${analysis.totalParticipationMarks}")
            appendLine("Average participation per session: ${String.format(Locale.US, "%.1f", analysis.averagePerSession)}")
            appendLine("Court expense: ${formatRs(analysis.totalCourtExpense)}")
            appendLine("Shuttle purchase: ${formatRs(analysis.totalShuttleExpense)}")
            appendLine("Court sponsors: $courtSponsorsText")
            appendLine("Shuttle sponsors: $shuttleSponsorsText")
            appendLine()
            appendLine("Attendance and amounts (Rs):")
            appendLine("```")
            appendLine(header)
            appendLine(divider)
            attendanceLines.forEach(::appendLine)
            appendLine("```")
            appendLine("Sponsor settlement allocation:")
            appendLine("```")
            appendLine("Player          Settle to sponsor(s)")
            appendLine("--------------- ----------------------")
            settlementLines.forEach(::appendLine)
            append("```")
        }
    }

    private fun escapeHtml(value: String): String =
        value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun buildMonthlyExcelHtml(
        month: String,
        players: List<String>,
        allRecords: List<CourtRecordEntity>,
        analysis: MonthlyAnalysis,
    ): String {
        val monthRecords = allRecords.filter { it.date.startsWith(month) }
        val marksByDate = linkedMapOf<String, MutableSet<String>>()
        monthRecords.forEach { rec ->
            val set = marksByDate.getOrPut(rec.date) { linkedSetOf() }
            if (rec.isParticipation && !rec.name.isNullOrBlank()) {
                set.add(rec.name)
            }
        }
        val sortedDates = marksByDate.keys.sorted()
        val headerCols = players.joinToString("") { "<th>${escapeHtml(it)}</th>" }
        val dailyRows = sortedDates.joinToString("") { date ->
            val present = marksByDate[date].orEmpty()
            val playerCells = players.joinToString("") { name ->
                "<td>${if (name in present) "Available" else "Not available"}</td>"
            }
            val expenseRec = monthRecords.firstOrNull { it.date == date && it.recordType == RecordTypes.EXPENSE }
            val expenseStr = expenseRec?.amount?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
            val shareStr = if (present.isNotEmpty() && expenseRec != null) {
                String.format(Locale.US, "%.2f", expenseRec.amount / present.size)
            } else {
                ""
            }
            val shuttleRecs = monthRecords.filter { it.date == date && it.recordType == RecordTypes.SHUTTLE }
            val shuttleTotal = shuttleRecs.sumOf { it.amount }
            val shuttleStr = if (shuttleTotal > 0.0) String.format(Locale.US, "%.2f", shuttleTotal) else ""
            val shuttleSponsors = shuttleRecs.mapNotNull { it.sponsor }.filter { it.isNotBlank() }.joinToString(", ")
            val courtSponsor = expenseRec?.sponsor.orEmpty()
            "<tr><td>$date</td>$playerCells<td>${present.size}</td><td>${escapeHtml(expenseStr)}</td><td>$shareStr</td><td>${escapeHtml(shuttleStr)}</td><td>${escapeHtml(shuttleSponsors)}</td><td>${escapeHtml(courtSponsor)}</td></tr>"
        }

        val summaryRows = analysis.playerStats.joinToString("") { stat ->
            "<tr><td>${escapeHtml(stat.player)}</td><td>${stat.participationCount}</td><td>${formatRs(stat.courtOwed)}</td><td>${formatRs(stat.shuttleOwed)}</td><td>${formatRs(stat.totalOwed)}</td><td>${escapeHtml(stat.settlementSummary)}</td></tr>"
        }

        return """
            <html><head><meta charset="UTF-8"></head><body>
            <h2>Badminton Attendance - ${escapeHtml(month)}</h2>
            <table border="1">
            <tr><th>Date</th>$headerCols<th>Total participants</th><th>Court booking expense (Rs)</th><th>Share per participant (Rs)</th><th>Shuttle purchase (Rs)</th><th>Shuttle sponsor</th><th>Court sponsor</th></tr>
            $dailyRows
            </table>
            <h3>Overall amounts by person</h3>
            <table border="1">
            <tr><th>Player</th><th>Participation in ${escapeHtml(month)}</th><th>Court amount owed (Rs)</th><th>Shuttle amount owed (Rs), participation &gt; 5</th><th>Total amount owed (Rs)</th><th>Settle to sponsor(s)</th></tr>
            $summaryRows
            </table>
            </body></html>
        """.trimIndent()
    }
}
