package com.kiit.nersentinel

import android.os.Bundle
import android.content.Intent
import com.kiit.nersentinel.alerts.PushSubscription
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import com.kiit.nersentinel.alerts.AlertInbox
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kiit.nersentinel.ui.screen.ReportIncidentScreen
import com.kiit.nersentinel.ui.theme.NERSentinelTheme
import com.kiit.nersentinel.worker.SyncScheduler

class MainActivity : ComponentActivity() {
    private var openInbox by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("open_alert_inbox", false)) openInbox = true
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openInbox = intent.getBooleanExtra("open_alert_inbox", false)
        PushSubscription.retry(applicationContext)

        SyncScheduler.schedule(applicationContext)


        enableEdgeToEdge()

        setContent {
            NERSentinelTheme {
                BackHandler(enabled = openInbox) { openInbox = false }
                if (openInbox) AlertInbox { openInbox = false }
                else Column {
                    OutlinedButton(onClick = { openInbox = true }, modifier = androidx.compose.ui.Modifier.statusBarsPadding()) {
                        Text("Alert inbox")
                    }
                    ReportIncidentScreen()
                }
            }
        }
    }
}