package com.kiit.nersentinel

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.kiit.nersentinel.alerts.*
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.ui.*
import com.kiit.nersentinel.ui.components.SettingsScreen
import com.kiit.nersentinel.ui.screen.*
import com.kiit.nersentinel.ui.theme.NERSentinelTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-port-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldScreensTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val sample = IncidentReport(1, "sample", 27.3314, 88.6138, "road_blockage",
        timestamp = 1789506000000L)
    private val rows = listOf(sample, sample.copy(id = 2, reportType = "crack_spotted",
        timestamp = sample.timestamp - 3720000, offlineSynced = true),
        sample.copy(id = 3, reportType = "slope_movement", timestamp = sample.timestamp - 90000000,
            syncError = "HTTP 401"))
    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        ui.setContent {
            NERSentinelTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
            }
        }
    }
    private fun capture(name: String) {
        val dir = File("build/reports/field-screens").apply { mkdirs() }
        val activity = ui.activity
        val bitmap = ui.runOnIdle {
            val view = activity.findViewById<View>(android.R.id.content)
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                view.draw(Canvas(it))
            }
        }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun firstTapOpensReportingWhenOffline() {
        var tapped = false
        show {
            Column {
                Box(Modifier.weight(1f)) {
                    HomeScreen(rows, AlertFeed(InboxState.Unavailable), "en", { tapped = true }, {}, {})
                }
                BottomTabs(Page.Home) {}
            }
        }
        ui.onNodeWithText("Alerts unavailable").assertIsDisplayed()
        capture("home")
        ui.onNodeWithText("Report an Incident").assertIsDisplayed().performClick()
        ui.runOnIdle { assertTrue(tapped) }
    }

    @Test fun choosingTypeAloneDoesNotAllowSending() {
        var state by mutableStateOf(ReportDraft())
        show {
            ReportForm(state, {}, { state = state.copy(kind = it) },
                { state = state.copy(position = Position(27.0, 88.0, 12)) }, {}, {}, {})
        }
        ui.onNodeWithText("Road blockage").performClick()
        ui.onNodeWithText("Submit report").assertIsNotEnabled()
        capture("report")
        ui.onNodeWithText("Use current location").performScrollTo().performClick()
        ui.onNodeWithText("Submit report").assertIsEnabled()
    }

    @Test fun failedFilterOffersRetry() {
        var retried = 0L
        show {
            Column {
                Box(Modifier.weight(1f)) { ReportHistory(rows, {}, {}, { retried = it }, {}) }
                BottomTabs(Page.History) {}
            }
        }
        ui.onNodeWithText("Slope movement").performClick()
        ui.waitForIdle()
        capture("history")
        ui.onNodeWithText("Retry sync").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(3L, retried) }
        ui.onAllNodesWithText("Failed")[0].performClick()
        ui.onNodeWithText("Road blockage").assertDoesNotExist()
    }

    @Test fun noticeCanChangeLanguage() {
        val notice = InboxAlert("demo", "ZONE-A", 1789506000000L,
            mapOf("en" to "Test notice for the pilot zone.", "hi" to "परीक्षण सूचना"))
        var code by mutableStateOf("en")
        show {
            Column {
                Box(Modifier.weight(1f)) {
                    AlertInbox(AlertFeed(InboxState.Current, listOf(notice)), code, { code = it }, {}, {}, {})
                }
                BottomTabs(Page.Alerts) {}
            }
        }
        ui.onNodeWithText("हिन्दी").performClick()
        ui.onNodeWithText("परीक्षण सूचना").assertIsDisplayed()
        capture("alerts")
    }

    @Test fun sessionHiddenByDefault() {
        show {
            Column {
                Box(Modifier.weight(1f)) { SettingsScreen({}, "en", {}) }
                BottomTabs(Page.Settings) {}
            }
        }
        ui.onNodeWithText("Access token").assertDoesNotExist()
        capture("settings")
        ui.onNodeWithText("Connection session").performClick()
        ui.onNodeWithText("Access token").assertExists()
    }

    @Test @Config(qualifiers = "w320dp-h640dp-port-xhdpi")
    fun compactHomeInDarkMode() {
        show(true) {
            Column {
                Box(Modifier.weight(1f)) { HomeScreen(emptyList(), AlertFeed(InboxState.Current), "en", {}, {}, {}) }
                BottomTabs(Page.Home) {}
            }
        }
        ui.onNodeWithText("Report an Incident").assertIsDisplayed()
        capture("compact-night")
    }

    @Test @Config(qualifiers = "w700dp-h980dp-port-xhdpi")
    fun wideFormKeepsTheLocationActionVisible() {
        show {
            ReportForm(ReportDraft(kind = "crack_spotted", position = Position(27.3314, 88.6138, 12)),
                {}, {}, {}, {}, {}, {})
        }
        ui.onNodeWithText("Update location").assertIsDisplayed()
        ui.onNodeWithText("Submit report").assertIsEnabled()
        capture("tablet-report")
    }

    @Test @Config(qualifiers = "w700dp-h980dp-port-xhdpi")
    fun tabletHomeKeepsReportingAheadOfActiveNotices() {
        val notice = InboxAlert("test", "Test zone", 1789506000000L,
            mapOf("en" to "Pilot exercise. Road blockage reported in the test zone."))
        show {
            Column {
                Box(Modifier.weight(1f)) {
                    HomeScreen(rows, AlertFeed(InboxState.Current, listOf(notice)), "en", {}, {}, {})
                }
                BottomTabs(Page.Home) {}
            }
        }
        ui.onNodeWithText("Report an Incident").assertIsDisplayed()
        ui.onNodeWithText("1 active notice").assertIsDisplayed()
        capture("tablet-home")
    }

    @Test @Config(qualifiers = "w700dp-h540dp-land-xhdpi")
    fun landscapeKeepsBothInputsAvailableWithoutScrolling() {
        show { ReportForm(ReportDraft(), {}, {}, {}, {}, {}, {}) }
        ui.onNodeWithText("Road blockage").assertIsDisplayed()
        ui.onNodeWithText("Use current location").assertIsDisplayed()
        capture("landscape-report")
    }

    @Test @Config(qualifiers = "w360dp-h780dp-port-xhdpi")
    fun recentItemOpensThatReportOnANarrowPhone() {
        var opened = 0L
        show(true) {
            Column {
                Box(Modifier.weight(1f)) {
                    HomeScreen(rows.take(2), AlertFeed(InboxState.Current), "en", {}, {}, {}, { opened = it })
                }
                BottomTabs(Page.Home) {}
            }
        }
        capture("home-night")
        ui.onNodeWithText("Crack spotted").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(2L, opened) }
    }

    @Test fun savedReportShowsQueuedInsteadOfClaimingDelivery() {
        var history = false
        show { ReportReceipt(sample, {}, { history = true }) }
        ui.onNodeWithText("Queued").assertIsDisplayed()
        capture("saved")
        ui.onNodeWithText("View my reports").performClick()
        ui.runOnIdle { assertTrue(history) }
    }
}
