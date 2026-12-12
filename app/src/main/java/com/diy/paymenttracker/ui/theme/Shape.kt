package com.diy.paymenttracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** DESIGN.md radii: sm 10, md 16, lg 20, xl 28, full. */
object LedgerShapes {
    val Sm = RoundedCornerShape(10.dp)
    val Md = RoundedCornerShape(16.dp)
    val Lg = RoundedCornerShape(20.dp)
    val Xl = RoundedCornerShape(28.dp)
    val Full = RoundedCornerShape(50)
    val IconTile = RoundedCornerShape(14.dp)
    val HeaderBottom = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    val SheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

internal val LedgerMaterialShapes = Shapes(
    extraSmall = LedgerShapes.Sm,
    small = LedgerShapes.Md,
    medium = LedgerShapes.Md,
    large = LedgerShapes.Lg,
    extraLarge = LedgerShapes.Xl,
)
