package com.kiit.nersentinel.alerts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.network.ApiClient
import com.kiit.nersentinel.ui.components.SessionControls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.text.DateFormat
import java.util.Date

@Composable
fun AlertInbox(onBack: () -> Unit) {
    var rows by remember { mutableStateOf<List<InboxAlert>>(emptyList()) }
    var language by remember { mutableStateOf("en") }
    var status by remember { mutableStateOf("Loading alerts") }
    var revision by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notifier = remember { InboxNotifications(context.applicationContext) }
    var notifications by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifications = granted
    }

    DisposableEffect(notifier) {
        onDispose { notifier.clear() }
    }
    LaunchedEffect(revision, notifications) {
        while (true) {
            try {
                rows = ApiClient.alerts.inbox()
                if (notifications) notifier.update(rows)
                status = if (rows.isEmpty()) "No active notices" else "Updated"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                rows = emptyList()
                if (notifications) notifier.clear()
                status = if (e is HttpException && e.code() in listOf(401, 403))
                    "An alerts.receive session is required." else "Inbox unavailable. Check connection."
            }
            delay(15000)
        }
    }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Alert inbox", style = MaterialTheme.typography.headlineMedium)
        Text("Approved pilot notices. Refreshes while this screen is open.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBack) { Text("Reports") }
            OutlinedButton(onClick = { revision++ }) { Text("Refresh") }
        }
        OutlinedButton(onClick = {
            if (notifications) {
                notifications = false
                notifier.clear()
            } else if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else notifications = true
        }) { Text(if (notifications) "Disable screen notifications" else "Enable screen notifications") }
        PushControls()
        SessionControls()
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("en" to "English", "hi" to "Hindi", "ne" to "Nepali").forEach { (code, label) ->
                OutlinedButton(onClick = { language = code }) { Text(label) }
            }
        }
        Text(status)
        rows.forEach { alert ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(alert.zone, style = MaterialTheme.typography.titleMedium)
                    Text(alert.messages[language].orEmpty())
                    Text("Expires " + DateFormat.getDateTimeInstance().format(Date(alert.expiresAt)))
                    var acknowledged by remember(alert.id) { mutableStateOf(false) }
                    var result by remember(alert.id) { mutableStateOf("") }
                    Button(enabled = !acknowledged, onClick = {
                        scope.launch {
                            try {
                                ApiClient.alerts.acknowledge(alert.id)
                                acknowledged = true
                                result = "Acknowledged"
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                result = "Acknowledgement failed. Refresh and retry."
                            }
                        }
                    }) { Text(if (acknowledged) "Acknowledged" else "Acknowledge") }
                    if (result.isNotEmpty()) Text(result)
                }
            }
        }
    }
}
