package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MatchScoreEntity
import com.example.notifications.CourtNotificationHelper
import com.example.ui.BadmintonUiState
import com.example.ui.components.CourtDatePickerDialog
import com.example.ui.components.CourtGradientStrip
import com.example.ui.components.SectionLabel
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.LimeDarkInk
import com.example.ui.theme.TabularNumberStyle

@Composable
fun ScoresScreen(
    state: BadmintonUiState,
    onSaveMatch: (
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
    ) -> Unit,
    onDeleteMatch: (String) -> Unit,
    onToggleMatchAlerts: (Boolean) -> Unit,
    onToggleBookingAlerts: (Boolean) -> Unit,
    onSendTestMatchAlert: () -> Unit,
    onSendTestBookingAlert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(CourtNotificationHelper.hasNotificationPermission(context))
    }
    var pendingTestAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted) {
            pendingTestAction?.invoke()
        }
        pendingTestAction = null
    }

    fun ensurePermissionThen(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
            pendingTestAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    var editingMatch by remember { mutableStateOf<MatchScoreEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Matches & Scores",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${state.matchScores.size} matches cached offline in Room",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = {
                        editingMatch = null
                        showAddDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_match_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Log")
                }
            }
        }

        item(key = "fcm_card") {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = CoralAccent,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Push Alerts (FCM)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (state.isFirebaseConfigured) {
                                        "Firebase Cloud Messaging connected"
                                    } else {
                                        "Ready for google-services.json from Firebase Console"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (!state.isFirebaseConfigured) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = "Add your google-services.json from the Firebase Console to enable live remote FCM delivery. Local alerts and topic preferences work now.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                        }

                        AlertToggleRow(
                            title = "Upcoming matches",
                            subtitle = "Topic: upcoming_matches",
                            checked = state.notificationSettings.matchesEnabled,
                            onCheckedChange = { enabled ->
                                ensurePermissionThen { onToggleMatchAlerts(enabled) }
                            },
                        )

                        AlertToggleRow(
                            title = "Court bookings",
                            subtitle = "Topic: court_bookings",
                            checked = state.notificationSettings.bookingsEnabled,
                            onCheckedChange = { enabled ->
                                ensurePermissionThen { onToggleBookingAlerts(enabled) }
                            },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { ensurePermissionThen(onSendTestMatchAlert) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_match_alert_button"),
                            ) {
                                Text("Test Match", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { ensurePermissionThen(onSendTestBookingAlert) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_booking_alert_button"),
                            ) {
                                Text("Test Booking", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (state.notificationSettings.fcmToken.isNotBlank()) {
                            Text(
                                text = "FCM Token: ${state.notificationSettings.fcmToken.take(24)}...",
                                style = TabularNumberStyle.copy(
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item(key = "upcoming_header") {
            SectionLabel(
                text = "Upcoming Matches",
                accentColor = CoralAccent,
                trailing = {
                    Text(
                        text = "${state.upcomingMatches.size} scheduled",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }

        if (state.upcomingMatches.isEmpty()) {
            item(key = "empty_upcoming") {
                EmptyMatchCard(message = "No upcoming matches scheduled yet.")
            }
        } else {
            items(state.upcomingMatches, key = { "up_${it.id}" }) { match ->
                MatchScoreCard(
                    match = match,
                    onClick = {
                        editingMatch = match
                        showAddDialog = true
                    },
                    onDelete = { onDeleteMatch(match.id) },
                )
            }
        }

        item(key = "scores_header") {
            SectionLabel(
                text = "Saved Match Scores",
                trailing = {
                    Text(
                        text = "${state.completedMatches.size} saved",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }

        if (state.completedMatches.isEmpty()) {
            item(key = "empty_scores") {
                EmptyMatchCard(message = "Tap Log to save badminton match scores offline.")
            }
        } else {
            items(state.completedMatches, key = { "done_${it.id}" }) { match ->
                MatchScoreCard(
                    match = match,
                    onClick = {
                        editingMatch = match
                        showAddDialog = true
                    },
                    onDelete = { onDeleteMatch(match.id) },
                )
            }
        }

        item(key = "spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showAddDialog) {
        MatchEditorDialog(
            initialDate = state.selectedDate,
            existing = editingMatch,
            onSave = { date, time, court, type, teamA, teamB, s1, s2, s3, winner, upcoming, notes ->
                onSaveMatch(
                    editingMatch?.id,
                    date,
                    time,
                    court,
                    type,
                    teamA,
                    teamB,
                    s1,
                    s2,
                    s3,
                    winner,
                    upcoming,
                    notes,
                )
                showAddDialog = false
                editingMatch = null
            },
            onDismiss = {
                showAddDialog = false
                editingMatch = null
            },
        )
    }
}

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = TabularNumberStyle.copy(
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun MatchScoreCard(
    match: MatchScoreEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val sets = listOf(match.set1Score, match.set2Score, match.set3Score).filter { it.isNotBlank() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (match.isUpcoming) CoralAccent.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (match.isUpcoming) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (match.isUpcoming) Icons.Default.Schedule
                                else Icons.Default.Scoreboard,
                                contentDescription = null,
                                tint = if (match.isUpcoming) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (match.isUpcoming) "UPCOMING" else match.matchType.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (match.isUpcoming) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Text(
                        text = "${match.date} · ${match.timeLabel}",
                        style = TabularNumberStyle.copy(
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete match",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${match.teamA}  vs  ${match.teamB}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = match.courtLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (sets.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sets.forEachIndexed { idx, score ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "S${idx + 1} $score",
                                style = TabularNumberStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (match.winner.isNotBlank() && !match.isUpcoming) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LimeAccent.copy(alpha = 0.75f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = LimeDarkInk,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Winner: ${match.winner}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = LimeDarkInk,
                        )
                    }
                }
            }

            if (match.notes.isNotBlank()) {
                Text(
                    text = match.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyMatchCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(
            modifier = Modifier.padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MatchEditorDialog(
    initialDate: String,
    existing: MatchScoreEntity?,
    onSave: (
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
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var date by remember { mutableStateOf(existing?.date ?: initialDate) }
    var timeLabel by remember { mutableStateOf(existing?.timeLabel ?: "06:30 AM") }
    var courtLabel by remember { mutableStateOf(existing?.courtLabel ?: "Court 01") }
    var matchType by remember { mutableStateOf(existing?.matchType ?: "Doubles") }
    var isUpcoming by remember { mutableStateOf(existing?.isUpcoming ?: false) }
    var teamA by remember { mutableStateOf(existing?.teamA.orEmpty()) }
    var teamB by remember { mutableStateOf(existing?.teamB.orEmpty()) }
    var set1 by remember { mutableStateOf(existing?.set1Score.orEmpty()) }
    var set2 by remember { mutableStateOf(existing?.set2Score.orEmpty()) }
    var set3 by remember { mutableStateOf(existing?.set3Score.orEmpty()) }
    var winner by remember { mutableStateOf(existing?.winner.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log Match / Booking" else "Edit Match") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isUpcoming,
                        onClick = { isUpcoming = false },
                        label = { Text("Score") },
                    )
                    FilterChip(
                        selected = isUpcoming,
                        onClick = { isUpcoming = true },
                        label = { Text("Upcoming") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = matchType == "Doubles",
                        onClick = { matchType = "Doubles" },
                        label = { Text("Doubles") },
                    )
                    FilterChip(
                        selected = matchType == "Singles",
                        onClick = { matchType = "Singles" },
                        label = { Text("Singles") },
                    )
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(date)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeLabel,
                        onValueChange = { timeLabel = it },
                        singleLine = true,
                        label = { Text("Time") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = courtLabel,
                        onValueChange = { courtLabel = it },
                        singleLine = true,
                        label = { Text("Court") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = teamA,
                    onValueChange = { teamA = it },
                    singleLine = true,
                    label = { Text(if (matchType == "Singles") "Player 1" else "Team A") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = teamB,
                    onValueChange = { teamB = it },
                    singleLine = true,
                    label = { Text(if (matchType == "Singles") "Player 2" else "Team B") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isUpcoming) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = set1,
                            onValueChange = { set1 = it },
                            singleLine = true,
                            label = { Text("Set 1") },
                            placeholder = { Text("21-17") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = set2,
                            onValueChange = { set2 = it },
                            singleLine = true,
                            label = { Text("Set 2") },
                            placeholder = { Text("18-21") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = set3,
                            onValueChange = { set3 = it },
                            singleLine = true,
                            label = { Text("Set 3") },
                            placeholder = { Text("21-15") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = winner,
                        onValueChange = { winner = it },
                        singleLine = true,
                        label = { Text("Winner") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    maxLines = 2,
                    label = { Text("Notes") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(date, timeLabel, courtLabel, matchType, teamA, teamB, set1, set2, set3, winner, isUpcoming, notes)
                },
                enabled = teamA.isNotBlank() && teamB.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )

    if (showDatePicker) {
        CourtDatePickerDialog(
            initialDateIso = date,
            onDateSelected = { date = it },
            onDismiss = { showDatePicker = false },
        )
    }
}
