package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.BadmintonCalculator
import com.example.domain.MonthlyAnalysis
import com.example.domain.PlayerMonthlyStats
import com.example.ui.BadmintonUiState
import com.example.ui.components.CourtGradientStrip
import com.example.ui.components.MetricCard
import com.example.ui.components.MonthNavigator
import com.example.ui.components.PlayerMonogramBadge
import com.example.ui.components.SectionLabel
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.HeatmapEmpty
import com.example.ui.theme.HeatmapEmptyDark
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.LimeDarkInk
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.WhatsAppGreen
import java.util.Locale

private data class HeatmapSelection(
    val player: String,
    val date: String,
    val count: Int,
)

@Composable
fun AnalysisScreen(
    state: BadmintonUiState,
    onShiftMonth: (Int) -> Unit,
    onJumpToDate: (String) -> Unit,
    onExportExcel: () -> Unit,
    onShareMonthlyWhatsApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val analysis = state.analysis
    var selectedCell by remember { mutableStateOf<HeatmapSelection?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Attendance Analysis",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                MonthNavigator(
                    month = state.selectedMonth,
                    onPrevious = {
                        selectedCell = null
                        onShiftMonth(-1)
                    },
                    onNext = {
                        selectedCell = null
                        onShiftMonth(1)
                    },
                    trailing = {
                        IconButton(
                            onClick = onExportExcel,
                            modifier = Modifier.testTag("analysis_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = stringResource(R.string.cd_export_excel),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onShareMonthlyWhatsApp,
                            modifier = Modifier.testTag("analysis_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.cd_share_whatsapp),
                                tint = WhatsAppGreen,
                            )
                        }
                    },
                )
            }
        }

        item(key = "kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricCard(
                        label = "Sessions",
                        value = analysis.sessionCount.toString(),
                        accentColor = TealPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "Marks",
                        value = analysis.totalParticipationMarks.toString(),
                        accentColor = LimeAccent,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "Avg / session",
                        value = String.format(Locale.US, "%.1f", analysis.averagePerSession),
                        accentColor = CoralAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricCard(
                        label = "Court expense",
                        value = BadmintonCalculator.formatRsCompact(analysis.totalCourtExpense),
                        accentColor = TealPrimary,
                        subtitle = if (analysis.unallocatedCourtExpense > 0.0) {
                            "Unalloc: ${BadmintonCalculator.formatRsCompact(analysis.unallocatedCourtExpense)}"
                        } else {
                            "All allocated"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "Shuttle pool",
                        value = BadmintonCalculator.formatRsCompact(analysis.totalShuttleExpense),
                        accentColor = CoralAccent,
                        subtitle = "${analysis.shuttleEligibleCount} players > 5 sessions",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "sponsors") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val courtSponsorLine = if (analysis.courtSponsors.isNotEmpty()) {
                        analysis.courtSponsors.joinToString(", ") {
                            "${it.sponsor} (${BadmintonCalculator.formatRs(it.amount)})"
                        }
                    } else {
                        "None"
                    }
                    val shuttleSponsorLine = if (analysis.shuttleSponsors.isNotEmpty()) {
                        analysis.shuttleSponsors.joinToString(", ") {
                            "${it.sponsor} (${BadmintonCalculator.formatRs(it.amount)})"
                        }
                    } else {
                        "None"
                    }
                    Text(
                        text = "Court sponsors: $courtSponsorLine",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Shuttle sponsors: $shuttleSponsorLine",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "heatmap") {
            ParticipationHeatmapCard(
                analysis = analysis,
                selectedCell = selectedCell,
                onSelectCell = { selectedCell = it },
                onJumpToDate = onJumpToDate,
            )
        }

        item(key = "breakdown_header") {
            SectionLabel(
                text = "Player Breakdown",
                accentColor = TealPrimary,
                trailing = {
                    Text(
                        text = "${analysis.playerStats.size} players",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }

        if (analysis.playerStats.isEmpty()) {
            item(key = "empty_players") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "No players or sessions for ${analysis.monthLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = analysis.playerStats,
                key = { "stat_${it.player}" },
            ) { stat ->
                PlayerBreakdownCard(stat = stat, sessionCount = analysis.sessionCount)
            }
        }

        item(key = "spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ParticipationHeatmapCard(
    analysis: MonthlyAnalysis,
    selectedCell: HeatmapSelection?,
    onSelectCell: (HeatmapSelection) -> Unit,
    onJumpToDate: (String) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val emptyColor = if (isDark) HeatmapEmptyDark else HeatmapEmpty
    val scrollState = rememberScrollState()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            CourtGradientStrip()
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily participation",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tap cell to inspect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Sticky name column + scrollable calendar day grid
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Sticky player labels
                    Column(
                        modifier = Modifier.width(102.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .height(22.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "PLAYER",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        analysis.playerStats.forEach { stat ->
                            Box(
                                modifier = Modifier
                                    .height(22.dp)
                                    .fillMaxWidth()
                                    .padding(end = 6.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = stat.player,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Horizontally scrollable days
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // Day numbers header
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            analysis.monthDates.forEach { date ->
                                Box(
                                    modifier = Modifier.size(width = 22.dp, height = 22.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.takeLast(2),
                                        style = TabularNumberStyle.copy(
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        // Grid rows
                        analysis.playerStats.forEach { stat ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                analysis.monthDates.forEach { date ->
                                    val count = analysis.participationMatrix["$date:${stat.player}"] ?: 0
                                    val isSelected = selectedCell?.player == stat.player && selectedCell.date == date
                                    val cellColor = when {
                                        count > 1 -> LimeAccent
                                        count == 1 -> MaterialTheme.colorScheme.primary
                                        else -> emptyColor
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(cellColor)
                                            .then(
                                                if (isSelected) Modifier.border(
                                                    width = 2.dp,
                                                    color = CoralAccent,
                                                    shape = RoundedCornerShape(5.dp),
                                                ) else Modifier,
                                            )
                                            .clickable {
                                                onSelectCell(HeatmapSelection(stat.player, date, count))
                                            },
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline selected cell detail strip
                if (selectedCell != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${selectedCell.player} · ${selectedCell.date}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when (selectedCell.count) {
                                        0 -> "Not participated"
                                        1 -> "Participated (1 session)"
                                        else -> "Participated (${selectedCell.count} sessions)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onJumpToDate(selectedCell.date) }) {
                                Text("Open day")
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Default.ArrowOutward,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                // Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = MaterialTheme.colorScheme.primary, label = "Participated")
                    LegendDot(color = emptyColor, label = "Absent")
                    LegendDot(color = LimeAccent, label = "Value > 1")
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlayerBreakdownCard(
    stat: PlayerMonthlyStats,
    sessionCount: Int,
) {
    val progress = if (sessionCount > 0) (stat.participationCount.toFloat() / sessionCount).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerMonogramBadge(
                    name = stat.player,
                    active = stat.participationCount > 0,
                    doubleSession = stat.totalUnits > stat.participationCount,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.player,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${stat.participationCount} / $sessionCount sessions · ${stat.attendanceRatePercent}%",
                        style = TabularNumberStyle.copy(
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (stat.shuttleEligible) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = if (stat.shuttleEligible) "Shuttle ✓" else "Exempt",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.2.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (stat.shuttleEligible) LimeDarkInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AmountColumn(label = "Court owed", amount = BadmintonCalculator.formatRs(stat.courtOwed))
                AmountColumn(label = "Shuttle owed", amount = BadmintonCalculator.formatRs(stat.shuttleOwed))
                AmountColumn(
                    label = "Total owed",
                    amount = BadmintonCalculator.formatRs(stat.totalOwed),
                    highlight = true,
                )
            }

            if (stat.settlements.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = "Settle → ${stat.settlementSummary}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AmountColumn(
    label: String,
    amount: String,
    highlight: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = amount,
            style = TabularNumberStyle.copy(
                fontSize = 13.sp,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            ),
        )
    }
}
