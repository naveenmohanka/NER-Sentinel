package com.kiit.nersentinel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.ui.theme.palette

enum class Mark(data: String) {
    Home("M3 10L12 2.8L21 10V19Q21 21 19 21H15V14H9V21H5Q3 21 3 19Z"),
    Bell("M3 18Q6 15 6 11V9A6 6 0 1 1 18 9V11Q18 15 21 18ZM10 21Q12 23 14 21M12 2V3"),
    Reports("M9 5H6Q4 5 4 7V20Q4 22 6 22H18Q20 22 20 20V7Q20 5 18 5H15M9 3H15V7H9ZM8 12H16M8 16H14"),
    Settings("M3 6H7M11 6H21M3 12H13M17 12H21M3 18H6M10 18H21M7 6a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M13 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M6 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0"),
    Beacon("M4 17H20Q22 17 22 19V21H2V19Q2 17 4 17ZM5 17L6 11C7 4 17 4 18 11L19 17M9 13Q9 10 11 10M12 1V3M2 4L4 6M22 4L20 6M1 11H2M22 11H23"),
    Mountain("M2 20L10 5L15 14L17.5 10L23 20ZM6.5 12L9 13.5L11 11L14 13"),
    Back("M20 12H4M11 5L4 12L11 19"),
    Forward("M4 12H20M13 5L20 12L13 19"),
    Next("M9 6L15 12L9 18"),
    Down("M6 9L12 15L18 9"),
    Up("M6 15L12 9L18 15"),
    Check("M4 12L9.5 17.5L20 6.5"),
    Close("M5 5L19 19M5 19L19 5"),
    Plus("M4 12H20M12 4V20"),
    Refresh("M20 9A8.5 8.5 0 1 0 20 15M20 4V9H15"),
    Clock("M12 2A10 10 0 1 0 12 22A10 10 0 1 0 12 2M12 6V12L16 14"),
    Warning("M10.3 4Q12 1 13.7 4L22 18Q23 21 20 21H4Q1 21 2 18ZM12 9V14M12 17V17.2"),
    CloudOff("M3 3L21 21M6.5 7Q5 8 5 11C0 12 1 18 6 18H17M10 5Q16 3 18 10Q23 11 21.5 16"),
    Pin("M19.5 10C19.5 15 12 22 12 22S4.5 15 4.5 10A7.5 7.5 0 1 1 19.5 10ZM9.5 10a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0"),
    Photo("M5 3H19Q21 3 21 5V19Q21 21 19 21H5Q3 21 3 19V5Q3 3 5 3ZM3 17L9 11L15 17L18 14L21 17M14 8a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0 -3 0"),
    Lock("M6 10H18Q20 10 20 12V19Q20 21 18 21H6Q4 21 4 19V12Q4 10 6 10ZM7 10V7A5 5 0 1 1 17 7V10M12 14V17"),
    Crack("M8 3L3 21M16 3L21 21M12 3L10 10H14L11 16L14 18L13 21"),
    Slope("M2 15L12 5H21M2 20L13 10H21M20 14L14 20M14 16V20H18"),
    Slide("M2 18L11 4L16 12M2 21H22M14 15L17 14L18 17H14ZM20 11L22 12M9 7L11 10L13 8"),
    Road("M4 13V21M20 13V21M2 7H22V13H2ZM5 13L9 7M12 13L16 7M4 3V4M20 3V4M2 21H6M18 21H22"),
    Offline("M5 18C0 18 0 10 5 10C6 2 17 2 18 10C24 10 24 18 19 18M8 16L11 19L16 13"),
    Info("M12 2A10 10 0 1 0 12 22A10 10 0 1 0 12 2M12 11V17M12 7V7.2");
    val path = PathParser().parsePathString(data).toPath()
}

@Composable
fun Symbol(mark: Mark, size: Dp = 22.dp, tint: Color = palette.onSurface, label: String? = null) {
    Canvas(Modifier.size(size).then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)) {
        val factor = this.size.width / 24f
        scale(factor, factor, androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(mark.path, tint, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
