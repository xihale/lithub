package com.lithub.android.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val LitHubCardShape = RoundedCornerShape(14.dp)
val LitHubCodeShape = RoundedCornerShape(10.dp)
val LitHubControlShape = RoundedCornerShape(8.dp)
val LitHubMenuShape = RoundedCornerShape(14.dp)
val LitHubDialogShape = RoundedCornerShape(14.dp)
val LitHubSheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
val LitHubPillShape = CircleShape

val LitHubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)
