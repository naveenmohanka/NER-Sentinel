package com.kiit.nersentinel

import android.os.Bundle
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SyncScheduler.schedule(applicationContext)


        enableEdgeToEdge()

        setContent {
            NERSentinelTheme {
                var inbox by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = inbox) { inbox = false }
                if (inbox) AlertInbox { inbox = false }
                else Column {
                    OutlinedButton(onClick = { inbox = true }, modifier = androidx.compose.ui.Modifier.statusBarsPadding()) {
                        Text("Alert inbox")
                    }
                    ReportIncidentScreen()
                }
            }
        }
    }
}