package fr.candelaresi.serelina.ui.medication

import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/** Pourquoi prévenir avant de noter une dose. */
internal enum class DoseWarning {
    /** La règle de la fiche n'est pas encore passée. */
    TooSoon,

    /** Sans règle, mais une dose est déjà notée il y a moins d'une heure : l'autre parent, peut-être. */
    JustGiven,
}

/**
 * La règle d'une fiche et les prises déjà notées, pour prévenir d'une double prise. Un repère : rien n'est jamais refusé,
 * et rien n'est conseillé, tout vient de ce que la famille a écrit.
 *
 * Le serveur fait foi (`MedicationState`) ; l'app refait son calcul pour l'heure choisie dans la feuille.
 */
internal class DoseRule(private val interval: Duration?, private val daily: Boolean, private val max: Int?, private val given: List<Instant>, private val clock: HouseholdClock) {
    /** « À la demande » : aucune règle à dire. */
    val onDemand get() = interval == null && !daily && max == null

    /** Quand la prochaine dose est possible ; `null` : rien ne l'attend. [extra] : comme si cette dose était déjà notée. */
    fun nextPossible(extra: Instant? = null): Instant? {
        val doses = (given + listOfNotNull(extra)).sortedDescending()
        val latest = doses.firstOrNull() ?: return null
        return listOfNotNull(
            interval?.let { latest + it },
            // Le maximum est atteint : il faut que la plus ancienne des [max] dernières sorte des 24 heures.
            max?.let { doses.getOrNull(it - 1) }?.takeIf { it > latest - Day }?.let { it + Day },
            if (daily) clock.local(latest).date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(clock.timeZone) else null,
        ).maxOrNull()
    }

    /** Ce dont prévenir avant de noter une dose donnée à [time]. Une dose notée juste après compte autant qu'une d'avant. */
    fun warningAt(time: Instant): DoseWarning? {
        val before = given.filter { it <= time }
        val close = given.any { (it - time).absoluteValue < (interval ?: Duration.ZERO) }
        val sameDay = daily && given.any { clock.local(it).date == clock.local(time).date }
        val full = max != null && before.count { it > time - Day } >= max
        return when {
            close || sameDay || full -> DoseWarning.TooSoon
            interval == null && !daily && given.any { (it - time).absoluteValue < 1.hours } -> DoseWarning.JustGiven
            else -> null
        }
    }

    companion object {
        private val Day = 24.hours

        fun of(medication: MedicationResponse, clock: HouseholdClock) = DoseRule(
            medication.intervalMinutes?.minutes,
            medication.daily,
            medication.maxDosesPer24h,
            medication.doses,
            clock,
        )
    }
}

/** Les prises connues, la plus récente d'abord : celles des 24 dernières heures, et la dernière, même plus ancienne. */
internal val MedicationResponse.doses: List<Instant>
    get() = state.recentDoseTimes.map(Instant::parse).let { recent -> recent + listOfNotNull(state.lastGivenAt?.let(Instant::parse)?.takeIf { it !in recent }) }
