package com.kiit.nersentinel.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HomeHeader(feed.rows.isNotEmpty(), inbox)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
            IncidentAction(report)
            Spacer(Modifier.height(22.dp))
            Heading("Pilot alerts", "View all", inbox)
            NoticeSummary(feed, language, inbox)
            Spacer(Modifier.height(14.dp))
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
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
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
        Himalaya(Modifier.fillMaxWidth().height(48.dp).background(header))
    }
}

@Composable
private fun IncidentAction(onClick: () -> Unit) {
    Surface(onClick = onClick, color = Beacon, contentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { role = Role.Button }) {
        Row(Modifier.heightIn(min = 94.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                Symbol(Mark.Beacon, 28.dp, Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Report an Incident", style = type.titleLarge)
                Text("Works offline", style = type.bodySmall, color = Color.White)
            }
            Symbol(Mark.Forward, 22.dp, Color.White)
        }
    }
}
