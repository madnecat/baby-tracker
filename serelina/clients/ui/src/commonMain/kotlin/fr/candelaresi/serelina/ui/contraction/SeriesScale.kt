package fr.candelaresi.serelina.ui.contraction

import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Les graduations des écarts : trois traits au plus, à des valeurs rondes. Une contraction oubliée peut durer des heures. */
internal class GapScale(longest: Duration) {
    private val step = GapSteps.firstOrNull { longest <= it * 3 } ?: GapSteps.last()
    val levels: List<Duration> = List(ceil(longest / step).toInt().coerceAtLeast(1)) { step * (it + 1) }
    val top: Duration = levels.last()
}

private val GapSteps = listOf(1.minutes, 2.minutes, 5.minutes, 10.minutes, 15.minutes, 30.minutes, 1.hours, 2.hours, 4.hours, 8.hours, 24.hours, 48.hours)

/** Les heures sous le graphique : quatre au plus, rondes. */
internal fun hoursBetween(from: Instant, to: Instant): List<Instant> {
    val step = HourSteps.firstOrNull { (to - from) <= it * 4 } ?: HourSteps.last()
    val seconds = step.inWholeSeconds
    val first = Instant.fromEpochSeconds((from.epochSeconds + seconds - 1).floorDiv(seconds) * seconds)
    return generateSequence(first) { it + step }.takeWhile { it <= to }.toList()
}

private val HourSteps = listOf(5.minutes, 10.minutes, 15.minutes, 30.minutes, 1.hours, 2.hours, 4.hours, 8.hours, 24.hours)
