package fr.candelaresi.serelina.domain.sleep

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

// Les petites statistiques de l'estimation de sommeil de la 0.20 (`web/src/lib/sleep.js`), portées telles
// quelles (B-112) : mêmes définitions, pour que les réponses restent les mêmes (tests « golden »).

internal fun median(values: List<Double>): Double? {
    if (values.isEmpty()) return null
    val s = values.sorted()
    val mid = s.size / 2
    return if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2
}

/** Rang le plus proche, sans interpolation : un petit échantillon reste prévisible. */
internal fun percentile(values: List<Double>, p: Double): Double? {
    if (values.isEmpty()) return null
    val s = values.sorted()
    val idx = (ceil(p / 100 * s.size).toInt() - 1).coerceIn(0, s.size - 1)
    return s[idx]
}

internal fun iqr(values: List<Double>): Double =
    if (values.size < 2) 0.0 else percentile(values, 75.0)!! - percentile(values, 25.0)!!

/** Écart absolu médian, mis à l'échelle d'un écart type. */
internal fun mad(values: List<Double>): Double {
    val m = median(values) ?: return 0.0
    return 1.4826 * median(values.map { abs(it - m) })!!
}

/** Écart type de la population (divisé par n, comme la 0.20). */
internal fun stdDev(values: List<Double>): Double {
    if (values.size < 2) return 0.0
    val mean = values.sum() / values.size
    return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
}

internal fun overlapMs(aStart: Double, aEnd: Double, bStart: Double, bEnd: Double): Double =
    maxOf(0.0, minOf(aEnd, bEnd) - maxOf(aStart, bStart))

internal const val MINUTE_MS = 60_000.0
internal const val HOUR_MS = 3_600_000.0
internal const val DAY_MS = 86_400_000.0
