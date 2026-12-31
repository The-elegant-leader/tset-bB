package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CloudSession
import com.example.data.model.PlayerEntity
import com.example.ui.BadmintonUiState
import com.example.ui.components.CourtGradientStrip
import com.example.ui.components.MetricCard
import com.example.ui.components.PlayerMonogramBadge
import com.example.ui.components.SectionLabel
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.TealPrimary

@Composable
fun ClubScreen(
    state: BadmintonUiState,
    onAddPlayer: (String) -> Unit,
    onSavePlayerProfile: (PlayerEntity) -> Unit,
    onRemovePlayer: (String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onConnectCloud: (serverUrl: String, username: String, password: String) -> Unit,
    onSyncDown: () -> Unit,
    onPushUp: () -> Unit,
    onDisconnectCloud: () -> Unit,
    onClearAllLocal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var serverUrl by remember(state.cloudSession.serverUrl) {
        mutableStateOf(state.cloudSession.serverUrl.ifBlank { CloudSession.DEFAULT_SERVER_URL })
    }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var newPlayerName by remember { mutableStateOf("") }
    var playerToRemove by remember { mutableStateOf<String?>(null) }
    var editingProfile by remember { mutableStateOf<PlayerEntity?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Text(
                text = "Club, Profiles & Sync",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item(key = "offline_cache_status") {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isOnline) Icons.Default.Storage else Icons.Default.OfflinePin,
                            contentDescription = null,
                            tint = if (state.isOnline) TealPrimary else CoralAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Room Offline Cache",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (state.isOnline) {
                                    "Online · All records, profiles & scores cached locally"
                                } else {
                                    "Offline · Serving saved data from on-device SQLite/Room"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.isOnline) MaterialTheme.colorScheme.onSurfaceVariant
                                else CoralAccent,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricCard(
                            label = "Records",
                            value = state.allRecords.size.toString(),
                            accentColor = TealPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = "Profiles",
                            value = state.playerProfiles.size.toString(),
                            accentColor = LimeAccent,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = "Scores",
                            value = state.matchScores.size.toString(),
                            accentColor = CoralAccent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "cloud_sync") {
            val isGoogleConnected = state.googleUser != null
            val isVercelConnected = state.cloudSession.isConnected
            val isAnyConnected = isGoogleConnected || isVercelConnected
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column {
                    CourtGradientStrip()
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (isAnyConnected) Icons.Default.CloudDone
                                else Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isGoogleConnected -> "Google Cloud Club (Live Sync)"
                                        isVercelConnected -> "Connected to Shared Database"
                                        else -> "Cloud Sync (Optional)"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = when {
                                        isGoogleConnected -> "Private Firestore database · ${state.googleUser?.email.orEmpty()}"
                                        isVercelConnected -> "Signed in as ${state.cloudSession.username} (${if (state.cloudSession.isAdmin) "read & write" else "read only"})"
                                        else -> "Sign in with Google for your own private cloud club, or connect to badmintonapp-delta.vercel.app."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (isAnyConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onSyncDown,
                                    enabled = !state.isSyncing,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sync_down_button"),
                                ) {
                                    if (state.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CloudSync,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pull Cloud")
                                    }
                                }
                                if (isGoogleConnected || state.cloudSession.isAdmin) {
                                    OutlinedButton(
                                        onClick = onPushUp,
                                        enabled = !state.isSyncing,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("push_cloud_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudUpload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Push Local")
                                    }
                                }
                            }
                            TextButton(
                                onClick = onDisconnectCloud,
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Sign out")
                            }
                        } else {
                            if (state.isFirebaseConfigured) {
                                Button(
                                    onClick = onGoogleSignIn,
                                    enabled = !state.isSyncing,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("club_google_signin_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Continue with Google")
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                ) {
                                    HorizontalDivider(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "OR CLUB SERVER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    HorizontalDivider(modifier = Modifier.weight(1f))
                                }
                            }
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                singleLine = true,
                                label = { Text("Server URL") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                singleLine = true,
                                label = { Text("User name") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cloud_username_input"),
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                singleLine = true,
                                label = { Text("Password") },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff
                                            else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cloud_password_input"),
                            )
                            OutlinedButton(
                                onClick = {
                                    onConnectCloud(serverUrl, username, password)
                                    password = ""
                                },
                                enabled = !state.isSyncing && username.isNotBlank() && password.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("cloud_connect_button"),
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text("Sign in & Sync Server")
                                }
                            }
                        }

                        if (!state.syncStatusMessage.isNullOrBlank()) {
                            Text(
                                text = state.syncStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item(key = "roster_add") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(
                    text = "Player Profiles (Tap to edit)",
                    trailing = {
                        Text(
                            text = "${state.playerProfiles.size} members",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newPlayerName,
                        onValueChange = { newPlayerName = it },
                        singleLine = true,
                        label = { Text("Add player name") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_player_input"),
                    )
                    Button(
                        onClick = {
                            onAddPlayer(newPlayerName)
                            newPlayerName = ""
                        },
                        enabled = newPlayerName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("add_player_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = stringResource(R.string.cd_add_player),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (state.playerProfiles.isEmpty()) {
            item(key = "empty_profiles") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = "No players added yet. Type a name above to start building your club roster, or sign in under Cloud Sync to pull an existing list.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        }

        items(
            items = state.playerProfiles,
            key = { "profile_${it.name}" },
        ) { profile ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { editingProfile = profile },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerMonogramBadge(name = profile.name, active = true, doubleSession = false)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (profile.nickname.isNotBlank()) "${profile.name} (${profile.nickname})" else profile.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${profile.preferredRole} · ${profile.skillLevel}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (profile.notes.isNotBlank()) {
                            Text(
                                text = profile.notes,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = { editingProfile = profile }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit profile",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = { playerToRemove = profile.name }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_remove_player),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }

        item(key = "utilities") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(4.dp))
                SectionLabel(text = "Data Tools", accentColor = CoralAccent)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showClearAllConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAccent),
                            border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_all_local_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Clear Local Records")
                        }
                    }
                }
            }
        }

        item(key = "spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    if (editingProfile != null) {
        EditPlayerProfileDialog(
            profile = editingProfile!!,
            onSave = { updated ->
                onSavePlayerProfile(updated)
                editingProfile = null
            },
            onDismiss = { editingProfile = null },
        )
    }

    if (playerToRemove != null) {
        val target = playerToRemove!!
        AlertDialog(
            onDismissRequest = { playerToRemove = null },
            title = { Text("Remove $target?") },
            text = {
                Text("This removes $target from the active attendance checklist. Historical records remain intact.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemovePlayer(target)
                        playerToRemove = null
                    },
                ) {
                    Text("Remove", color = CoralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { playerToRemove = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("Clear all local records?") },
            text = {
                Text("This empties the local attendance & expense logs. It does not delete records on the cloud server.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAllLocal()
                    },
                ) {
                    Text("Clear all", color = CoralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun EditPlayerProfileDialog(
    profile: PlayerEntity,
    onSave: (PlayerEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var nickname by remember { mutableStateOf(profile.nickname) }
    var preferredRole by remember { mutableStateOf(profile.preferredRole) }
    var skillLevel by remember { mutableStateOf(profile.skillLevel) }
    var phone by remember { mutableStateOf(profile.phone) }
    var notes by remember { mutableStateOf(profile.notes) }

    val roles = listOf("Singles", "Doubles", "Mixed")
    val skills = listOf("Club", "Intermediate", "Advanced")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profile · ${profile.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    singleLine = true,
                    label = { Text("Nickname") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Preferred format", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { role ->
                        FilterChip(
                            selected = preferredRole == role,
                            onClick = { preferredRole = role },
                            label = { Text(role) },
                        )
                    }
                }
                Text("Skill level", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    skills.forEach { skill ->
                        FilterChip(
                            selected = skillLevel == skill,
                            onClick = { skillLevel = skill },
                            label = { Text(skill) },
                        )
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    singleLine = true,
                    label = { Text("Phone / WhatsApp") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    maxLines = 3,
                    label = { Text("Notes") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        profile.copy(
                            nickname = nickname.trim(),
                            preferredRole = preferredRole,
                            skillLevel = skillLevel,
                            phone = phone.trim(),
                            notes = notes.trim(),
                        ),
                    )
                },
            ) {
                Text("Save profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
