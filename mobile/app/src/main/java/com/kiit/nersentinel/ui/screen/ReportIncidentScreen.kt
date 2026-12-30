package com.kiit.nersentinel.ui.screen

import android.Manifest
import android.content.pm.PackageManager.PERMISSION_GRANTED
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.ui.components.*
import com.kiit.nersentinel.ui.theme.*
import com.kiit.nersentinel.viewmodel.ReportViewModel
import java.util.Locale

@Composable
fun ReportIncidentScreen(vm: ReportViewModel, back: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.locate(app)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) vm.choosePhoto(it.toString())
    }
    ReportForm(vm.draft, back, vm::chooseKind, locate = {
        if (permissions.any { ContextCompat.checkSelfPermission(app, it) == PERMISSION_GRANTED }) vm.locate(app)
        else permission.launch(permissions)
    }, addPhoto = { gallery.launch(arrayOf("image/jpeg", "image/png")) },
        removePhoto = { vm.choosePhoto(null) }, save = { vm.submit(app) })
}

@Composable
fun ReportForm(input: ReportDraft, back: () -> Unit, select: (String) -> Unit,
               locate: () -> Unit, addPhoto: () -> Unit, removePhoto: () -> Unit, save: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Stack fields on tall tablets so the last control stays close to Submit.
        val wide = maxWidth >= 600.dp
        val split = wide && maxHeight < 890.dp
        val roomy = wide && !split
        Column(Modifier.fillMaxSize()) {
            PageHeader("Report an Incident", back, "Field report · Works offline")
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
                Row(Modifier.fillMaxWidth().background(palette.tertiaryContainer, fieldShape).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Symbol(Mark.Info, 20.dp, palette.onTertiaryContainer)
                    Text("Report only from a safe place. This does not call emergency services.",
                        style = if (roomy) type.bodyMedium else type.bodySmall, color = palette.onTertiaryContainer)
                }
                if (split) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(Modifier.weight(1f)) { IncidentTypes(input, select) }
                        Column(Modifier.weight(1f)) { Attachments(input, locate, addPhoto, removePhoto) }
                    }
                } else {
                    if (roomy) Spacer(Modifier.height(12.dp))
                    IncidentTypes(input, select, roomy)
                    if (roomy) Spacer(Modifier.height(12.dp))
                    Attachments(input, locate, addPhoto, removePhoto)
                }
            }
            Surface(color = palette.surface, shadowElevation = 5.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(input.error ?: input.prompt, Modifier.fillMaxWidth(), style = type.bodySmall,
                        color = if (input.error == null) palette.onSurfaceVariant else palette.error,
                        textAlign = TextAlign.Center)
                    PrimaryAction(if (input.saving) "Saving…" else "Submit report", input.ready, save)
                }
            }
        }
    }
}

@Composable
private fun IncidentTypes(input: ReportDraft, select: (String) -> Unit, roomy: Boolean = false) {
    SectionTitle(Mark.Warning, "What happened?", "Choose the closest incident type.")
    Panel(Modifier.selectableGroup()) {
        incidentKinds.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = if (roomy) 74.dp else 54.dp))
            IncidentOption(item, input.kind == item.code, !input.saving, roomy) { select(item.code) }
        }
    }
}

@Composable
private fun Attachments(input: ReportDraft, locate: () -> Unit, addPhoto: () -> Unit, removePhoto: () -> Unit) {
    SectionTitle(Mark.Pin, "Incident location", "Add a location from a safe place.")
    val fix = input.position
    FieldButton(Mark.Pin, when {
        input.locating -> "Finding location…"
        fix != null -> "Update location"
        else -> "Use current location"
    }, fix?.let {
        String.format(Locale.US, "%.5f, %.5f", it.lat, it.lng) +
            (it.accuracy?.let { metres -> "   ±$metres m" } ?: "")
    } ?: "Your location will be shared with this report.",
        !input.saving && !input.locating, locate)
    input.locatingError?.let {
        Text(it, Modifier.padding(top = 6.dp), style = type.bodyMedium, color = palette.error)
    }
    SectionTitle(Mark.Photo, "Photo evidence", "Optional attachment")
    if (input.photo != null) {
        Box {
            AsyncImage(input.photo, "Selected incident photo", Modifier.fillMaxWidth().height(180.dp)
                .clip(panelShape).background(palette.surfaceVariant), contentScale = ContentScale.Fit)
            if (!input.saving) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                CircleAction(Mark.Close, "Remove photo", removePhoto)
            }
        }
        TextButton(onClick = addPhoto, enabled = !input.saving) { Text("Replace photo") }
    } else {
        FieldButton(Mark.Photo, "Attach a photo", "Optional · JPEG or PNG, up to 10 MB",
            !input.saving, addPhoto)
    }
}

@Composable
private fun FieldButton(icon: Mark, title: String, hint: String, enabled: Boolean, action: () -> Unit) {
    Surface(onClick = action, enabled = enabled, color = palette.surface, shape = panelShape,
        border = BorderStroke(1.dp, palette.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = type.titleMedium)
                Hint(hint)
            }
            Symbol(Mark.Next, 18.dp, palette.primary)
        }
    }
}

@Composable
fun ReportReceipt(report: IncidentReport, done: () -> Unit, history: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(36.dp))
        Box(Modifier.size(84.dp).background(palette.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Symbol(Mark.Check, 44.dp, palette.onPrimaryContainer)
        }
        Text("Report saved", style = type.headlineMedium)
        val message = when (report.delivery()) {
            Delivery.Queued -> "Your report is stored on this device. It will upload when connected."
            Delivery.Sent -> "Your report has reached the server and is ready for review."
            Delivery.Failed -> "Your report is on this device. Open My reports to retry the upload."
        }
        Text(message, color = palette.onSurfaceVariant, textAlign = TextAlign.Center)
        Panel { ReportLine(report, history) }
        Button(onClick = done, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = fieldShape) {
            Text("Back to home")
        }
        TextButton(onClick = history) { Text("View my reports") }
    }
}
