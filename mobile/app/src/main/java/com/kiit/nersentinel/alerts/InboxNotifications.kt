package com.kiit.nersentinel.alerts

import android.app.PendingIntent
import android.content.Intent
import com.kiit.nersentinel.MainActivity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

// Notifications are updated while the inbox is open. No background delivery is scheduled.
class InboxNotifications(private val context: Context) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val shown = mutableSetOf<String>()
    private val channel = "pilot_alerts"

    fun update(alerts: List<InboxAlert>) {
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channel, "Pilot alerts", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val current = alerts.map { it.id }.toSet()
        (shown - current).forEach { manager.cancel(it, 0); shown.remove(it) }
        for (alert in alerts) {
            if (alert.id in shown) continue
            val notice = NotificationCompat.Builder(context, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("NER-Sentinel")
                .setContentText("An approved notice is available in the alert inbox.")
                .setContentIntent(PendingIntent.getActivity(context, 0,
                    Intent(context, MainActivity::class.java).putExtra("open_alert_inbox", true)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build()
            try {
                manager.notify(alert.id, 0, notice)
                shown.add(alert.id)
            } catch (_: SecurityException) {
                // Permission may have been revoked while the inbox was open.
            }
        }
    }

    fun clear() {
        shown.forEach { manager.cancel(it, 0) }
        shown.clear()
    }
}
