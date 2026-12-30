package com.kiit.nersentinel

import android.app.NotificationManager
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.kiit.nersentinel.alerts.PushSubscription
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Opt-in integration probe for tools/device_push.py. Never include the address in a test result. */
@RunWith(AndroidJUnit4::class)
class DevicePushProbe {
    @Test fun observeOneNotification() {
        val args = InstrumentationRegistry.getArguments()
        val session = args.getString("probeSession").orEmpty()
        val port = args.getString("probePort")?.toIntOrNull() ?: 0
        assumeTrue(session.matches(Regex("[a-f0-9]{64}")) && port in 1..65535)
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        check(app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        val manager = app.getSystemService(NotificationManager::class.java) ?: error("No notifications")
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", port), 5000)
            socket.soTimeout = 600000
            val input = socket.getInputStream().bufferedReader()
            val output = socket.getOutputStream().bufferedWriter()
            fun reply(text: String) {
                output.write(text)
                output.newLine()
                output.flush()
            }
            // A random per-run handshake binds the loopback connection to this ADB session.
            if (input.readLine() != session.substring(0, 32)) return
            reply("READY " + session.substring(32))
            val project = input.readLine() ?: return
            if (!PushSubscription.available(app)) return reply("NO_FIREBASE")
            if (FirebaseApp.getInstance().options.projectId != project) return reply("WRONG_PROJECT")
            if (!PushSubscription.enabled(app)) return reply("OPT_IN_REQUIRED")
            val channel = manager.getNotificationChannel("pilot_alerts")
            if (!manager.areNotificationsEnabled() || channel?.importance == NotificationManager.IMPORTANCE_NONE) {
                return reply("NOTIFICATIONS_BLOCKED")
            }
            val address = try {
                Tasks.await(FirebaseMessaging.getInstance().token, 25, TimeUnit.SECONDS)
            } catch (_: Exception) {
                return reply("REGISTRATION_FAILED")
            }
            val id = UUID.randomUUID().toString()
            reply("DEVICE $id ${System.currentTimeMillis()} $address")
            val command = input.readLine() ?: return
            val expected = if (command == "SENT") id else command.removePrefix("WORKFLOW ")
            if (!expected.matches(Regex("[a-f0-9-]{36}")) || (command != "SENT" && !command.startsWith("WORKFLOW "))) return
            val deadline = SystemClock.elapsedRealtime() + 60000L
            do {
                if (manager.activeNotifications.any { it.tag == expected && it.id == 0 }) {
                    reply("POSTED")
                    if (command.startsWith("WORKFLOW ")) {
                        if (input.readLine() != "CANCEL") return
                        val removeBy = SystemClock.elapsedRealtime() + 60000L
                        do {
                            if (manager.activeNotifications.none { it.tag == expected && it.id == 0 }) {
                                reply("REMOVED")
                                return
                            }
                            SystemClock.sleep(300L)
                        } while (SystemClock.elapsedRealtime() < removeBy)
                        reply("NOT_REMOVED")
                    } else SystemClock.sleep(6000L)
                    return
                }
                SystemClock.sleep(300L)
            } while (SystemClock.elapsedRealtime() < deadline)
            reply("NOT_OBSERVED")
        }
    }
}
