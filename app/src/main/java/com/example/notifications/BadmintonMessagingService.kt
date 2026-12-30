package com.example.notifications

import com.example.data.local.SessionPreferences
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles incoming Firebase Cloud Messaging (FCM) notifications for upcoming
 * badminton matches and court bookings.
 */
class BadmintonMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val prefs = SessionPreferences(applicationContext)
        serviceScope.launch {
            prefs.saveFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"].orEmpty().lowercase()
        val isBooking = type.contains("booking") || type.contains("court")

        val title = message.notification?.title
            ?: message.data["title"]
            ?: if (isBooking) "Court Booking Alert" else "Upcoming Badminton Match"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: if (isBooking) {
                "Your badminton court booking has been updated."
            } else {
                "A badminton match is coming up soon. Tap to view details."
            }

        val channelId = if (isBooking) {
            CourtNotificationHelper.CHANNEL_BOOKINGS
        } else {
            CourtNotificationHelper.CHANNEL_MATCHES
        }
        val targetTab = if (isBooking) {
            CourtNotificationHelper.TAB_COURT
        } else {
            CourtNotificationHelper.TAB_SCORES
        }

        CourtNotificationHelper.showNotification(
            context = applicationContext,
            channelId = channelId,
            notificationId = System.currentTimeMillis().toInt(),
            title = title,
            body = body,
            targetTab = targetTab,
        )
    }
}
