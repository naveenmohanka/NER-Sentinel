package com.kiit.nersentinel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.ui.theme.*

val panelShape = RoundedCornerShape(20.dp)
val fieldShape = RoundedCornerShape(14.dp)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = panelShape, color = palette.surface,
        border = BorderStroke(1.dp, palette.outlineVariant)) {
        Column(content = content)
    }
}

@Composable
fun IconTile(mark: Mark, tint: Color = palette.primary, fill: Color = palette.secondaryContainer) {
    Box(Modifier.size(44.dp).background(fill, fieldShape), contentAlignment = Alignment.Center) {
        Symbol(mark, 23.dp, tint)
    }
}

@Composable
fun CircleAction(icon: Mark, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.size(48.dp), shape = CircleShape,
        color = palette.surface, border = BorderStroke(1.dp, palette.outlineVariant)) {
        Box(contentAlignment = Alignment.Center) { Symbol(icon, label = label) }
    }
}

@Composable
fun Heading(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = type.titleLarge)
        if (action != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(action, style = type.labelMedium)
                Spacer(Modifier.width(6.dp))
                Symbol(Mark.Forward, 16.dp, palette.primary)
            }
        }
    }
}

@Composable
fun PageHeader(title: String, onBack: () -> Unit, subtitle: String? = null, action: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().background(Color(0xFF102D40))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleAction(Mark.Back, "Go back", onBack)
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, style = type.headlineSmall)
                if (subtitle != null) Text(subtitle, color = Color(0xFFB7DEDA), style = type.bodySmall)
            }
            action()
        }
    }
}

@Composable
fun SectionTitle(icon: Mark, title: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = type.titleMedium)
            Hint(detail)
        }
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = palette.onSurfaceVariant, style = type.bodySmall)
}

@Composable
fun EmptyPanel(icon: Mark, title: String, message: String, button: String? = null, onClick: () -> Unit = {}) {
    Panel {
        Column(Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(icon)
            Text(title, style = type.titleMedium, textAlign = TextAlign.Center)
            Text(message, style = type.bodyMedium, color = palette.onSurfaceVariant, textAlign = TextAlign.Center)
            if (button != null) OutlinedButton(onClick = onClick) { Text(button) }
        }
    }
}

@Composable
fun PrimaryAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled,
        shape = fieldShape, colors = ButtonDefaults.buttonColors(containerColor = Beacon, contentColor = Color.White)) {
        Text(text, style = type.titleMedium, textAlign = TextAlign.Center)
    }
}
