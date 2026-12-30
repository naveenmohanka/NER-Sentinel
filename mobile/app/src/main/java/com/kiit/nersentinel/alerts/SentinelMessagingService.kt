package com.kiit.nersentinel.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.kiit.nersentinel.MainActivity

class SentinelMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (!PushSubscription.enabled(this)) return
        val id = message.data["alert_id"] ?: return
        if (!id.matches(Regex("[a-f0-9-]{36}"))) return
        val revision = message.data["revision"]?.toIntOrNull() ?: return
        val expires = message.data["expires_at"]?.toLongOrNull() ?: return
        val kind = message.data["kind"] ?: return
        if (revision < 1 || kind !in setOf("APPROVE", "CANCEL")) return
        val prefs = getSharedPreferences("push_revisions", Context.MODE_PRIVATE)
        if (revision <= prefs.getInt(id, 0)) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (kind == "CANCEL" || expires <= System.currentTimeMillis()) {
            manager.cancel(id, 0)
        } else if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            manager.createNotificationChannel(NotificationChannel("pilot_alerts", "Pilot alerts", NotificationManager.IMPORTANCE_DEFAULT))
            val intent = Intent(this, MainActivity::class.java).putExtra("open_alert_inbox", true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pending = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notice = NotificationCompat.Builder(this, "pilot_alerts")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("NER-Sentinel")
                .setContentText("Check the alert inbox for current notices.")
                .setContentIntent(pending)
                .setTimeoutAfter(expires - System.currentTimeMillis())
                .setAutoCancel(true).build()
            try { manager.notify(id, 0, notice) } catch (_: SecurityException) { return }
        }
        prefs.edit().putInt(id, revision).apply()
    }

    override fun onDeletedMessages() {
        // The authenticated inbox remains the source of current notices.
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
    }
}
