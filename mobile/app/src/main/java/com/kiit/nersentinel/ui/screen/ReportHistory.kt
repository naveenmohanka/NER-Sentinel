package com.kiit.nersentinel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.ui.components.*
import com.kiit.nersentinel.ui.theme.*
import java.text.DateFormat
import java.util.Date

internal fun reportDate(time: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))

@Composable
fun ReportHistory(
    reports: List<IncidentReport>, onBack: () -> Unit, newReport: () -> Unit,
    retry: (Long) -> Unit, openSettings: () -> Unit, initialReport: Long? = null
) {
    var filter by rememberSaveable { mutableStateOf<Delivery?>(null) }
    var expanded by rememberSaveable { mutableStateOf(initialReport) }
    val list = rememberLazyListState()
    val rows = remember(reports, filter) { reports.filter { filter == null || it.delivery() == filter } }
    var jumpTo by rememberSaveable { mutableStateOf(initialReport) }
    LaunchedEffect(jumpTo, rows) {
        val target = jumpTo ?: return@LaunchedEffect
        val index = rows.indexOfFirst { it.id == target }
        if (index >= 0) {
            list.scrollToItem(index + 1)
            jumpTo = null
        }
    }
    Column(Modifier.fillMaxSize()) {
        PageHeader("My reports", onBack, "Track your field reports") { CircleAction(Mark.Plus, "Report an incident", newReport) }
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(null) + Delivery.entries).forEach { choice ->
                FilterChip(selected = filter == choice, onClick = { filter = choice; expanded = null },
                    label = { Text(choice?.label ?: "All (${reports.size})") },
                    shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth().background(palette.secondaryContainer, fieldShape).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Symbol(Mark.Info, 22.dp, palette.primary)
                    Text("Reports saved on this device. Sent means received by the server; review is separate.",
                        Modifier.weight(1f), style = type.bodySmall, color = palette.onSecondaryContainer)
                }
            }
            if (rows.isEmpty()) item {
                if (filter == null) EmptyPanel(Mark.Reports, "No reports yet",
                    "Save a report to track it here.", "Report an incident", newReport)
                else EmptyPanel(Mark.Check, "No matching reports", "Try another filter.",
                    "Show all") { filter = null }
            }
            items(rows, key = { it.id }) { entry ->
                val visible = expanded == entry.id
                Panel {
                    ReportLine(entry, { expanded = if (visible) null else entry.id }, visible)
                    AnimatedVisibility(visible) {
                        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider()
                            Text("Location   %.5f, %.5f".format(java.util.Locale.US, entry.lat, entry.lng),
                                style = type.bodyMedium)
                            entry.imageUri?.let {
                                AsyncImage(it, "Attached photo", Modifier.fillMaxWidth().height(180.dp)
                                    .clip(fieldShape), contentScale = ContentScale.Fit)
                            }
                            when (entry.delivery()) {
                                Delivery.Sent -> Hint("Uploaded to the server.")
                                Delivery.Queued -> Hint("Saved on this device. Sync retries automatically when connected.")
                                Delivery.Failed -> {
                                    Text("Sync failed (${entry.syncError}). Your copy is safe on this device.",
                                        color = palette.error, style = type.bodyMedium)
                                    if (entry.syncError in setOf("HTTP 401", "HTTP 403")) {
                                        Hint("Sign in again or set an access token to retry reports blocked by authentication.")
                                        TextButton(onClick = openSettings) { Text("Check connection session") }
                                    }
                                    OutlinedButton(onClick = { retry(entry.id) }) { Text("Retry sync") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportLine(entry: IncidentReport, click: () -> Unit, expanded: Boolean? = null) {
    val kind = incidentKinds.find { it.code == entry.reportType }
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = click)) {
        val stack = maxWidth < 325.dp || scale > 1.15f
        Row(Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(kind?.symbol ?: Mark.Pin)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(kind?.title ?: entry.reportType.replace('_', ' '), style = type.titleSmall)
                Hint(reportDate(entry.timestamp))
                if (stack) {
                    Spacer(Modifier.height(2.dp))
                    StatusPill(entry.delivery())
                }
            }
            if (!stack) StatusPill(entry.delivery())
            if (expanded != null) Symbol(if (expanded) Mark.Up else Mark.Down, 16.dp, palette.onSurfaceVariant)
        }
    }
}

@Composable
fun StatusPill(status: Delivery) {
    val (fill, ink) = when (status) {
        Delivery.Queued -> palette.tertiaryContainer to palette.onTertiaryContainer
        Delivery.Sent -> palette.primaryContainer to palette.onPrimaryContainer
        Delivery.Failed -> palette.errorContainer to palette.onErrorContainer
    }
    Row(Modifier.background(fill, CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Symbol(when (status) {
            Delivery.Queued -> Mark.Clock
            Delivery.Sent -> Mark.Check
            Delivery.Failed -> Mark.Warning
        }, 14.dp, ink)
        Text(status.label, style = type.labelSmall, color = ink)
    }
}
