package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CourtRecordEntity
import com.example.data.model.RecordTypes
import com.example.domain.BadmintonCalculator
import com.example.ui.BadmintonUiState
import com.example.ui.components.CourtDatePickerDialog
import com.example.ui.components.MonthNavigator
import com.example.ui.components.SectionLabel
import com.example.ui.components.SponsorDropdownField
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WhatsAppGreen

@Composable
fun SettleScreen(
    state: BadmintonUiState,
    onShiftMonth: (Int) -> Unit,
    onSaveExpense: (date: String, type: String, amount: String, sponsor: String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onExportExcel: () -> Unit,
    onShareMonthlyWhatsApp: () -> Unit,
    onBuildMonthlyPreview: () -> String,
    modifier: Modifier = Modifier,
) {
    val analysis = state.analysis
    var showZeroBalances by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }

    val combinedSponsorTotals = remember(analysis) {
        val map = linkedMapOf<String, Double>()
        analysis.courtSponsors.forEach { map[it.sponsor] = (map[it.sponsor] ?: 0.0) + it.amount }
        analysis.shuttleSponsors.forEach { map[it.sponsor] = (map[it.sponsor] ?: 0.0) + it.amount }
        map.entries.sortedByDescending { it.value }
    }
    val maxSponsorTotal = combinedSponsorTotals.firstOrNull()?.value ?: 1.0

    val settlementList = remember(analysis.playerStats, showZeroBalances) {
        analysis.playerStats
            .filter { showZeroBalances || it.totalOwed > 0.009 }
            .sortedByDescending { it.totalOwed }
    }

    val isEditable = !state.isReadOnly

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Settle & Export",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                MonthNavigator(
                    month = state.selectedMonth,
                    onPrevious = { onShiftMonth(-1) },
                    onNext = { onShiftMonth(1) },
                )
            }
        }

        item(key = "export_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showPreviewDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("settle_share_whatsapp_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onExportExcel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("settle_export_excel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Export .xls", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item(key = "sponsor_totals") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionLabel(
                        text = "Sponsor Fronted Totals",
                        accentColor = CoralAccent,
                        trailing = {
                            Text(
                                text = BadmintonCalculator.formatRs(analysis.totalCourtExpense + analysis.totalShuttleExpense),
                                style = TabularNumberStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        },
                    )
                    if (combinedSponsorTotals.isEmpty()) {
                        Text(
                            text = "No court or shuttle expenses recorded for ${analysis.monthLabel}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        combinedSponsorTotals.forEach { (sponsor, amount) ->
                            val frac = (amount / maxSponsorTotal).toFloat().coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = sponsor,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = BadmintonCalculator.formatRs(amount),
                                        style = TabularNumberStyle.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (sponsor == RecordTypes.ALL_PARTICIPANTS) CoralAccent
                                    else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "settlements_header") {
            SectionLabel(
                text = "Priority Settlement Plan",
                trailing = {
                    FilterChip(
                        selected = showZeroBalances,
                        onClick = { showZeroBalances = !showZeroBalances },
                        label = { Text("Show zero") },
                    )
                },
            )
        }

        if (settlementList.isEmpty()) {
            item(key = "empty_settlements") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = "Nothing to settle for ${analysis.monthLabel}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(
                items = settlementList,
                key = { "settle_${it.player}" },
            ) { stat ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stat.player,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (stat.settlements.isNotEmpty()) {
                                    stat.settlementSummary
                                } else {
                                    "No pending sponsor allocation"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = BadmintonCalculator.formatRs(stat.totalOwed),
                                style = TabularNumberStyle.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        item(key = "ledger_header") {
            SectionLabel(
                text = "Monthly Expense Ledger",
                accentColor = CoralAccent,
                trailing = if (isEditable) {
                    {
                        TextButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_expense_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Add expense")
                        }
                    }
                } else null,
            )
        }

        if (state.monthExpenses.isEmpty()) {
            item(key = "empty_ledger") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = "No expense entries in ${analysis.monthLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = state.monthExpenses,
                key = { "exp_${it.id}" },
            ) { record ->
                ExpenseLedgerRow(
                    record = record,
                    canDelete = isEditable,
                    onDelete = { onDeleteExpense(record.id) },
                )
            }
        }

        item(key = "spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showAddDialog) {
        AddExpenseDialog(
            initialDate = state.selectedDate,
            players = state.players,
            onSave = { date, type, amount, sponsor ->
                onSaveExpense(date, type, amount, sponsor)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    if (showPreviewDialog) {
        val message = remember(analysis) { onBuildMonthlyPreview() }
        AlertDialog(
            onDismissRequest = { showPreviewDialog = false },
            title = { Text("Monthly WhatsApp Report") },
            text = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = message,
                        style = TabularNumberStyle.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPreviewDialog = false
                        onShareMonthlyWhatsApp()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Send to WhatsApp")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPreviewDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun ExpenseLedgerRow(
    record: CourtRecordEntity,
    canDelete: Boolean,
    onDelete: () -> Unit,
) {
    val isShuttle = record.recordType == RecordTypes.SHUTTLE
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isShuttle) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isShuttle) Icons.Default.SportsTennis else Icons.Default.Stadium,
                    contentDescription = null,
                    tint = if (isShuttle) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isShuttle) "Shuttle purchase" else "Court booking",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${record.date} · ${record.sponsor?.ifBlank { RecordTypes.ALL_PARTICIPANTS } ?: RecordTypes.ALL_PARTICIPANTS}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = BadmintonCalculator.formatRs(record.amount),
                style = TabularNumberStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
            )
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_remove_player),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(
    initialDate: String,
    players: List<String>,
    onSave: (date: String, type: String, amount: String, sponsor: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var date by remember { mutableStateOf(initialDate) }
    var type by remember { mutableStateOf(RecordTypes.EXPENSE) }
    var amount by remember { mutableStateOf("") }
    var sponsor by remember { mutableStateOf(RecordTypes.ALL_PARTICIPANTS) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == RecordTypes.EXPENSE,
                        onClick = { type = RecordTypes.EXPENSE },
                        label = { Text("Court") },
                    )
                    FilterChip(
                        selected = type == RecordTypes.SHUTTLE,
                        onClick = { type = RecordTypes.SHUTTLE },
                        label = { Text("Shuttle") },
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
                SponsorDropdownField(
                    label = "Sponsor",
                    selectedSponsor = sponsor,
                    players = players,
                    enabled = true,
                    onSelect = { sponsor = it },
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    singleLine = true,
                    label = { Text("Amount (Rs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(date, type, amount, sponsor) },
                enabled = amount.toDoubleOrNull()?.let { it > 0.0 } == true,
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
