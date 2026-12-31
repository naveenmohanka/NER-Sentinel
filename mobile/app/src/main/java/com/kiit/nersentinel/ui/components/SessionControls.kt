package com.kiit.nersentinel.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.alerts.LanguageChoice
import com.kiit.nersentinel.alerts.NotificationPanel
import com.kiit.nersentinel.network.AccessSession
import com.kiit.nersentinel.auth.OidcSession
import com.kiit.nersentinel.ui.theme.type
import com.kiit.nersentinel.worker.SyncScheduler

@Composable
fun SettingsScreen(back: () -> Unit, language: String, changeLanguage: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageHeader("Settings", back, "Preferences and connections")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NotificationPanel()
            SectionTitle(Mark.Bell, "Notice language", "Choose the language for pilot messages.")
            LanguageChoice(language, changeLanguage)
            Hint("Applies to messages in pilot alerts.")
            SectionTitle(Mark.Lock, "Connection", "Manage your pilot session.")
            SessionControls()
            SectionTitle(Mark.Info, "About this pilot", "Usage and privacy information.")
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("NER Sentinel", style = type.titleMedium)
                    Hint("Notices cover all pilot zones. An empty inbox does not mean your area is safe.")
                    Hint("Reports include your location and any photo you add. They are stored on this device and queued for upload.")
                    Hint("For urgent help, use official local emergency channels.")
                }
            }
        }
    }
}

@Composable
private fun SessionControls() {
    if (OidcSession.enabled) { OidcConnectionControls(); return }
    val app = LocalContext.current.applicationContext
    var expanded by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(AccessSession.token.isNotBlank()) }
    Panel {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded; token = "" }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(Mark.Lock)
            Column(Modifier.weight(1f)) {
                Text("Connection session", style = type.titleMedium)
                Hint(if (active) "Token set for this session" else "No token set")
            }
            Symbol(if (expanded) Mark.Up else Mark.Down)
        }
        if (expanded) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Hint("Pilot testing only. Use a short-lived access token from your identity provider.")
                OutlinedTextField(token, { token = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Access token") }, singleLine = true, shape = fieldShape,
                    visualTransformation = PasswordVisualTransformation())
                Button(enabled = token.isNotBlank(), onClick = {
                    AccessSession.token = token.trim()
                    active = true
                    token = ""
                    expanded = false
                    SyncScheduler.schedule(app, recoverAuthentication = true)
                }) { Text("Set token") }
                if (active) TextButton(onClick = {
                    AccessSession.token = ""
                    token = ""
                    active = false
                    expanded = false
                }) { Text("Clear token") }
            }
        }
    }
}
