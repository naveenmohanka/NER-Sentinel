package com.kiit.nersentinel.alerts

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.network.ApiClient
import com.kiit.nersentinel.ui.components.*
import com.kiit.nersentinel.ui.screen.reportDate
import com.kiit.nersentinel.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NoticeSummary(feed: AlertFeed, language: String, open: () -> Unit) {
    val first = feed.rows.firstOrNull()
    val action = when (feed.state) {
        InboxState.Unavailable -> Mark.CloudOff
        InboxState.SignIn -> Mark.Lock
        else -> if (first == null) Mark.Bell else Mark.Warning
    }
    Surface(onClick = open, shape = panelShape, modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, palette.outlineVariant)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (first == null) IconTile(action)
            else IconTile(action, palette.onTertiaryContainer, palette.tertiaryContainer)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(feed.heading, style = type.titleMedium)
                Text(first?.message(language) ?: feed.detail, style = type.bodySmall,
                    color = palette.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Symbol(Mark.Next, 18.dp, palette.onSurfaceVariant)
        }
    }
}

@Composable
fun AlertInbox(
    feed: AlertFeed, language: String, changeLanguage: (String) -> Unit,
    onBack: () -> Unit, refresh: () -> Unit, settings: () -> Unit
) {
    val app = LocalContext.current.applicationContext
    val screen = remember { mutableStateOf(false) }
    val notifier = remember { InboxNotifications(app) }
    DisposableEffect(notifier) { onDispose { notifier.clear() } }
    LaunchedEffect(feed.rows, screen.value) {
        if (screen.value) notifier.update(feed.rows) else notifier.clear()
    }
    val scope = rememberCoroutineScope()
    val seen = remember { mutableStateMapOf<String, Boolean>() }
    val sending = remember { mutableStateMapOf<String, Boolean>() }
    val failed = remember { mutableStateMapOf<String, Boolean>() }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Alert inbox", onBack, "Pilot notices") { CircleAction(Mark.Refresh, "Refresh alerts", refresh) }
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                SectionTitle(Mark.Bell, "Notice feed", "Pilot notices for all zones")
                Hint("Checks every 15 seconds while open. Follow local authorities for safety guidance.")
                Spacer(Modifier.height(12.dp))
                LanguageChoice(language, changeLanguage)
            }
            if (feed.rows.isEmpty()) item {
                when (feed.state) {
                    InboxState.Loading -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Hint(feed.heading, Modifier.padding(vertical = 12.dp))
                    }
                    InboxState.Unavailable -> EmptyPanel(Mark.CloudOff, feed.heading, feed.detail, "Retry", refresh)
                    InboxState.SignIn -> EmptyPanel(Mark.Lock, feed.heading, feed.detail, "Open settings", settings)
                    InboxState.Current -> EmptyPanel(Mark.Bell, feed.heading, feed.detail)
                }
            }
            items(feed.rows, key = { it.id }) { notice ->
                val id = notice.id
                val done = seen[id] == true
                val busy = sending[id] == true
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconTile(Mark.Warning, palette.onTertiaryContainer, palette.tertiaryContainer)
                            Column(Modifier.weight(1f)) {
                                Text(notice.zone, style = type.titleMedium)
                                Hint("Expires ${reportDate(notice.expiresAt)}")
                            }
                        }
                        Text(notice.message(language), style = type.bodyLarge)
                        if (failed[id] == true) Text("Couldn’t acknowledge. Refresh and try again.",
                            style = type.bodySmall, color = palette.error)
                        OutlinedButton(enabled = !done && !busy, onClick = {
                            if (sending[id] != true) {
                                sending[id] = true
                                failed.remove(id)
                                scope.launch {
                                    try {
                                        ApiClient.alerts.acknowledge(id)
                                        seen[id] = true
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) { failed[id] = true }
                                    finally { sending.remove(id) }
                                }
                            }
                        }) { Text(if (done) "Acknowledged" else if (busy) "Sending…" else "Acknowledge") }
                    }
                }
            }
            item { NotificationPanel(screen) }
        }
    }
}

@Composable
fun LanguageChoice(language: String, change: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(palette.surfaceVariant, fieldShape)
        .padding(4.dp).selectableGroup()) {
        listOf("en" to "English", "hi" to "हिन्दी", "ne" to "नेपाली").forEach { (code, title) ->
            val selected = language == code
            Box(Modifier.weight(1f).clip(fieldShape)
                .background(if (selected) palette.primary else palette.surfaceVariant)
                .selectable(selected, role = Role.RadioButton) { change(code) }
                .heightIn(min = 48.dp).padding(5.dp), contentAlignment = Alignment.Center) {
                Text(title, style = type.labelLarge,
                    color = if (selected) palette.onPrimary else palette.onSurfaceVariant)
            }
        }
    }
}
