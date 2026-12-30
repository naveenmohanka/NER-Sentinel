package com.kiit.nersentinel.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun face(size: Int, leading: Int, weight: Int, spacing: Double = 0.0) = TextStyle(
    fontSize = size.sp, lineHeight = leading.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.sp
)

val Typography = Typography(
    headlineMedium = face(28, 34, 750, -.7),
    headlineSmall = face(24, 30, 700, -.5),
    titleLarge = face(20, 26, 700, -.35),
    titleMedium = face(16, 22, 650, -.15),
    titleSmall = face(15, 20, 600),
    bodyLarge = face(16, 24, 400),
    bodyMedium = face(14, 20, 400),
    bodySmall = face(13, 18, 400),
    labelLarge = face(15, 20, 650),
    labelMedium = face(13, 18, 600),
    labelSmall = face(12, 16, 600, .1)
)
