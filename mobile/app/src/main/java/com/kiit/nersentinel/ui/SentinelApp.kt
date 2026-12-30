package com.kiit.nersentinel.ui

import android.content.Context
import com.kiit.nersentinel.BuildConfig
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kiit.nersentinel.alerts.*
import com.kiit.nersentinel.data.local.DatabaseProvider
import com.kiit.nersentinel.data.repository.IncidentRepository
import com.kiit.nersentinel.ui.components.*
import com.kiit.nersentinel.ui.screen.*
import com.kiit.nersentinel.ui.theme.*
import com.kiit.nersentinel.viewmodel.*

internal enum class Page(val label: String, val icon: Mark) {
    Home("Home", Mark.Home), Alerts("Alerts", Mark.Bell), History("My reports", Mark.Reports),
    Settings("Settings", Mark.Settings), Form("Report", Mark.Beacon)
}

@Composable
fun SentinelApp(inboxRequested: Boolean, consumed: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val factory = remember { ReportViewModelFactory(IncidentRepository(DatabaseProvider.getDatabase(app).incidentDao())) }
    val vm: ReportViewModel = viewModel(factory = factory)
    val reports by vm.reports.collectAsState()
    val prefs = remember { app.getSharedPreferences("sentinel_preferences", Context.MODE_PRIVATE) }
    var language by remember { mutableStateOf(prefs.getString("language", "en") ?: "en") }
    val setLanguage: (String) -> Unit = {
        language = it
        prefs.edit().putString("language", it).apply()
    }
    var page by rememberSaveable { mutableStateOf(Page.Home) }
    var previous by rememberSaveable { mutableStateOf(Page.Home) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val screens = rememberSaveableStateHolder()
    val form = page == Page.Form
    val feed = if (page == Page.Home || page == Page.Alerts) rememberFeed(refresh) else AlertFeed()
    fun go(next: Page) {
        previous = page
        page = next
    }
    fun openHistory(id: Long? = null) {
        detailId = id
        screens.removeState(Page.History)
        go(Page.History)
    }
    fun finish(next: Page) {
        detailId = null
        vm.reset()
        screens.removeState(Page.Form)
        screens.removeState(next)
        go(next)
    }
    fun back() {
        when {
            form && vm.draft.saving -> Unit
            form && vm.receipt != null -> finish(Page.Home)
            form && vm.draft.hasContent -> discard = true
            form -> finish(previous.takeIf { it == Page.History } ?: Page.Home)
            else -> go(Page.Home)
        }
    }
    LaunchedEffect(inboxRequested) {
        if (inboxRequested) {
            discard = false
            go(Page.Alerts)
            refresh++
            consumed()
        }
    }
    BackHandler(enabled = page != Page.Home) { back() }
    val sky = if (night) Color(0xFF142732) else Color(0xFFE0F3F4)
    Surface(color = palette.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing)
                .background(if (page == Page.Home) sky else palette.background))
            if (BuildConfig.FIELD_TEST) {
                Surface(color = palette.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text("FIELD TEST · Local server only · No live alerts",
                        Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        color = palette.onTertiaryContainer, style = type.labelMedium,
                        textAlign = TextAlign.Center)
                }
            }
            Box(Modifier.widthIn(max = 700.dp).fillMaxWidth().weight(1f)) {
                screens.SaveableStateProvider(page) {
                    when (page) {
                        Page.Home -> HomeScreen(reports, feed, language, { go(Page.Form) },
                            { go(Page.Alerts) }, { openHistory() }, { openHistory(it) })
                        Page.Alerts -> AlertInbox(feed, language, setLanguage, ::back, { refresh++ }) { go(Page.Settings) }
                        Page.Settings -> SettingsScreen(::back, language, setLanguage)
                        Page.History -> ReportHistory(reports, ::back, { go(Page.Form) },
                            { vm.retryReport(app, it) }, { go(Page.Settings) }, detailId)
                        Page.Form -> {
                            val saved = vm.receipt
                            if (saved == null) ReportIncidentScreen(vm, ::back)
                            else ReportReceipt(reports.find { it.clientReportId == saved.clientReportId } ?: saved,
                                { finish(Page.Home) }, { finish(Page.History) })
                        }
                    }
                }
            }
            if (!form) BottomTabs(page) { go(it) }
            Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(if (form) palette.background else palette.surface))
        }
    }
    if (discard) {
        AlertDialog(onDismissRequest = { discard = false }, title = { Text("Discard report?") },
            text = { Text("Your unsaved selection, location and photo will be cleared from this form.") },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep editing") } },
            confirmButton = { TextButton(onClick = {
                discard = false
                finish(previous.takeIf { it == Page.History } ?: Page.Home)
            }) { Text("Discard", color = palette.error) } })
    }
}

@Composable
internal fun BottomTabs(page: Page, select: (Page) -> Unit) {
    Surface(color = palette.surface, shadowElevation = 5.dp, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center) {
            Row(Modifier.widthIn(max = 700.dp).fillMaxWidth().selectableGroup()
                .padding(horizontal = 4.dp, vertical = 6.dp)) {
                Page.entries.filter { it != Page.Form }.forEach { tab ->
                    val active = tab == page
                    val ink = if (active) palette.primary else palette.onSurfaceVariant
                    Column(Modifier.weight(1f).clip(fieldShape)
                        .selectable(active, role = Role.Tab, onClick = { select(tab) }).padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(58.dp, 32.dp)
                            .background(if (active) palette.primaryContainer else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center) { Symbol(tab.icon, 22.dp, ink) }
                        Spacer(Modifier.height(3.dp))
                        Text(tab.label, style = type.labelSmall, color = ink, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
