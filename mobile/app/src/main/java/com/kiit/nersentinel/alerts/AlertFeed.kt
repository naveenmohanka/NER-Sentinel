package com.kiit.nersentinel.alerts

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kiit.nersentinel.network.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException

enum class InboxState { Loading, Current, SignIn, Unavailable }

data class AlertFeed(val state: InboxState = InboxState.Loading, val rows: List<InboxAlert> = emptyList()) {
    val heading get() = when (state) {
        InboxState.Loading -> "Checking for notices…"
        InboxState.SignIn -> "Session required"
        InboxState.Unavailable -> "Alerts unavailable"
        InboxState.Current -> when (rows.size) {
            0 -> "No active notices"
            1 -> "1 active notice"
            else -> "${rows.size} active notices"
        }
    }
    val detail get() = when (state) {
        InboxState.Loading -> "Contacting the alert service."
        InboxState.SignIn -> "Check your connection session to view pilot notices."
        InboxState.Unavailable -> "Couldn’t reach the service. Check your connection and retry."
        InboxState.Current -> "Approved notices for all pilot zones appear here."
    }
}

fun List<InboxAlert>.activeAt(time: Long) = filter { it.expiresAt > time }.sortedBy { it.expiresAt }

fun InboxAlert.message(language: String): String =
    messages[language]?.takeIf { it.isNotBlank() } ?: messages["en"].orEmpty()

// Only one foreground subscription, shared by the home summary and inbox.
// Recheck expiry locally even when a new request is slow.
@Composable
fun rememberFeed(refresh: Int): AlertFeed {
    val owner = LocalLifecycleOwner.current
    var feed by remember { mutableStateOf(AlertFeed()) }
    LaunchedEffect(owner, refresh) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            feed = AlertFeed()
            while (true) {
                feed = try {
                    AlertFeed(InboxState.Current, ApiClient.alerts.inbox().activeAt(System.currentTimeMillis()))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val blocked = e is HttpException && e.code() in listOf(401, 403)
                    AlertFeed(if (blocked) InboxState.SignIn else InboxState.Unavailable)
                }
                delay(15_000)
            }
        }
    }
    LaunchedEffect(feed.rows) {
        val next = feed.rows.firstOrNull()?.expiresAt ?: return@LaunchedEffect
        delay((next - System.currentTimeMillis()).coerceAtLeast(0))
        feed = feed.copy(rows = feed.rows.activeAt(System.currentTimeMillis()))
    }
    return feed
}
