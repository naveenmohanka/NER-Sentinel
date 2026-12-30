package com.kiit.nersentinel.alerts

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kiit.nersentinel.ui.components.*
import com.kiit.nersentinel.ui.theme.type

@Composable
fun NotificationPanel(rows: List<InboxAlert>? = null) {
    val context = LocalContext.current
    val app = context.applicationContext
    val manager = remember { NotificationManagerCompat.from(app) }
    var allowed by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    var requested by remember { mutableStateOf(false) }
    var onScreen by remember { mutableStateOf(false) }
    var background by remember { mutableStateOf(PushSubscription.enabled(app)) }
    var pending by remember { mutableStateOf(PushSubscription.pending(app)) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    var requestPush by remember { mutableStateOf(false) }
    val configured = remember { PushSubscription.available(app) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed = manager.areNotificationsEnabled()
        pending = PushSubscription.pending(app)
        background = PushSubscription.enabled(app)
    }
    fun subscribe(enabled: Boolean) {
        busy = true
        feedback = "Updating subscription…"
        background = enabled
        PushSubscription.set(app, enabled) { success ->
            pending = PushSubscription.pending(app)
            background = PushSubscription.enabled(app)
            busy = false
            feedback = if (success) "Subscription updated" else ""
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (granted) {
            if (requestPush) subscribe(true) else onScreen = true
        }
    }
    fun turnOn(push: Boolean) {
        requested = true
        requestPush = push
        allowed = manager.areNotificationsEnabled()
        if (allowed) {
            if (push) subscribe(true) else onScreen = true
        } else if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (rows != null) {
        val notifier = remember { InboxNotifications(app) }
        DisposableEffect(notifier) { onDispose { notifier.clear() } }
        LaunchedEffect(rows, onScreen, allowed) {
            if (onScreen && allowed) notifier.update(rows) else notifier.clear()
        }
    }
    Column {
        Heading("Notifications")
        Panel {
            SwitchRow("Background notifications", if (configured) "Receive pilot updates even outside the app."
                else "Firebase is unavailable in this build.", background, configured && !busy) {
                if (it) turnOn(true) else subscribe(false)
            }
            if (feedback.isNotEmpty()) Hint(feedback, Modifier.padding(start = 16.dp, bottom = 12.dp))
            if (pending && !busy) {
                TextButton(onClick = { subscribe(background) }, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text("Subscription pending · Retry")
                }
            }
            if (rows != null) {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                SwitchRow("Screen notifications", "Show notices only while this inbox is open.", onScreen, true) {
                    if (it) turnOn(false) else onScreen = false
                }
            }
            if (!allowed && (requested || background || onScreen)) {
                Hint("Notifications are blocked in Android settings.", Modifier.padding(horizontal = 16.dp))
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Open notification settings") }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, enabled: Boolean, toggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = toggle)
        .padding(16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = type.titleSmall)
            Hint(detail)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
