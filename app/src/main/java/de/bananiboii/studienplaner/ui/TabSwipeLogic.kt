package de.bananiboii.studienplaner.ui

import kotlin.math.abs
import kotlin.math.floor

/**
 * Reine Logik für das Wischen über Kopfzeile und Reiterleiste wie in der Web-App:
 * Kopfzeile wechselt bei mindestens 48 dp seitlich und `|dx| ≥ |dy| · 1,2` zum Nachbarreiter,
 * die Reiterleiste hebt den Reiter unter dem Finger hervor und öffnet ihn beim Loslassen.
 */
object TabSwipeLogic {
    const val MIN_SWIPE_DP = 48f
    const val SLOPE = 1.2f

    /** Zielreiter für einen Wisch über die Kopfzeile oder `null`, wenn er zu kurz/senkrecht/am Rand ist. */
    fun headerTarget(current: Int, count: Int, dx: Float, dy: Float, minPx: Float): Int? {
        if (current !in 0 until count) return null
        if (abs(dx) < minPx || abs(dx) < abs(dy) * SLOPE) return null
        val next = current + if (dx < 0f) 1 else -1
        return if (next in 0 until count) next else null
    }

    /** Reiter unter der Fingerposition `x` in einer Leiste mit `width` und `count` gleich breiten Reitern. */
    fun tabIndexAt(x: Float, width: Float, count: Int): Int? {
        if (count <= 0 || width <= 0f) return null
        val tabWidth = width / count
        return floor(x / tabWidth).toInt().coerceIn(0, count - 1)
    }
}
