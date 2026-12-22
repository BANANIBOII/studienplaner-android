package de.bananiboii.studienplaner.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Kontrastsichere Farben für Modul-, Aufgaben- und Kalenderfarben.
 *
 * Farben aus den Web-Daten können beliebig hell oder dunkel sein. Für Text, Punkte und Ränder
 * werden sie so weit in Richtung Weiß (dunkles Theme) oder Schwarz (helles Theme) verschoben,
 * bis der Kontrast auf Karten und der Oberfläche ausreicht. Flächen werden opak mit der
 * Kartenfarbe gemischt, damit die Schrift darauf gut lesbar bleibt.
 */
object AppColors {
    private const val LIGHT_ACCENT_LUMINANCE = 0.14f
    private const val DARK_ACCENT_LUMINANCE = 0.30f
    private const val LIGHT_CONTAINER_TINT = 0.16f
    private const val LIGHT_CONTAINER_TINT_STRONG = 0.24f
    private const val DARK_CONTAINER_TINT = 0.22f
    private const val DARK_CONTAINER_TINT_STRONG = 0.22f

    fun isDark(surface: Color): Boolean = surface.luminance() < 0.5f

    fun accent(argb: Long, darkTheme: Boolean): Color {
        val base = Color(argb)
        val target = if (darkTheme) DARK_ACCENT_LUMINANCE else LIGHT_ACCENT_LUMINANCE
        val current = base.luminance()
        if (darkTheme && current >= target) return base
        if (!darkTheme && current <= target) return base

        val goal = if (darkTheme) Color.White else Color.Black
        var color = base
        repeat(16) {
            if (darkTheme && color.luminance() >= target) return color
            if (!darkTheme && color.luminance() <= target) return color
            color = lerp(color, goal, 0.12f)
        }
        return color
    }

    fun container(
        argb: Long,
        surface: Color,
        darkTheme: Boolean,
        strong: Boolean = false,
    ): Color {
        val tint = when {
            darkTheme && strong -> DARK_CONTAINER_TINT_STRONG
            darkTheme -> DARK_CONTAINER_TINT
            strong -> LIGHT_CONTAINER_TINT_STRONG
            else -> LIGHT_CONTAINER_TINT
        }
        return lerp(surface, Color(argb), tint)
    }

    fun border(argb: Long, darkTheme: Boolean): Color =
        accent(argb, darkTheme).copy(alpha = 0.55f)

    /** Schriftfarbe auf einer Modulfarbe wie `textOn` der Web-App: dunkel auf hellen, weiß auf dunklen Farben. */
    fun textOn(argb: Long): Color {
        val r = ((argb shr 16) and 0xFF).toFloat()
        val g = ((argb shr 8) and 0xFF).toFloat()
        val b = (argb and 0xFF).toFloat()
        val bright = 0.299f * r + 0.587f * g + 0.114f * b
        return if (bright > 165f) Color(0xFF0A1414) else Color.White
    }

    /** Rand einer Terminkarte wie `color-mix(in srgb, ec 55%, #000)` der Web-App. */
    fun eventBorder(argb: Long): Color = lerp(Color(argb), Color.Black, 0.45f)
}
