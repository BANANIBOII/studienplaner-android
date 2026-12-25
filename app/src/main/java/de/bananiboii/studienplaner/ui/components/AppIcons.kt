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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppIcon {
    TODAY, WEEK, MODULES, SETTINGS, REFRESH, CHEVRON_LEFT, CHEVRON_RIGHT, CHEVRON_DOWN, PLUS,
    CALENDAR, COACH, CHAT, MENSA, EDIT, DELETE,
    DASHBOARD, STUNDENPLAN, SPARK, GEAR, SWAP, LOGOUT, LAYOUT,
    SEARCH, MORE, UNDO, REDO, CLOSE, BELL, LIST, PULSE, DATABASE, DEVICES,
}

/** Schlichte eigene Symbole, damit keine zusätzliche Icon-Bibliothek nötig ist. */
@Composable
fun AppIconView(icon: AppIcon, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val tint = LocalContentColor.current
    Canvas(modifier = modifier.size(size)) {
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
                topLeft = p(3f, 4f),
                size = Size(18f * u, 17f * u),
                cornerRadius = CornerRadius(2f * u, 2f * u),
                style = stroke,
            )
            drawLine(tint, p(16f, 2f), p(16f, 6f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(8f, 2f), p(8f, 6f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(3f, 10f), p(21f, 10f), stroke.width, StrokeCap.Round)
        }

        AppIcon.DASHBOARD, AppIcon.LAYOUT -> {
            val r = CornerRadius(1.5f * u, 1.5f * u)
            drawRoundRect(color = tint, topLeft = p(3f, 3f), size = Size(7f * u, 7f * u), cornerRadius = r, style = stroke)
            drawRoundRect(color = tint, topLeft = p(14f, 3f), size = Size(7f * u, 7f * u), cornerRadius = r, style = stroke)
            drawRoundRect(color = tint, topLeft = p(3f, 14f), size = Size(7f * u, 7f * u), cornerRadius = r, style = stroke)
            drawRoundRect(color = tint, topLeft = p(14f, 14f), size = Size(7f * u, 7f * u), cornerRadius = r, style = stroke)
        }

        AppIcon.STUNDENPLAN -> {
            drawCircle(color = tint, radius = 9f * u, center = p(12f, 12f), style = stroke)
            drawLine(tint, p(12f, 7f), p(12f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 12f), p(15f, 14f), stroke.width, StrokeCap.Round)
        }

        AppIcon.SPARK -> {
            val spark = Path().apply {
                moveTo(12f * u, 3f * u)
                lineTo(13.8f * u, 8.2f * u)
                lineTo(19f * u, 10f * u)
                lineTo(13.8f * u, 11.8f * u)
                lineTo(12f * u, 17f * u)
                lineTo(10.2f * u, 11.8f * u)
                lineTo(5f * u, 10f * u)
                lineTo(10.2f * u, 8.2f * u)
                close()
            }
            drawPath(spark, tint, style = stroke)
        }

        AppIcon.GEAR -> {
            drawCircle(color = tint, radius = 3f * u, center = p(12f, 12f), style = stroke)
            drawLine(tint, p(12f, 2f), p(12f, 5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 19f), p(12f, 22f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(2f, 12f), p(5f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(19f, 12f), p(22f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4.9f, 4.9f), p(7f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(17f, 17f), p(19.1f, 19.1f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4.9f, 19.1f), p(7f, 17f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(17f, 7f), p(19.1f, 4.9f), stroke.width, StrokeCap.Round)
        }

        AppIcon.SWAP -> {
            drawLine(tint, p(7f, 4f), p(3f, 8f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(3f, 8f), p(7f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(3f, 8f), p(17f, 8f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(17f, 20f), p(21f, 16f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(21f, 16f), p(17f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(21f, 16f), p(7f, 16f), stroke.width, StrokeCap.Round)
        }

        AppIcon.LOGOUT -> {
            drawLine(tint, p(9f, 21f), p(5f, 21f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5f, 21f), p(3f, 19f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(3f, 19f), p(3f, 5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(3f, 5f), p(5f, 3f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(5f, 3f), p(9f, 3f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(16f, 17f), p(21f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(21f, 12f), p(16f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(21f, 12f), p(9f, 12f), stroke.width, StrokeCap.Round)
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

        AppIcon.CLOSE -> {
            drawLine(tint, p(6f, 6f), p(18f, 18f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(18f, 6f), p(6f, 18f), stroke.width, StrokeCap.Round)
        }

        AppIcon.SEARCH -> {
            drawCircle(color = tint, radius = 6.5f * u, center = p(11f, 11f), style = stroke)
            drawLine(tint, p(16f, 16f), p(20.5f, 20.5f), stroke.width, StrokeCap.Round)
        }

        AppIcon.MORE -> {
            drawCircle(color = tint, radius = 1.6f * u, center = p(5f, 12f))
            drawCircle(color = tint, radius = 1.6f * u, center = p(12f, 12f))
            drawCircle(color = tint, radius = 1.6f * u, center = p(19f, 12f))
        }

        AppIcon.UNDO -> {
            // Wie das Symbol der Web-App: Pfeil nach links oben und Bogen zurück zur waagerechten Linie.
            drawLine(tint, p(9f, 14f), p(4f, 9f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 9f), p(9f, 4f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 9f), p(14.5f, 9f), stroke.width, StrokeCap.Round)
            drawArc(
                color = tint,
                startAngle = 270f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = p(9f, 9f),
                size = Size(11f * u, 11f * u),
                style = stroke,
            )
            drawLine(tint, p(14.5f, 20f), p(11f, 20f), stroke.width, StrokeCap.Round)
        }

        AppIcon.REDO -> {
            drawLine(tint, p(15f, 14f), p(20f, 9f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(20f, 9f), p(15f, 4f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(20f, 9f), p(9.5f, 9f), stroke.width, StrokeCap.Round)
            drawArc(
                color = tint,
                startAngle = 270f,
                sweepAngle = -180f,
                useCenter = false,
                topLeft = p(4f, 9f),
                size = Size(11f * u, 11f * u),
                style = stroke,
            )
            drawLine(tint, p(9.5f, 20f), p(13f, 20f), stroke.width, StrokeCap.Round)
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

        AppIcon.BELL -> {
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = p(6.5f, 8f),
                size = Size(11f * u, 11f * u),
                style = stroke,
            )
            drawLine(tint, p(6.5f, 13.5f), p(6.5f, 16f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(17.5f, 13.5f), p(17.5f, 16f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4.5f, 16.5f), p(19.5f, 16.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(12f, 5.5f), p(12f, 8f), stroke.width, StrokeCap.Round)
            drawArc(
                color = tint,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = p(9.5f, 15f),
                size = Size(5f * u, 5f * u),
                style = stroke,
            )
        }

        AppIcon.LIST -> {
            drawLine(tint, p(4f, 7f), p(20f, 7f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 12f), p(14f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(4f, 17f), p(17f, 17f), stroke.width, StrokeCap.Round)
        }

        AppIcon.PULSE -> {
            drawLine(tint, p(3f, 12f), p(7f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(7f, 12f), p(9.5f, 5.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(9.5f, 5.5f), p(13.5f, 18.5f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(13.5f, 18.5f), p(16f, 12f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(16f, 12f), p(21f, 12f), stroke.width, StrokeCap.Round)
        }

        AppIcon.DATABASE -> {
            drawOval(
                color = tint,
                topLeft = p(4.5f, 5f),
                size = Size(15f * u, 6f * u),
                style = stroke,
            )
            drawLine(tint, p(4.5f, 8f), p(4.5f, 17f), stroke.width, StrokeCap.Round)
            drawLine(tint, p(19.5f, 8f), p(19.5f, 17f), stroke.width, StrokeCap.Round)
            drawArc(
                color = tint,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = p(4.5f, 8.5f),
                size = Size(15f * u, 6f * u),
                style = stroke,
            )
            drawArc(
                color = tint,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = p(4.5f, 13.5f),
                size = Size(15f * u, 6f * u),
                style = stroke,
            )
        }

        AppIcon.DEVICES -> {
            drawRoundRect(
                color = tint,
                topLeft = p(3f, 5f),
                size = Size(13f * u, 14f * u),
                cornerRadius = CornerRadius(2f * u, 2f * u),
                style = stroke,
            )
            drawRoundRect(
                color = tint,
                topLeft = p(14f, 9f),
                size = Size(7f * u, 10f * u),
                cornerRadius = CornerRadius(1.5f * u, 1.5f * u),
                style = stroke,
            )
        }
    }
}
