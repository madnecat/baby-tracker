package fr.candelaresi.serelina.ui.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay

/** Un temps qui court : [counted] déjà compté, plus ce qui s'écoule depuis [since]. `null` : en pause. */
@Immutable
internal data class Chrono(val counted: Duration, val since: Instant? = null) {
    fun at(now: Instant): Duration = (counted + (since?.let { now - it } ?: Duration.ZERO)).coerceAtLeast(Duration.ZERO)
}

/** « 08:12 », « 1:04:10 » : toujours avec deux-points (design-system.md, § 2). */
internal fun clockText(duration: Duration): String = duration.toComponents { hours, minutes, seconds, _ ->
    if (hours > 0) "$hours:${twoDigits(minutes)}:${twoDigits(seconds)}" else "${twoDigits(minutes)}:${twoDigits(seconds)}"
}

/** Le chrono, qui avance chaque seconde. À lire dans le plus petit composant possible : lui seul est recalculé. */
@Composable
internal fun chronoText(chrono: Chrono): String {
    val clock = LocalHouseholdClock.current
    var text by remember(chrono, clock) { mutableStateOf(clockText(chrono.at(clock.now()))) }
    LaunchedEffect(chrono, clock) {
        if (chrono.since == null) return@LaunchedEffect
        while (true) {
            val elapsed = chrono.at(clock.now())
            text = clockText(elapsed)
            // Jusqu'à la seconde suivante du chrono, et pas de la montre : il ne saute jamais une seconde.
            delay(1.seconds - (elapsed.inWholeMilliseconds % 1_000).milliseconds)
        }
    }
    return text
}

internal fun twoDigits(value: Int) = value.toString().padStart(2, '0')
