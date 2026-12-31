package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.RecordTypes
import com.example.notifications.CourtNotificationHelper
import com.example.ui.AppTab
import com.example.ui.BadmintonViewModel
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.ClubScreen
import com.example.ui.screens.CourtLogScreen
import com.example.ui.screens.ScoresScreen
import com.example.ui.screens.SettleScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.theme.BackgroundMint
import com.example.ui.theme.BackgroundWarm
import com.example.ui.theme.BadmintonLogTheme
import com.example.util.ShareHelper

class MainActivity : ComponentActivity() {
    private val pendingTabState = mutableStateOf<AppTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CourtNotificationHelper.ensureChannels(this)
        handleNotificationIntent(intent)
        setContent {
            BadmintonLogTheme {
                BadmintonLogApp(
                    requestedTab = pendingTabState.value,
                    onConsumeRequestedTab = { pendingTabState.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val target = intent?.getStringExtra(CourtNotificationHelper.EXTRA_TARGET_TAB) ?: return
        pendingTabState.value = when (target) {
            CourtNotificationHelper.TAB_SCORES -> AppTab.SCORES
            CourtNotificationHelper.TAB_COURT -> AppTab.COURT
            else -> null
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(AppTab.COURT, Icons.Filled.SportsTennis, Icons.Outlined.SportsTennis),
    NavDestination(AppTab.SCORES, Icons.Filled.Scoreboard, Icons.Outlined.Scoreboard),
    NavDestination(AppTab.ANALYSIS, Icons.Filled.GridView, Icons.Outlined.GridView),
    NavDestination(AppTab.SETTLE, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavDestination(AppTab.CLUB, Icons.Filled.Group, Icons.Outlined.Group),
)

@Composable
fun BadmintonLogApp(
    requestedTab: AppTab? = null,
    onConsumeRequestedTab: () -> Unit = {},
    viewModel: BadmintonViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.COURT) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            viewModel.attemptAutoGoogleSignIn(context)
        }
    }

    BackHandler(enabled = currentTab != AppTab.COURT) {
        currentTab = AppTab.COURT
    }

    val backgroundBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            BackgroundMint.copy(alpha = 0.25f),
            BackgroundWarm.copy(alpha = 0.22f),
        ),
    )

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush),
        )
        return
    }

    if (state.requiresSignIn) {
        SignInScreen(
            defaultServerUrl = state.cloudSession.serverUrl,
            isFirebaseConfigured = state.isFirebaseConfigured,
            isSigningIn = state.isSyncing,
            errorMessage = state.syncStatusMessage?.takeIf {
                !it.startsWith("Signing in") &&
                    !it.startsWith("Connecting") &&
                    !it.startsWith("Synced") &&
                    !it.startsWith("Uploaded") &&
                    !it.startsWith("Switched")
            },
            onGoogleSignIn = { viewModel.signInWithGoogle(context) },
            onSignIn = viewModel::connectCloud,
            onContinueOffline = viewModel::continueOffline,
        )
        return
    }

    key(state.accountScopeKey) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        val useRail = maxWidth >= 700.dp

        val exportExcelAction = {
            val html = viewModel.buildMonthlyExcelHtml()
            val ok = ShareHelper.exportAndShareExcel(context, state.selectedMonth, html)
            if (!ok) {
                android.widget.Toast.makeText(
                    context,
                    "Unable to export spreadsheet",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }

        val shareDailyAction = {
            val text = viewModel.buildDailyWhatsAppMessage()
            ShareHelper.shareTextToWhatsAppOrChooser(
                context = context,
                text = text,
                subject = "Badminton attendance ${state.selectedDate}",
            )
        }

        val shareMonthlyAction = {
            val text = viewModel.buildMonthlyWhatsAppMessage()
            ShareHelper.shareTextToWhatsAppOrChooser(
                context = context,
                text = text,
                subject = "Badminton analysis ${state.selectedMonth}",
            )
        }

        val contentBlock: @Composable (Modifier) -> Unit = { contentModifier ->
            Column(modifier = contentModifier) {
                AnimatedVisibility(
                    visible = !state.isOnline,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Offline mode · Using cached Room database",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }

                Crossfade(
                    targetState = currentTab,
                    label = "tab_crossfade",
                    modifier = Modifier.weight(1f),
                ) { tab ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val paneModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)

                        when (tab) {
                            AppTab.COURT -> CourtLogScreen(
                                state = state,
                                onSelectDate = viewModel::selectDate,
                                onShiftDate = viewModel::shiftDate,
                                onJumpToToday = viewModel::jumpToToday,
                                onSearchChange = viewModel::updateSearchQuery,
                                onTogglePlayer = viewModel::togglePlayer,
                                onSetPlayerSessions = viewModel::setPlayerSessions,
                                onSaveCourtExpense = { amount, sponsor ->
                                    viewModel.saveCourtExpense(amount, sponsor)
                                },
                                onSaveShuttleExpense = { amount, sponsor ->
                                    viewModel.saveShuttleExpense(amount, sponsor)
                                },
                                onClearDate = viewModel::clearSelectedDate,
                                onShareDailyWhatsApp = shareDailyAction,
                                onOpenClub = { currentTab = AppTab.CLUB },
                                modifier = paneModifier,
                            )

                            AppTab.SCORES -> ScoresScreen(
                                state = state,
                                onSaveMatch = viewModel::saveMatchScore,
                                onDeleteMatch = viewModel::deleteMatchScore,
                                onToggleMatchAlerts = viewModel::setNotifyMatches,
                                onToggleBookingAlerts = viewModel::setNotifyBookings,
                                onSendTestMatchAlert = viewModel::sendTestMatchNotification,
                                onSendTestBookingAlert = viewModel::sendTestBookingNotification,
                                modifier = paneModifier,
                            )

                            AppTab.ANALYSIS -> AnalysisScreen(
                                state = state,
                                onShiftMonth = viewModel::shiftMonth,
                                onJumpToDate = { iso ->
                                    viewModel.selectDate(iso)
                                    currentTab = AppTab.COURT
                                },
                                onExportExcel = exportExcelAction,
                                onShareMonthlyWhatsApp = shareMonthlyAction,
                                modifier = paneModifier,
                            )

                            AppTab.SETTLE -> SettleScreen(
                                state = state,
                                onShiftMonth = viewModel::shiftMonth,
                                onSaveExpense = { date, type, amount, sponsor ->
                                    if (type == RecordTypes.SHUTTLE) {
                                        viewModel.saveShuttleExpense(amount, sponsor, dateOverride = date)
                                    } else {
                                        viewModel.saveCourtExpense(amount, sponsor, dateOverride = date)
                                    }
                                },
                                onDeleteExpense = viewModel::deleteExpenseRecord,
                                onExportExcel = exportExcelAction,
                                onShareMonthlyWhatsApp = shareMonthlyAction,
                                onBuildMonthlyPreview = viewModel::buildMonthlyWhatsAppMessage,
                                modifier = paneModifier,
                            )

                            AppTab.CLUB -> ClubScreen(
                                state = state,
                                onAddPlayer = viewModel::addPlayer,
                                onSavePlayerProfile = viewModel::savePlayerProfile,
                                onRemovePlayer = viewModel::removePlayer,
                                onGoogleSignIn = { viewModel.signInWithGoogle(context) },
                                onConnectCloud = viewModel::connectCloud,
                                onSyncDown = viewModel::syncFromCloud,
                                onPushUp = viewModel::pushLocalToCloud,
                                onDisconnectCloud = { viewModel.disconnectCloud(context) },
                                onClearAllLocal = viewModel::clearAllLocalRecords,
                                modifier = paneModifier,
                            )
                        }
                    }
                }
            }
        }

        if (useRail) {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.label,
                                    )
                                },
                                label = { Text(dest.tab.label) },
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
                            )
                        }
                    }
                    contentBlock(Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.tab.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                contentBlock(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
    }
}
