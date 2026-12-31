package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CloudSession
import com.example.data.model.NotificationSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "badminton_prefs")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val USERNAME = stringPreferencesKey("cloud_username")
        val ROLE = stringPreferencesKey("cloud_role")
        val TOKEN = stringPreferencesKey("cloud_token")
        val SERVER_URL = stringPreferencesKey("cloud_server_url")
        val INITIAL_SEEDED = booleanPreferencesKey("initial_seeded")
        val NOTIFY_MATCHES = booleanPreferencesKey("notify_upcoming_matches")
        val NOTIFY_BOOKINGS = booleanPreferencesKey("notify_court_bookings")
        val FCM_TOKEN = stringPreferencesKey("fcm_registration_token")
        val OFFLINE_MODE_ACCEPTED = booleanPreferencesKey("offline_mode_accepted")
    }

    val cloudSession: Flow<CloudSession> = context.dataStore.data.map { prefs ->
        CloudSession(
            username = prefs[Keys.USERNAME].orEmpty(),
            role = prefs[Keys.ROLE] ?: "viewer",
            token = prefs[Keys.TOKEN].orEmpty(),
            serverUrl = prefs[Keys.SERVER_URL] ?: CloudSession.DEFAULT_SERVER_URL,
        )
    }

    val offlineModeAccepted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_MODE_ACCEPTED] ?: false
    }

    val notificationSettings: Flow<NotificationSettings> = context.dataStore.data.map { prefs ->
        NotificationSettings(
            matchesEnabled = prefs[Keys.NOTIFY_MATCHES] ?: true,
            bookingsEnabled = prefs[Keys.NOTIFY_BOOKINGS] ?: true,
            fcmToken = prefs[Keys.FCM_TOKEN].orEmpty(),
        )
    }

    val isInitialSeeded: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.INITIAL_SEEDED] ?: false
    }

    suspend fun saveSession(session: CloudSession) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USERNAME] = session.username
            prefs[Keys.ROLE] = session.role
            prefs[Keys.TOKEN] = session.token
            prefs[Keys.SERVER_URL] = session.serverUrl
            prefs[Keys.OFFLINE_MODE_ACCEPTED] = false
        }
    }

    suspend fun setOfflineModeAccepted(accepted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFLINE_MODE_ACCEPTED] = accepted
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.ROLE)
            prefs.remove(Keys.TOKEN)
            prefs[Keys.OFFLINE_MODE_ACCEPTED] = false
        }
    }

    suspend fun setNotifyMatches(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.NOTIFY_MATCHES] = enabled }
    }

    suspend fun setNotifyBookings(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.NOTIFY_BOOKINGS] = enabled }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { prefs -> prefs[Keys.FCM_TOKEN] = token }
    }

    suspend fun markInitialSeeded() {
        context.dataStore.edit { prefs ->
            prefs[Keys.INITIAL_SEEDED] = true
        }
    }
}
