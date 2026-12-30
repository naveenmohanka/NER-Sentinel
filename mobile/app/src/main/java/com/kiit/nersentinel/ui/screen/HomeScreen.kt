package com.kiit.nersentinel.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.alerts.AlertFeed
import com.kiit.nersentinel.alerts.InboxState
import com.kiit.nersentinel.alerts.message
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.ui.components.*
import com.kiit.nersentinel.ui.theme.*

@Composable
fun HomeScreen(
    reports: List<IncidentReport>, feed: AlertFeed, language: String,
    report: () -> Unit, inbox: () -> Unit, history: () -> Unit,
    inspect: (Long) -> Unit = { history() }
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        HomeHeader(feed.rows.isNotEmpty(), inbox)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(18.dp))
            IncidentAction(report)
            Spacer(Modifier.height(18.dp))
            AlertBrief(feed, language, inbox)
            Spacer(Modifier.height(18.dp))
            Text("Quick access", style = type.titleLarge)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeShortcut(Mark.Bell, "Alerts", "Open inbox", Modifier.weight(1f), inbox)
                HomeShortcut(Mark.Reports, "My reports", "${reports.size} on device", Modifier.weight(1f), history)
            }
            Spacer(Modifier.height(14.dp))
            Spacer(Modifier.height(10.dp))
            Heading("Recent reports", "History", history)
            if (reports.isEmpty()) {
                EmptyPanel(Mark.Reports, "No reports yet",
                    "Reports you save on this device will appear here.")
            } else {
                Panel {
                    reports.take(3).forEachIndexed { index, entry ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ReportLine(entry, { inspect(entry.id) })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Hint("Pilot workspace · Check official local guidance during emergencies.")
        }
    }
}

@Composable
private fun HomeHeader(hasAlerts: Boolean, inbox: () -> Unit) {
    val header = Color(0xFF102D40)
    Column(Modifier.fillMaxWidth().background(header)) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            SentinelCrest()
            Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
                Text("NER Sentinel", color = Color.White, style = type.headlineSmall)
                Text("Disaster intelligence", color = Color(0xFFB7DEDA), style = type.bodySmall)
            }
            Box {
                CircleAction(Mark.Bell, "Open alert inbox", inbox)
                if (hasAlerts) Box(Modifier.align(Alignment.TopEnd).padding(4.dp)
                    .size(10.dp).background(Beacon, RoundedCornerShape(50)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(Color(0xFFFFC15C), RoundedCornerShape(50)))
            Text("  FIELD DASHBOARD", color = Color(0xFFFFD08A), style = type.labelMedium)
        }
        Himalaya(Modifier.fillMaxWidth().height(72.dp).background(header))
    }
}

@Composable
private fun IncidentAction(onClick: () -> Unit) {
    Surface(onClick = onClick, color = Beacon, contentColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { role = Role.Button }) {
        Row(Modifier.background(Brush.horizontalGradient(listOf(Color(0xFFAD1026), Color(0xFFD8232D))))
            .heightIn(min = 112.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                Symbol(Mark.Beacon, 30.dp, Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Report an Incident", style = type.headlineSmall, color = Color.White)
                Text("Works offline · Tap to start", style = type.bodySmall, color = Color.White)
            }
            Symbol(Mark.Forward, 22.dp, Color.White)
        }
    }
}

@Composable
private fun AlertBrief(feed: AlertFeed, language: String, open: () -> Unit) {
    val notice = feed.rows.firstOrNull()
    val accent = when {
        notice != null -> Color(0xFFFFB547)
        feed.state == InboxState.Unavailable || feed.state == InboxState.SignIn -> Color(0xFFFFB547)
        else -> Color(0xFF62D9C3)
    }
    Surface(onClick = open, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = Color(0xFF15364A), contentColor = Color.White) {
        Row(Modifier.height(IntrinsicSize.Min).heightIn(min = 96.dp)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.weight(1f).padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("PILOT ALERTS", color = accent, style = type.labelSmall)
                Text(feed.heading, color = Color.White, style = type.titleLarge)
                Text(notice?.message(language) ?: feed.detail, color = Color(0xFFD5E8F0),
                    style = type.bodySmall, maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Box(Modifier.padding(end = 14.dp).align(Alignment.CenterVertically)) {
                Symbol(Mark.Next, 20.dp, accent)
            }
        }
    }
}

@Composable
private fun HomeShortcut(icon: Mark, title: String, detail: String, modifier: Modifier, action: () -> Unit) {
    val fill = if (icon == Mark.Bell) Color(0xFF075D62) else Color(0xFF234E73)
    Surface(onClick = action, modifier = modifier, color = fill,
        contentColor = Color.White, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(38.dp).background(Color.White.copy(alpha = .17f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center) { Symbol(icon, 23.dp, Color.White) }
            Spacer(Modifier.height(3.dp))
            Text(title, style = type.titleMedium, color = Color.White)
            Text(detail, style = type.bodySmall, color = Color(0xFFE1F2F6))
        }
    }
}
