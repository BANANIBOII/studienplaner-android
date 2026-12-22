package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class AppIcon { TODAY, WEEK, MODULES, SETTINGS, REFRESH, CHEVRON_LEFT, CHEVRON_RIGHT, CHEVRON_DOWN, PLUS, CALENDAR, COACH, CHAT, MENSA, EDIT, DELETE }

/** Schlichte eigene Symbole, damit keine zusätzliche Icon-Bibliothek nötig ist. */
@Composable
fun AppIconView(icon: AppIcon, modifier: Modifier = Modifier) {
    val tint = LocalContentColor.current
    Canvas(modifier = modifier.size(24.dp)) {
        drawIcon(icon, tint)
    }
}

private fun DrawScope.drawIcon(icon: AppIcon, tint: Color) {
    val u = size.minDimension / 24f
    val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    when (icon) {
        AppIcon.TODAY -> {
            drawCircle(color = tint, radius = 8.5f * u, center = p(12f, 12f), style = stroke)
            drawLine(tint, p(12f, 7f), p(12f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 12f), p(15.5f, 13.8f), stroke.width, StrokeCap.Round)
        }

        AppIcon.WEEK -> {
            drawRoundRect(
                color = tint,
                topLeft = p(4f, 5f),
                size = Size(16f * u, 14f * u),
                cornerRadius = CornerRadius(2.5f * u, 2.5f * u),
                style = stroke,
            )
            drawLine(tint, p(4f, 10f), p(20f, 10f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(9.3f, 5f), p(9.3f, 19f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(14.7f, 5f), p(14.7f, 19f), stroke.width, StrokeCap.Round)
        }

        AppIcon.CALENDAR -> {
            drawRoundRect(
                color = tint,
                topLeft = p(4f, 6f),
                size = Size(16f * u, 14f * u),
                cornerRadius = CornerRadius(2.5f * u, 2.5f * u),
                style = stroke,
            )
            drawLine(tint, p(8f, 4f), p(8f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(16f, 4f), p(16f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 10.5f), p(20f, 10.5f), stroke.width, StrokeCap.Round)
            drawCircle(tint, radius = 1.1f * u, center = p(8.5f, 14f))
            drawCircle(tint, radius = 1.1f * u, center = p(12f, 14f))
            drawCircle(tint, radius = 1.1f * u, center = p(15.5f, 14f))
            drawCircle(tint, radius = 1.1f * u, center = p(8.5f, 17f))
            drawCircle(tint, radius = 1.1f * u, center = p(12f, 17f))
        }

        AppIcon.COACH -> {
            val cap = Path().apply {
                moveTo(12f * u, 4.5f * u)
                lineTo(20f * u, 8.5f * u)
                lineTo(12f * u, 12.5f * u)
                lineTo(4f * u, 8.5f * u)
                close()
            }
            drawPath(cap, tint, style = stroke)
            drawLine(tint, p(7f, 10.5f), p(7f, 15.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(7f, 15.5f), p(12f, 18f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 18f), p(17f, 15.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(17f, 15.5f), p(17f, 10.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(20f, 8.5f), p(20f, 13.5f), stroke.width, StrokeCap.Round)
            drawCircle(tint, radius = 1.1f * u, center = p(20f, 14f))
        }

        AppIcon.CHAT -> {
            drawRoundRect(
                color = tint,
                topLeft = p(4f, 5f),
                size = Size(16f * u, 12f * u),
                cornerRadius = CornerRadius(4f * u, 4f * u),
                style = stroke,
            )
            drawLine(tint, p(8f, 17f), p(5.8f, 20f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5.8f, 20f), p(12.5f, 17f), stroke.width, StrokeCap.Round)
            drawCircle(tint, radius = 1.1f * u, center = p(8.5f, 11f))
            drawCircle(tint, radius = 1.1f * u, center = p(12f, 11f))
            drawCircle(tint, radius = 1.1f * u, center = p(15.5f, 11f))
        }

        AppIcon.MENSA -> {
            // Gabel
            drawLine(tint, p(8f, 4f), p(8f, 20f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5.5f, 4f), p(5.5f, 8.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(10.5f, 4f), p(10.5f, 8.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5.5f, 8.5f), p(10.5f, 8.5f), stroke.width, StrokeCap.Round)
            // Messer
            drawLine(tint, p(15.5f, 4f), p(15.5f, 20f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(15.5f, 4f), p(18.5f, 6.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(18.5f, 6.5f), p(18.5f, 11f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(18.5f, 11f), p(15.5f, 12.5f), stroke.width, StrokeCap.Round)
        }

        AppIcon.MODULES -> {
            drawRoundRect(
                color = tint,
                topLeft = p(5f, 4f),
                size = Size(14f * u, 16f * u),
                cornerRadius = CornerRadius(2.5f * u, 2.5f * u),
                style = stroke,
            )
            drawLine(tint, p(9f, 4f), p(9f, 20f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 9f), p(16f, 9f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 13f), p(16f, 13f), stroke.width, StrokeCap.Round)
        }

        AppIcon.SETTINGS -> {
            drawLine(tint, p(4f, 7f), p(20f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 12f), p(20f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 17f), p(20f, 17f), stroke.width, StrokeCap.Round)
            drawCircle(tint, radius = 2.2f * u, center = p(9f, 7f))
            drawCircle(tint, radius = 2.2f * u, center = p(15f, 12f))
            drawCircle(tint, radius = 2.2f * u, center = p(8.5f, 17f))
        }

        AppIcon.REFRESH -> {
            drawArc(
                color = tint,
                startAngle = -50f,
                sweepAngle = 275f,
                useCenter = false,
                topLeft = p(5f, 5f),
                size = Size(14f * u, 14f * u),
                style = stroke,
            )
            val head = Path().apply {
                moveTo(7.1f * u, 8.9f * u)
                lineTo(5.1f * u, 6.9f * u)
                lineTo(8.0f * u, 5.4f * u)
                close()
            }
            drawPath(head, tint)
        }

        AppIcon.CHEVRON_LEFT -> {
            drawLine(tint, p(14.5f, 6.5f), p(9f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(9f, 12f), p(14.5f, 17.5f), stroke.width, StrokeCap.Round)
        }

        AppIcon.CHEVRON_RIGHT -> {
            drawLine(tint, p(9.5f, 6.5f), p(15f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(15f, 12f), p(9.5f, 17.5f), stroke.width, StrokeCap.Round)
        }

        AppIcon.CHEVRON_DOWN -> {
            drawLine(tint, p(6.5f, 9.5f), p(12f, 15f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 15f), p(17.5f, 9.5f), stroke.width, StrokeCap.Round)
        }

        AppIcon.PLUS -> {
            drawLine(tint, p(12f, 5f), p(12f, 19f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5f, 12f), p(19f, 12f), stroke.width, StrokeCap.Round)
        }

        AppIcon.EDIT -> {
            drawLine(tint, p(5f, 19f), p(8.5f, 18.2f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5f, 19f), p(5.8f, 15.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5.8f, 15.5f), p(15.6f, 5.7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(15.6f, 5.7f), p(18.3f, 8.4f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(18.3f, 8.4f), p(8.5f, 18.2f), stroke.width, StrokeCap.Round)
        }

        AppIcon.DELETE -> {
            drawLine(tint, p(5f, 7f), p(19f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(9f, 7f), p(9.5f, 4.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(9.5f, 4.5f), p(14.5f, 4.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(14.5f, 4.5f), p(15f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(7f, 7f), p(8f, 19.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(8f, 19.5f), p(16f, 19.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(16f, 19.5f), p(17f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(10.5f, 10.5f), p(11f, 16f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(13.5f, 10.5f), p(13f, 16f), stroke.width, StrokeCap.Round)
        }
    }
}
