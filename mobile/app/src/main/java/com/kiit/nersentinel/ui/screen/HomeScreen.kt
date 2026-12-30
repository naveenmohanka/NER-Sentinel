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
import com.kiit.nersentinel.alerts.NoticeSummary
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
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeShortcut(Mark.Bell, "Alerts", "Open inbox", Modifier.weight(1f), inbox)
                HomeShortcut(Mark.Reports, "My reports", "${reports.size} on device", Modifier.weight(1f), history)
            }
            Spacer(Modifier.height(16.dp))
            Heading("Pilot alerts", "View all", inbox)
            NoticeSummary(feed, language, inbox)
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
    val header = Color(0xFF123D42)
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
        Text("Field dashboard", Modifier.padding(start = 18.dp, top = 14.dp),
            color = Color(0xFFB7DEDA), style = type.labelLarge)
        Himalaya(Modifier.fillMaxWidth().height(72.dp).background(header))
    }
}

@Composable
private fun IncidentAction(onClick: () -> Unit) {
    Surface(onClick = onClick, color = Beacon, contentColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { role = Role.Button }) {
        Row(Modifier.background(Brush.horizontalGradient(listOf(BeaconDeep, BeaconBright)))
            .heightIn(min = 104.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                Symbol(Mark.Beacon, 30.dp, Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Report an Incident", style = type.titleLarge)
                Text("Works offline", style = type.bodySmall, color = Color.White)
            }
            Symbol(Mark.Forward, 22.dp, Color.White)
        }
    }
}

@Composable
private fun HomeShortcut(icon: Mark, title: String, detail: String, modifier: Modifier, action: () -> Unit) {
    Surface(onClick = action, modifier = modifier, color = palette.secondaryContainer,
        contentColor = palette.onSecondaryContainer, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Symbol(icon, 24.dp, palette.primary)
            Spacer(Modifier.height(2.dp))
            Text(title, style = type.titleMedium)
            Text(detail, style = type.bodySmall)
        }
    }
}
