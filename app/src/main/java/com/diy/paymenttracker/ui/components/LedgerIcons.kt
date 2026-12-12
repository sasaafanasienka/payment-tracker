package com.diy.paymenttracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.diy.paymenttracker.ui.theme.LedgerColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * The few line glyphs the two screens need, drawn on a canvas: DESIGN.md asks for 20dp icons
 * with a 1.8 stroke and rounded ends, and this keeps the app free of an icon dependency.
 */
@Composable
fun ChevronLeftIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.OnPrimary, strokeWidth: Dp = 2.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.62f, size.height * 0.18f), Offset(size.width * 0.34f, size.height * 0.5f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.34f, size.height * 0.5f), Offset(size.width * 0.62f, size.height * 0.82f), stroke, StrokeCap.Round)
    }
}

@Composable
fun ChevronRightIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.OnPrimary, strokeWidth: Dp = 2.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.38f, size.height * 0.18f), Offset(size.width * 0.66f, size.height * 0.5f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.66f, size.height * 0.5f), Offset(size.width * 0.38f, size.height * 0.82f), stroke, StrokeCap.Round)
    }
}

@Composable
fun ChevronDownIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.InkDisabled, strokeWidth: Dp = 2.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.2f, size.height * 0.38f), Offset(size.width * 0.5f, size.height * 0.68f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.5f, size.height * 0.68f), Offset(size.width * 0.8f, size.height * 0.38f), stroke, StrokeCap.Round)
    }
}

@Composable
fun PlusIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.OnPrimary, strokeWidth: Dp = 2.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.5f, size.height * 0.2f), Offset(size.width * 0.5f, size.height * 0.8f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.2f, size.height * 0.5f), Offset(size.width * 0.8f, size.height * 0.5f), stroke, StrokeCap.Round)
    }
}

@Composable
fun CalendarIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.InkSecondary, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, size.height * 0.14f + inset),
            size = Size(size.width - stroke, size.height * 0.78f),
            cornerRadius = CornerRadius(size.width * 0.14f),
            style = Stroke(width = stroke),
        )
        drawLine(tint, Offset(inset, size.height * 0.36f), Offset(size.width - inset, size.height * 0.36f), stroke)
        drawLine(tint, Offset(size.width * 0.3f, inset), Offset(size.width * 0.3f, size.height * 0.26f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.7f, inset), Offset(size.width * 0.7f, size.height * 0.26f), stroke, StrokeCap.Round)
    }
}

/** A cycle arrow: the neutral marker for a recurring payment, used in the list-row icon tile. */
@Composable
fun RecurringIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Primary, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        val arcWidth = size.width - stroke
        val arcHeight = size.height - stroke
        drawArc(
            color = tint,
            startAngle = 35f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(arcWidth, arcHeight),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        val radiusX = arcWidth / 2f
        val radiusY = arcHeight / 2f
        val centerX = inset + radiusX
        val centerY = inset + radiusY
        val radians = Math.toRadians(35.0)
        val tipX = centerX + radiusX * cos(radians).toFloat()
        val tipY = centerY + radiusY * sin(radians).toFloat()
        drawLine(tint, Offset(tipX - radiusX * 0.3f, tipY - radiusY * 0.05f), Offset(tipX, tipY), stroke, StrokeCap.Round)
        drawLine(tint, Offset(tipX, tipY), Offset(tipX + radiusX * 0.02f, tipY - radiusY * 0.35f), stroke, StrokeCap.Round)
    }
}

/** The list glyph of the empty state ring. */
@Composable
fun ListIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Primary, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val rows = listOf(0.2f, 0.5f, 0.8f)
        rows.forEach { y ->
            drawLine(tint, Offset(size.width * 0.34f, size.height * y), Offset(size.width * 0.88f, size.height * y), stroke, StrokeCap.Round)
            drawCircle(tint, radius = stroke * 0.9f, center = Offset(size.width * 0.12f, size.height * y))
        }
    }
}

