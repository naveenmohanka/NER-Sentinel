package com.kiit.nersentinel.alerts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
fun PushControls() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(PushSubscription.enabled(context)) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    fun change(value: Boolean) {
        busy = true
        PushSubscription.set(context, value) { success ->
            enabled = PushSubscription.enabled(context)
            busy = false
            status = if (success) "Subscription updated" else "Subscription pending. Retry when connected."
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) change(true) else status = "Notification permission was denied."
    }
    Column {
        Text("Background pilot notifications")
        if (!PushSubscription.available(context)) {
            Text("Firebase configuration is unavailable in this build.")
        } else {
            Button(enabled = !busy, onClick = {
                if (enabled) change(false)
                else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else change(true)
            }) { Text(if (enabled) "Disable background notifications" else "Enable background notifications") }
            Text(status)
        }
    }
}