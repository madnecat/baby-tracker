package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.LastTimesCard
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.UpcomingDose
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLine
import fr.candelaresi.serelina.ui.components.CardLines
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.medicationName
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.event_running
import fr.candelaresi.serelina.ui.resources.last_times
import fr.candelaresi.serelina.ui.resources.medication_headline
import fr.candelaresi.serelina.ui.resources.medication_taken
import fr.candelaresi.serelina.ui.resources.medication_taken_at
import fr.candelaresi.serelina.ui.resources.medication_taken_today
import fr.candelaresi.serelina.ui.resources.medications
import fr.candelaresi.serelina.ui.resources.possible_at
import fr.candelaresi.serelina.ui.resources.possible_now
import fr.candelaresi.serelina.ui.resources.possible_on
import fr.candelaresi.serelina.ui.resources.possible_tomorrow
import fr.candelaresi.serelina.ui.resources.possible_tomorrow_day
import fr.candelaresi.serelina.ui.resources.to_give
import fr.candelaresi.serelina.ui.resources.upcoming
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.units.doseText
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.stringResource

/** « Dernières fois » (planches H1.2 et H1.11). « Il y a » se compte depuis la fin. */
@Composable
internal fun LastTimesCard(last: LastTimesCard, now: Instant, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    CardHeader(stringResource(Res.string.last_times), end = if (onOpen == null) null else ({ CardLink() }))
    CardLines(
        listOfNotNull(
            last.breastfeeding?.let { line(EventKind.Breastfeeding, it, now, Side.of(last.breastfeedingSide)) },
            last.bottle?.let { line(EventKind.Bottle, it, now) },
            last.diaper?.let { line(EventKind.Diaper, it, now) },
            last.wokeAt?.let { CardLine(stringResource(EventKind.Sleep.label), wokeAtOrAgo(Instant.parse(it), now), EventKind.Sleep.icon) },
        ) + last.medicationsDue.map {
            CardLine(medicationName(it.name, it.presetKey), stringResource(Res.string.to_give), EventKind.Medication.icon)
        },
    )
}

@Composable
private fun line(kind: EventKind, event: EventResponse, now: Instant, side: Side? = null): CardLine {
    val ago = event.end?.let { agoText(it, now) } ?: stringResource(Res.string.event_running)
    return CardLine(stringResource(kind.label), listOfNotNull(side?.let { stringResource(it.label) }, ago).joinToString(SEPARATOR), kind.icon)
}

/** « réveillée à 13:50 » le jour même ; plus ancien, l'heure seule tromperait. */
@Composable
private fun wokeAtOrAgo(time: Instant, now: Instant): String {
    val clock = LocalHouseholdClock.current
    return if (clock.local(time).date == clock.local(now).date) wokeAt(time) else agoText(time, now)
}

/** « À venir » (planche H1.9) : quand chaque médicament redevient possible. */
@Composable
internal fun UpcomingCard(doses: List<UpcomingDose>, now: Instant, onOpen: () -> Unit, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    CardHeader(stringResource(Res.string.upcoming), end = { CardLink() })
    CardLines(doses.map { CardLine(medicationName(it.name, it.presetKey), possibleAt(Instant.parse(it.possibleAt), now), EventKind.Medication.icon) })
}

private val Midnight = LocalTime(0, 0)

/** « possible à 19:50 », « possible demain à 07:00 », « possible le 4 janv. ». Un repère, jamais un refus. */
@Composable
internal fun possibleAt(time: Instant?, now: Instant): String {
    if (time == null || time <= now) return stringResource(Res.string.possible_now)
    val clock = LocalHouseholdClock.current
    val day = clock.local(time).date
    return when (clock.local(now).date.daysUntil(day)) {
        0 -> stringResource(Res.string.possible_at, listTime(time))
        // À minuit : une fois par jour. Rien à attendre à une heure précise.
        1 -> if (clock.local(time).time == Midnight) stringResource(Res.string.possible_tomorrow_day) else stringResource(Res.string.possible_tomorrow, listTime(time))
        else -> stringResource(Res.string.possible_on, dayAndMonth(day))
    }
}

/** Les médicaments d'un parent (planche H1.14) : le premier en grand, les autres en lignes. */
@Composable
internal fun MedicationsCard(medications: List<MedicationResponse>, now: Instant, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    // Celui qui attend d'abord : c'est l'heure qu'on vient chercher.
    val ordered = medications.sortedWith(compareByDescending<MedicationResponse> { it.waitsAt(now) != null }.thenByDescending { it.state.lastGivenAt.orEmpty() })
    val first = ordered.firstOrNull() ?: return
    Card(modifier, onOpen) {
        CardHeader(stringResource(Res.string.medications), EventKind.Medication.icon, end = { CardLink() })
        CardTitle(stringResource(Res.string.medication_headline, medicationName(first.name, first.presetKey), stateOf(first, now)))
        lastTaken(first, now)?.let { CardLabel(it) }
        if (ordered.size > 1) {
            ListDivider()
            CardLines(ordered.drop(1).map { CardLine(medicationName(it.name, it.presetKey), stateOf(it, now), EventKind.Medication.icon) })
        }
    }
}

private fun MedicationResponse.waitsAt(now: Instant): Instant? = state.nextPossibleAt?.let(Instant::parse)?.takeIf { it > now }

@Composable
private fun stateOf(medication: MedicationResponse, now: Instant): String = when {
    medication.daily && medication.state.givenToday == true -> stringResource(Res.string.medication_taken_today)
    medication.daily -> stringResource(Res.string.to_give)
    else -> possibleAt(medication.waitsAt(now), now)
}

/** « pris à 13:50 · 1 g ». */
@Composable
private fun lastTaken(medication: MedicationResponse, now: Instant): String? {
    val time = Instant.parse(medication.state.lastGivenAt ?: return null)
    val taken = if (now - time < 1.days) stringResource(Res.string.medication_taken_at, listTime(time)) else stringResource(Res.string.medication_taken, agoText(time, now))
    return listOfNotNull(taken, doseText(medication.doseAmount, medication.doseUnit)).joinToString(SEPARATOR)
}
