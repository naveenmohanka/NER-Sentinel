package com.kiit.nersentinel

import android.app.NotificationManager
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.os.Bundle
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.kiit.nersentinel.alerts.PushSubscription
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Opt-in integration probe for tools/device_push.py. Never include the address in a test result. */
@RunWith(AndroidJUnit4::class)
class DevicePushProbe {
    private fun stage(name: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
            putString("probeStage", name)
        })
    }

    @Test fun observeOneNotification() {
        val args = InstrumentationRegistry.getArguments()
        val session = args.getString("probeSession").orEmpty()
        val port = args.getString("probePort")?.toIntOrNull() ?: 0
        val files = args.getString("probeTransport") == "private-files"
        assumeTrue(session.matches(Regex("[a-f0-9]{64}")) && (files || port in 1..65535))
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        check(app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        val manager = app.getSystemService(NotificationManager::class.java) ?: error("No notifications")
        stage("STARTED")
        val channel = if (files) PrivateProbeChannel(File(app.noBackupFilesDir, "ner_push_probe_$session"))
            else SocketProbeChannel(port)
        channel.use { connection ->
            if (connection.receive() != session.substring(0, 32)) {
                stage("HANDSHAKE_REJECTED")
                return
            }
            connection.reply("READY " + session.substring(32))
            stage("HANDSHAKE_OK")
            val project = connection.receive() ?: return
            if (!PushSubscription.available(app)) return connection.reply("NO_FIREBASE")
            if (FirebaseApp.getInstance().options.projectId != project) return connection.reply("WRONG_PROJECT")
            if (!PushSubscription.enabled(app)) return connection.reply("OPT_IN_REQUIRED")
            val notificationChannel = manager.getNotificationChannel("pilot_alerts")
            if (!manager.areNotificationsEnabled() || notificationChannel?.importance == NotificationManager.IMPORTANCE_NONE) {
                return connection.reply("NOTIFICATIONS_BLOCKED")
            }
            stage("REGISTRATION_REQUEST")
            val address = try {
                Tasks.await(FirebaseMessaging.getInstance().token, 25, TimeUnit.SECONDS)
            } catch (_: Exception) {
                return connection.reply("REGISTRATION_FAILED")
            }
            val id = UUID.randomUUID().toString()
            stage("REGISTERED")
            connection.reply("DEVICE $id ${System.currentTimeMillis()} $address")
            val command = connection.receive() ?: return
            val expected = if (command == "SENT") id else command.removePrefix("WORKFLOW ")
            if (!expected.matches(Regex("[a-f0-9-]{36}")) || (command != "SENT" && !command.startsWith("WORKFLOW "))) return
            val deadline = SystemClock.elapsedRealtime() + 60000L
            do {
                if (manager.activeNotifications.any { it.tag == expected && it.id == 0 }) {
                    connection.reply("POSTED")
                    if (command.startsWith("WORKFLOW ")) {
                        if (connection.receive() != "CANCEL") return
                        val removeBy = SystemClock.elapsedRealtime() + 60000L
                        do {
                            if (manager.activeNotifications.none { it.tag == expected && it.id == 0 }) {
                                connection.reply("REMOVED")
                                return
                            }
                            SystemClock.sleep(300L)
                        } while (SystemClock.elapsedRealtime() < removeBy)
                        connection.reply("NOT_REMOVED")
                    } else SystemClock.sleep(6000L)
                    return
                }
                SystemClock.sleep(300L)
            } while (SystemClock.elapsedRealtime() < deadline)
            connection.reply("NOT_OBSERVED")
        }
    }
}
