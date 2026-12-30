package com.kiit.nersentinel.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.kiit.nersentinel.network.AccessSession
import com.kiit.nersentinel.worker.SyncScheduler

@Composable
fun SessionControls() {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(AccessSession.token.isNotBlank()) }
    Column {
        Button(onClick = { expanded = !expanded }) { Text("Connection session") }
        if (expanded) {
            Text("Integration testing: enter a short-lived access token from your identity provider.")
            OutlinedTextField(value = token, onValueChange = { token = it },
                label = { Text("Access token") }, visualTransformation = PasswordVisualTransformation())
            Button(onClick = {
                AccessSession.token = token.trim()
                active = AccessSession.token.isNotBlank()
                token = ""
                SyncScheduler.schedule(context.applicationContext)
            }) { Text("Set token") }
            Button(onClick = { AccessSession.token = ""; token = ""; active = false }) { Text("Clear token") }
            Text(if (active) "Token set for this session" else "No token set")
        }
    }
}
