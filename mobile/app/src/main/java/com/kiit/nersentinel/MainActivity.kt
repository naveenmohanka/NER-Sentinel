package com.kiit.nersentinel

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.kiit.nersentinel.alerts.PushSubscription
import com.kiit.nersentinel.ui.SentinelApp
import com.kiit.nersentinel.ui.theme.NERSentinelTheme
import com.kiit.nersentinel.worker.SyncScheduler

class MainActivity : ComponentActivity() {
    private var inboxRequested by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("open_alert_inbox", false)) inboxRequested = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) inboxRequested = intent.getBooleanExtra("open_alert_inbox", false)
        PushSubscription.retry(applicationContext)
        SyncScheduler.schedule(applicationContext)
        enableEdgeToEdge()
        setContent {
            NERSentinelTheme {
                SentinelApp(inboxRequested) { inboxRequested = false }
            }
        }
    }
}
