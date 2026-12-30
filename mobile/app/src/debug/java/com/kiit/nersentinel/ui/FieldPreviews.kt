package com.kiit.nersentinel.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.kiit.nersentinel.alerts.*
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.ui.screen.*
import com.kiit.nersentinel.ui.theme.NERSentinelTheme

// Synthetic data is limited to the IDE previews and tests. No network calls.
private val example = IncidentReport(1, "preview", 27.3314, 88.6138,
    "road_blockage", timestamp = 1789506000000L)

@Preview(name = "Phone", widthDp = 393, heightDp = 852, showBackground = true)
@Preview(name = "Tablet", widthDp = 700, heightDp = 960, showBackground = true)
@Composable
private fun HomePreview() {
    NERSentinelTheme(false) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                Box(Modifier.weight(1f)) {
                    HomeScreen(listOf(example, example.copy(id = 2, reportType = "crack_spotted", offlineSynced = true)),
                        AlertFeed(InboxState.Current), "en", {}, {}, {})
                }
                BottomTabs(Page.Home) {}
            }
        }
    }
}

@Preview(name = "Report at night", widthDp = 360, heightDp = 780)
@Composable
private fun ReportPreview() {
    NERSentinelTheme(true) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ReportForm(ReportDraft(kind = "minor_landslide"), {}, {}, {}, {}, {}, {})
        }
    }
}
