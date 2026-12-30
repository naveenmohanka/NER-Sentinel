package com.kiit.nersentinel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.ui.theme.*

data class IncidentKind(val code: String, val title: String, val detail: String, val symbol: Mark)
val incidentKinds = listOf(
    IncidentKind("road_blockage", "Road blockage", "Debris blocking the road", Mark.Road),
    IncidentKind("major_landslide", "Major landslide", "Large section of a slope collapsed", Mark.Mountain),
    IncidentKind("minor_landslide", "Minor landslide", "Small fall of soil or rocks", Mark.Slide),
    IncidentKind("crack_spotted", "Crack spotted", "New cracks on a road or slope", Mark.Crack),
    IncidentKind("slope_movement", "Slope movement", "Ground shifting or sinking", Mark.Slope)
)

@Composable
fun IncidentOption(kind: IncidentKind, chosen: Boolean, enabled: Boolean, roomy: Boolean, select: () -> Unit) {
    val fill = if (chosen) palette.primaryContainer else palette.surface
    Row(Modifier.fillMaxWidth().background(fill)
        .selectable(chosen, enabled = enabled, role = Role.RadioButton, onClick = select)
        .padding(horizontal = 16.dp, vertical = if (roomy) 18.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (roomy) IconTile(kind.symbol, fill = if (chosen) palette.surface else palette.secondaryContainer)
        else Symbol(kind.symbol, 25.dp, palette.primary)
        Column(Modifier.weight(1f)) {
            Text(kind.title, style = type.titleMedium)
            if (roomy) Text(kind.detail, style = type.bodyMedium, color = palette.onSurfaceVariant)
            else Hint(kind.detail)
        }
        Box(Modifier.size(22.dp).then(if (chosen) Modifier.background(palette.primary, CircleShape)
            else Modifier.border(1.5.dp, palette.outline, CircleShape)), contentAlignment = Alignment.Center) {
            if (chosen) Symbol(Mark.Check, 16.dp, palette.onPrimary)
        }
    }
}
