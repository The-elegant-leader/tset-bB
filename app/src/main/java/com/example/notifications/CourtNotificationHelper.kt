package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

object CourtNotificationHelper {
    const val CHANNEL_MATCHES = "matches_channel"
    const val CHANNEL_BOOKINGS = "bookings_channel"

    const val TOPIC_MATCHES = "upcoming_matches"
    const val TOPIC_BOOKINGS = "court_bookings"

    const val EXTRA_TARGET_TAB = "extra_target_tab"
    const val TAB_SCORES = "SCORES"
    const val TAB_COURT = "COURT"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val matchChannel = NotificationChannel(
            CHANNEL_MATCHES,
            "Upcoming Matches",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts about scheduled badminton matches and score updates."
        }

        val bookingChannel = NotificationChannel(
            CHANNEL_BOOKINGS,
            "Court Bookings",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Reminders for confirmed court bookings, slot changes, and sponsors."
        }

        manager.createNotificationChannel(matchChannel)
        manager.createNotificationChannel(bookingChannel)
    }

    fun isFirebaseConfigured(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        targetTab: String = TAB_SCORES,
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TAB, targetTab)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_court_alert)
            .setColor(ContextCompat.getColor(context, R.color.notification_teal))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_MATCHES) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT,
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    suspend fun fetchFcmTokenIfConfigured(context: Context): String? {
        if (!isFirebaseConfigured(context)) return null
        return runCatching {
            FirebaseMessaging.getInstance().token.await()
        }.getOrNull()
    }

    suspend fun updateTopicSubscription(
        context: Context,
        topic: String,
        subscribe: Boolean,
    ): Boolean {
        if (!isFirebaseConfigured(context)) return false
        return runCatching {
            if (subscribe) {
                FirebaseMessaging.getInstance().subscribeToTopic(topic).await()
            } else {
                FirebaseMessaging.getInstance().unsubscribeFromTopic(topic).await()
            }
            true
        }.getOrDefault(false)
    }
}
