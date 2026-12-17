package com.lithub.android.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val LitHubShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),     // Buttons & connected segments
    medium = RoundedCornerShape(10.dp),   // Code & diff recessed wells
    large = RoundedCornerShape(14.dp),    // Grouped cards (Things 3)
    extraLarge = RoundedCornerShape(18.dp), // Soft squircle FAB / bottom sheets
)
