package com.kiit.nersentinel.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.auth.OidcActivity
import com.kiit.nersentinel.auth.OidcSession
import com.kiit.nersentinel.worker.SyncScheduler
import com.kiit.nersentinel.ui.theme.type

@Composable
fun OidcConnectionControls() {
    val context = LocalContext.current
    var signedIn by remember { mutableStateOf(OidcSession.signedIn()) }
    val signIn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        signedIn = OidcSession.signedIn()
        if (signedIn) SyncScheduler.schedule(context.applicationContext, resumeAuthFailures = true)
    }
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Connection session", style = type.titleMedium)
            Hint(if (signedIn) "Signed in on this device" else "Sign in to connect to the pilot API.")
            if (signedIn) {
                TextButton(onClick = { OidcSession.clear(); signedIn = false }) { Text("End local session") }
            } else {
                Button(onClick = { signIn.launch(Intent(context, OidcActivity::class.java)) }) { Text("Sign in") }
            }
        }
    }
}
