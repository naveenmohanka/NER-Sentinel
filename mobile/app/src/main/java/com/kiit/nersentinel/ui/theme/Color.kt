package com.kiit.nersentinel.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Reserve saturated red for the main action and errors.
val Beacon = Color(0xFFCB2826)
val BeaconBright = Color(0xFFE73529)
val BeaconDeep = Color(0xFFBB1925)

val night: Boolean
    @Composable get() = MaterialTheme.colorScheme.surface.luminance() < .4f

val palette
    @Composable get() = MaterialTheme.colorScheme

val type
    @Composable get() = MaterialTheme.typography
