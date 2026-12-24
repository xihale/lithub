package com.lithub.android.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp

val LitHubCardShape = RectangleShape
val LitHubCodeShape = RectangleShape
val LitHubControlShape = RectangleShape
val LitHubMenuShape = RectangleShape
val LitHubDialogShape = RectangleShape
val LitHubSheetShape = RectangleShape
val LitHubPillShape = CircleShape

val LitHubShapes =
    Shapes(
        extraSmall = RoundedCornerShape(0.dp),
        small = RoundedCornerShape(0.dp),
        medium = RoundedCornerShape(0.dp),
        large = RoundedCornerShape(0.dp),
        extraLarge = RoundedCornerShape(0.dp),
    )
