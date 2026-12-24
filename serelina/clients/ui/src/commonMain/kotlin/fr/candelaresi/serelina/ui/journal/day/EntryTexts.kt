package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.contents
import fr.candelaresi.serelina.ui.event.duration
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.eventDetail
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.firstSide
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.sidesGiven
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.log.BottleContents
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_still_running
import fr.candelaresi.serelina.ui.resources.journal_during_outing
import fr.candelaresi.serelina.ui.resources.journal_from_day_before
import fr.candelaresi.serelina.ui.resources.journal_sides_both
import fr.candelaresi.serelina.ui.resources.journal_stroller_sleep
import fr.candelaresi.serelina.ui.time.durationText
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

// Les textes d'une saisie dans le Journal : plus complets que sur une carte d'Aujourd'hui.

/** « Tétée », « Vitamine D », « Sommeil en poussette » pendant une sortie. */
@Composable
internal fun entryName(event: EventResponse, medications: List<MedicationNameResponse>, duringOuting: Boolean): String =
    if (duringOuting && event.kind == EventKind.Sleep) stringResource(Res.string.journal_stroller_sleep) else eventName(event, medications)

/** « Tétée · 27 min », en tête de son détail. */
@Composable
internal fun entryTitle(event: EventResponse, medications: List<MedicationNameResponse>, now: Instant): String =
    listOfNotNull(eventName(event, medications), mainDetail(event, now)).joinToString(SEPARATOR)

/** « 27 min · gauche puis droite », « 120 ml · lait infantile », « 2 h · en cours ». [since] : le début du jour affiché. */
@Composable
internal fun entryDetail(event: EventResponse, since: Instant, now: Instant, besideOuting: Boolean = false): String? = listOfNotNull(
    mainDetail(event, now),
    if (event.kind == EventKind.Breastfeeding) sidesText(event) else null,
    BottleContents.of(event.contents)?.let { stringResource(it.label).lowercase() },
    if (event.start < since) stringResource(Res.string.journal_from_day_before) else null,
    if (besideOuting) stringResource(Res.string.journal_during_outing) else null,
).joinToString(SEPARATOR).ifEmpty { null }

/** Ce qu'une saisie dit d'abord : sa durée si elle en a une, sinon sa mesure. */
@Composable
internal fun mainDetail(event: EventResponse, now: Instant): String? = when {
    event.kind?.lasts != true -> eventDetail(event)
    event.end == null -> stringResource(Res.string.entry_still_running, durationText(event.chrono.at(now)))
    // Une contraction se compte en secondes.
    event.kind == EventKind.Contraction -> eventDetail(event)
    else -> event.duration?.let { durationText(it) }
}

/** « gauche », « gauche puis droite ». `null` : une ancienne tétée, notée sans côté. */
@Composable
private fun sidesText(event: EventResponse): String? {
    val given = event.sidesGiven
    val first = event.firstSide?.takeIf { given.isEmpty() || it in given } ?: given.firstOrNull() ?: return null
    if (given.size < 2) return stringResource(first.label)
    val second = Side.entries.first { it != first }
    return stringResource(Res.string.journal_sides_both, stringResource(first.label), stringResource(second.label))
}
