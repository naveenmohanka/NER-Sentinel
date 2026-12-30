package com.kiit.nersentinel.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.alerts.*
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
        Masthead(feed.rows.isNotEmpty(), inbox, report)
        Column(Modifier.padding(horizontal = 18.dp)) {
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
        }
    }
}

@Composable
private fun Masthead(activeAlerts: Boolean, inbox: () -> Unit, report: () -> Unit) {
    val sky = if (night) Color(0xFF142732) else Color(0xFFE0F3F4)
    val horizon = if (night) Color(0xFF375269) else Color(0xFFFFF6DB)
    Column {
        Row(Modifier.fillMaxWidth().background(sky).padding(start = 18.dp, end = 18.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            SentinelCrest()
            Column(Modifier.padding(horizontal = 10.dp).weight(1f)) {
                Text("NER Sentinel", style = type.headlineSmall)
                Hint("Disaster intelligence")
            }
            Box {
                CircleAction(Mark.Bell, "Open alert inbox", inbox)
                if (activeAlerts) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(10.dp)
                    .background(Beacon, RoundedCornerShape(50)))
            }
        }
        val short = LocalConfiguration.current.screenHeightDp < 500
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val height = if (short) 32.dp else maxWidth * .325f
            if (!short) {
                Himalaya(Modifier.fillMaxWidth().height(height)
                    .background(Brush.verticalGradient(listOf(sky, horizon))))
            } else {
                Spacer(Modifier.fillMaxWidth().height(32.dp).background(sky))
            }
            val wide = maxWidth >= 600.dp && !short
            val offset = if (short) 8.dp else height * .75f
            Box(Modifier.padding(start = 18.dp, end = 18.dp, top = offset, bottom = 12.dp)) {
                ReportBanner(report, wide)
            }
        }
    }
}

@Composable
private fun ReportBanner(onClick: () -> Unit, wide: Boolean) {
    val shape = RoundedCornerShape(24.dp)
    Surface(onClick = onClick, color = Beacon, contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().shadow(10.dp, shape, ambientColor = Beacon,
            spotColor = BeaconDeep).semantics(mergeDescendants = true) { role = Role.Button },
        shape = shape) {
        Box(Modifier.background(Brush.linearGradient(listOf(BeaconBright, Beacon, BeaconDeep))),
            contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize().clipToBounds()) {
                for (i in 0..13) {
                    val d = size.minDimension * (.15f + i * .065f)
                    val s = Stroke(.85.dp.toPx())
                    val line = Color.White.copy(alpha = .125f)
                    drawCircle(line, d, Offset(-size.width * .12f, size.height * .15f), style = s)
                    drawCircle(line, d, Offset(size.width * 1.12f, size.height * .93f), style = s)
                }
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = if (wide) 28.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Symbol(Mark.Beacon, if (wide) 46.dp else 36.dp, Color.White)
                Spacer(Modifier.height(6.dp))
                Text("Report an Incident", style = if (wide) type.headlineMedium else type.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Symbol(Mark.Offline, 17.dp, Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Works offline", style = if (wide) type.labelLarge else type.labelMedium)
                }
            }
        }
    }
}
