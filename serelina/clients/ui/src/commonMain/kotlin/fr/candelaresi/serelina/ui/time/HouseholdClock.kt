package fr.candelaresi.serelina.ui.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * L'heure du foyer : celle du serveur, dans le fuseau du foyer. Deux téléphones mal réglés montrent donc le même chrono.
 *
 * [offset] : l'avance du serveur sur cet appareil, mesurée à chaque réponse qui porte `serverNow`.
 */
@Immutable
internal class HouseholdClock(val timeZone: TimeZone, val offset: Duration = Duration.ZERO, private val device: Clock = Clock.System) : Clock {
    override fun now(): Instant = device.now() + offset

    fun local(instant: Instant): LocalDateTime = instant.toLocalDateTime(timeZone)

    /** La même, calée exactement sur l'heure que vient de donner le serveur : jamais en avance sur lui. */
    fun measuredBy(serverNow: Instant) = HouseholdClock(timeZone, serverNow - device.now(), device)

    /** Pour l'affichage : un écart minime (le temps de la réponse) ne change rien, un chrono ne doit pas sautiller. */
    fun syncedWith(serverNow: Instant): HouseholdClock =
        measuredBy(serverNow).let { if ((it.offset - offset).absoluteValue < TOLERANCE) this else it }

    fun today(): LocalDate = local(now()).date

    private companion object {
        val TOLERANCE = 2.seconds
    }
}

/** L'heure du foyer affiché, donnée par les onglets à tout ce qu'ils contiennent. */
internal val LocalHouseholdClock = staticCompositionLocalOf<HouseholdClock> { error("L'heure du foyer manque autour de cet écran") }

/** L'heure qu'il est, à la minute : de quoi tenir à jour « il y a 40 min ». Pour un chrono, voir [chronoText]. */
@Composable
internal fun currentMinute(): Instant = tickingNow(1.minutes)

/** Le jour du foyer, qui change à minuit. */
@Composable
internal fun currentDay(): LocalDate = LocalHouseholdClock.current.local(currentMinute()).date

/** L'heure qu'il est, relue à chaque [step] rond. */
@Composable
internal fun tickingNow(step: Duration): Instant {
    val clock = LocalHouseholdClock.current
    var now by remember(clock) { mutableStateOf(clock.now()) }
    LaunchedEffect(clock, step) {
        while (true) {
            now = clock.now()
            delay(step - (now.toEpochMilliseconds() % step.inWholeMilliseconds).milliseconds)
        }
    }
    return now
}
