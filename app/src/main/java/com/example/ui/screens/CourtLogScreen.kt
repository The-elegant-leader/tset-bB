package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RecordTypes
import com.example.domain.BadmintonCalculator
import com.example.domain.DateHelper
import com.example.ui.BadmintonUiState
import com.example.ui.components.CourtDatePickerDialog
import com.example.ui.components.CourtHeroBanner
import com.example.ui.components.PlayerMonogramBadge
import com.example.ui.components.SectionLabel
import com.example.ui.components.SelectablePillButton
import com.example.ui.components.SponsorDropdownField
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.LimeDarkInk
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WhatsAppGreen

@Composable
fun CourtLogScreen(
    state: BadmintonUiState,
    onSelectDate: (String) -> Unit,
    onShiftDate: (Int) -> Unit,
    onJumpToToday: () -> Unit,
    onSearchChange: (String) -> Unit,
    onTogglePlayer: (String) -> Unit,
    onSetPlayerSessions: (String, Int) -> Unit,
    onSaveCourtExpense: (String, String) -> Unit,
    onSaveShuttleExpense: (String, String) -> Unit,
    onClearDate: () -> Unit,
    onShareDailyWhatsApp: () -> Unit,
    onOpenClub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showExpenses by remember { mutableStateOf(true) }

    val existingCourt = state.dayCourtExpenses.firstOrNull()
    val existingShuttle = state.dayShuttleExpenses.firstOrNull()

    var courtSponsor by remember { mutableStateOf(RecordTypes.ALL_PARTICIPANTS) }
    var courtAmount by remember { mutableStateOf("") }
    var shuttleSponsor by remember { mutableStateOf(RecordTypes.ALL_PARTICIPANTS) }
    var shuttleAmount by remember { mutableStateOf("") }

    LaunchedEffect(state.selectedDate, existingCourt?.id, existingCourt?.amount, existingCourt?.sponsor) {
        courtSponsor = existingCourt?.sponsor?.ifBlank { RecordTypes.ALL_PARTICIPANTS }
            ?: RecordTypes.ALL_PARTICIPANTS
        courtAmount = existingCourt?.amount?.let { formatEditableAmount(it) }.orEmpty()
    }
    LaunchedEffect(state.selectedDate, existingShuttle?.id, existingShuttle?.amount, existingShuttle?.sponsor) {
        shuttleSponsor = existingShuttle?.sponsor?.ifBlank { RecordTypes.ALL_PARTICIPANTS }
            ?: RecordTypes.ALL_PARTICIPANTS
        shuttleAmount = existingShuttle?.amount?.let { formatEditableAmount(it) }.orEmpty()
    }

    val presentCount = state.dayParticipationMap.size
    val totalCourtForDay = state.dayCourtExpenses.sumOf { it.amount }
    val perHeadToday = if (presentCount > 0 && totalCourtForDay > 0.0) {
        totalCourtForDay / presentCount
    } else {
        0.0
    }
    val isEditable = !state.isReadOnly

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            CourtHeroBanner(
                monthLabel = DateHelper.formatMonthLabel(state.selectedMonth),
                cloudSession = state.cloudSession,
                badgeText = "$presentCount of ${state.players.size} on court",
            )
        }

        item(key = "date_bar") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-1) },
                            modifier = Modifier.testTag("prev_day_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_prev_day),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true }
                                .testTag("date_picker_trigger"),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = stringResource(R.string.cd_pick_date),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = DateHelper.formatFriendlyDate(state.selectedDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = state.selectedDate,
                                        style = TabularNumberStyle.copy(
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onShiftDate(1) },
                            modifier = Modifier.testTag("next_day_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_day),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectablePillButton(
                            text = "Today",
                            onClick = onJumpToToday,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = MaterialTheme.colorScheme.outline,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Today,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("today_button"),
                        )
                        SelectablePillButton(
                            text = "WhatsApp",
                            onClick = onShareDailyWhatsApp,
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White,
                            borderColor = WhatsAppGreen,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = stringResource(R.string.cd_share_whatsapp),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_daily_whatsapp_button"),
                        )
                        if (isEditable) {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showClearConfirm = true }
                                    .testTag("clear_date_button"),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = stringResource(R.string.cd_clear_date),
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "live_summary") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$presentCount of ${state.players.size} players checked in",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (totalCourtForDay > 0.0) {
                                "Court ${BadmintonCalculator.formatRs(totalCourtForDay)} · ${existingCourt?.sponsor ?: RecordTypes.ALL_PARTICIPANTS}"
                            } else {
                                "No court expense recorded for this day"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (perHeadToday > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text(
                                    text = BadmintonCalculator.formatRsCompact(perHeadToday),
                                    style = TabularNumberStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                                Text(
                                    text = "per player",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "shared_costs") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showExpenses = !showExpenses }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = null,
                                tint = CoralAccent,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "Shared Costs",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Icon(
                            imageVector = if (showExpenses) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showExpenses) "Collapse expenses" else "Expand expenses",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(
                        visible = showExpenses,
                        enter = expandVertically(spring()),
                        exit = shrinkVertically(spring()),
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Court booking expense row
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Court booking sponsor & fee",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                SponsorDropdownField(
                                    label = "Court sponsor",
                                    selectedSponsor = courtSponsor,
                                    players = state.players,
                                    enabled = isEditable,
                                    onSelect = { courtSponsor = it },
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = courtAmount,
                                        onValueChange = { courtAmount = it },
                                        enabled = isEditable,
                                        singleLine = true,
                                        label = { Text("Amount (Rs)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("court_expense_input"),
                                    )
                                    Button(
                                        onClick = { onSaveCourtExpense(courtAmount, courtSponsor) },
                                        enabled = isEditable,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("save_court_expense_button"),
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outline),
                            )

                            // Shuttle purchase row
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Shuttle purchase (split among >5 sessions)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CoralAccent,
                                )
                                SponsorDropdownField(
                                    label = "Shuttle sponsor",
                                    selectedSponsor = shuttleSponsor,
                                    players = state.players,
                                    enabled = isEditable,
                                    onSelect = { shuttleSponsor = it },
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = shuttleAmount,
                                        onValueChange = { shuttleAmount = it },
                                        enabled = isEditable,
                                        singleLine = true,
                                        label = { Text("Shuttle (Rs)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("shuttle_expense_input"),
                                    )
                                    Button(
                                        onClick = { onSaveShuttleExpense(shuttleAmount, shuttleSponsor) },
                                        enabled = isEditable,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CoralAccent,
                                            contentColor = Color.White,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("save_shuttle_expense_button"),
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "roster_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(
                    text = "Players on Court",
                    trailing = {
                        Text(
                            text = "Tap to toggle · +/- for 2×",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                OutlinedTextField(
                    value = state.playerSearchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    placeholder = { Text("Search players...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search_player),
                        )
                    },
                    trailingIcon = {
                        if (state.playerSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_search_input"),
                )
            }
        }

        if (state.players.isEmpty()) {
            item(key = "empty_court_roster") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "No players in your club yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Add your players in the Club tab or sign in there to sync an existing list.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenClub,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_state_add_players_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Add Players")
                        }
                    }
                }
            }
        }

        items(
            items = state.filteredPlayers,
            key = { name -> "player_$name" },
        ) { name ->
            val sessionCount = state.dayParticipationMap[name] ?: 0
            val isChecked = sessionCount > 0
            val isDouble = sessionCount > 1

            PlayerAttendanceCard(
                name = name,
                sessionCount = sessionCount,
                enabled = isEditable,
                onToggle = { onTogglePlayer(name) },
                onDecrement = { onSetPlayerSessions(name, sessionCount - 1) },
                onIncrement = { onSetPlayerSessions(name, sessionCount + 1) },
                isChecked = isChecked,
                isDouble = isDouble,
            )
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        CourtDatePickerDialog(
            initialDateIso = state.selectedDate,
            onDateSelected = onSelectDate,
            onDismiss = { showDatePicker = false },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear ${state.selectedDate}?") },
            text = {
                Text("This removes all attendance marks, court booking expenses, and shuttle purchases logged for ${state.selectedDate}.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearDate()
                    },
                ) {
                    Text("Clear day", color = CoralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PlayerAttendanceCard(
    name: String,
    sessionCount: Int,
    isChecked: Boolean,
    isDouble: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isDouble -> MaterialTheme.colorScheme.secondaryContainer
            isChecked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "player_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isDouble -> LimeAccent
            isChecked -> MaterialTheme.colorScheme.outlineVariant
            else -> MaterialTheme.colorScheme.outline
        },
        label = "player_border",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .testTag("player_card_${name.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerMonogramBadge(
                name = name,
                active = isChecked,
                doubleSession = isDouble,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        isDouble -> "$sessionCount sessions logged"
                        isChecked -> "On court"
                        else -> "Not marked"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isDouble -> LimeDarkInk.copy(alpha = 0.78f)
                        isChecked -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            if (isChecked && enabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrement) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = stringResource(R.string.cd_decrement_sessions),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDouble) LimeAccent else MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            text = "${sessionCount}×",
                            style = TabularNumberStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (isDouble) LimeDarkInk else MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = onIncrement) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.cd_increment_sessions),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (isChecked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChecked) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Present",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatEditableAmount(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale.US, "%.2f", value)
