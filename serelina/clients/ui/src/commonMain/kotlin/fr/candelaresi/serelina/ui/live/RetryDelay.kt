package fr.candelaresi.serelina.ui.live

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val Longest = 30.seconds

/**
 * L'attente avant de réessayer : 1 s, 2 s, 4 s… jusqu'à 30 s, après [failures] échecs de suite.
 *
 * Raccourcie au hasard, jusqu'à la moitié : après une coupure du serveur, tous les téléphones ne reviennent pas ensemble.
 */
internal fun retryDelay(failures: Int, random: Random = Random): Duration {
    val whole = minOf(Longest, 1.seconds * (1 shl failures.coerceIn(0, 5)))
    return whole * random.nextDouble(0.5, 1.0)
}