/** The settings glyph: a ringed hub with eight spokes, for the Настройки tab. */
@Composable
fun SettingsIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.InkSecondary, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val hub = Offset(size.width / 2f, size.height / 2f)
        drawCircle(tint, radius = size.width * 0.3f, center = hub, style = Stroke(width = stroke))
        drawCircle(tint, radius = size.width * 0.11f, center = hub, style = Stroke(width = stroke))
        repeat(8) { index ->
            val radians = Math.toRadians(index * 45.0)
            val inner = size.width * 0.3f
            val outer = size.width * 0.44f
            val dx = cos(radians).toFloat()
            val dy = sin(radians).toFloat()
            drawLine(
                tint,
                Offset(hub.x + inner * dx, hub.y + inner * dy),
                Offset(hub.x + outer * dx, hub.y + outer * dy),
                stroke,
                StrokeCap.Round,
            )
        }
    }
}

/** A generic currency sign: a ringed coin with a struck line, for the base-currency row. */
@Composable
fun CurrencyIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Primary, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawCircle(tint, radius = size.width * 0.4f, center = Offset(size.width / 2f, size.height / 2f), style = Stroke(width = stroke))
        drawLine(tint, Offset(size.width * 0.5f, size.height * 0.32f), Offset(size.width * 0.5f, size.height * 0.68f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.34f, size.height * 0.45f), Offset(size.width * 0.66f, size.height * 0.45f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.34f, size.height * 0.58f), Offset(size.width * 0.66f, size.height * 0.58f), stroke, StrokeCap.Round)
    }
}

/** Two opposed arrows: the "обновить курсы" row. */
@Composable
fun RatesIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Blue, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.18f, size.height * 0.36f), Offset(size.width * 0.78f, size.height * 0.36f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.66f, size.height * 0.22f), Offset(size.width * 0.8f, size.height * 0.36f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.82f, size.height * 0.64f), Offset(size.width * 0.22f, size.height * 0.64f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.34f, size.height * 0.5f), Offset(size.width * 0.2f, size.height * 0.64f), stroke, StrokeCap.Round)
    }
}

/** A padlock: the "данные только на устройстве" note. */
@Composable
fun LockIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Teal, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.2f, size.height * 0.45f),
            size = Size(size.width * 0.6f, size.height * 0.4f),
            cornerRadius = CornerRadius(size.width * 0.1f),
            style = Stroke(width = stroke),
        )
        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.31f, size.height * 0.2f),
            size = Size(size.width * 0.38f, size.height * 0.5f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/** An arrow leaving a tray: the «Экспорт в JSON» row. */
@Composable
fun ExportIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Teal, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.5f, size.height * 0.7f), Offset(size.width * 0.5f, size.height * 0.16f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.32f, size.height * 0.34f), Offset(size.width * 0.5f, size.height * 0.15f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.68f, size.height * 0.34f), Offset(size.width * 0.5f, size.height * 0.15f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.16f, size.height * 0.74f), Offset(size.width * 0.16f, size.height * 0.85f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.84f, size.height * 0.74f), Offset(size.width * 0.84f, size.height * 0.85f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.16f, size.height * 0.85f), Offset(size.width * 0.84f, size.height * 0.85f), stroke, StrokeCap.Round)
    }
}

/** An arrow dropping into a tray: the «Импорт из JSON» row. */
@Composable
fun ImportIcon(modifier: Modifier = Modifier, tint: Color = LedgerColors.Coral, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(tint, Offset(size.width * 0.5f, size.height * 0.16f), Offset(size.width * 0.5f, size.height * 0.7f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.32f, size.height * 0.52f), Offset(size.width * 0.5f, size.height * 0.71f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.68f, size.height * 0.52f), Offset(size.width * 0.5f, size.height * 0.71f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.16f, size.height * 0.74f), Offset(size.width * 0.16f, size.height * 0.85f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.84f, size.height * 0.74f), Offset(size.width * 0.84f, size.height * 0.85f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.16f, size.height * 0.85f), Offset(size.width * 0.84f, size.height * 0.85f), stroke, StrokeCap.Round)
    }
}
