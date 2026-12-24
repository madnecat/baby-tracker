package fr.candelaresi.serelina.app.history

import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.contract.TrendFigureResponse
import fr.candelaresi.serelina.contract.TrendSeriesResponse
import fr.candelaresi.serelina.domain.day.NightRange
import fr.candelaresi.serelina.domain.display.Suggestion
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.today.TimelineSegment
import fr.candelaresi.serelina.domain.trends.TrendFigure
import fr.candelaresi.serelina.domain.trends.TrendSeries

// Les mises en forme communes à Aujourd'hui, aux Tendances et au Journal (B-112). Les moyennes gardent une décimale :
// l'app arrondit à l'affichage (« 13 h 20 », « 8 »).

internal fun TimelineSegment.toResponse() =
    TimelineSegmentResponse(eventId.toString(), type.code, from.toString(), to.toString(), running)

internal fun TrendSeries.toResponse() = TrendSeriesResponse(key, unit.code, values, average?.let(::oneDecimal))

internal fun TrendFigure.toResponse() = TrendFigureResponse(key, unit.code, value?.let(::oneDecimal))

/** Les noms à écrire à côté des prises de [events]. */
internal fun medicationNames(medications: List<Medication>, events: List<Event>) =
    medications.filter { m -> events.any { it.medicationId == m.id } }.map { MedicationNameResponse(it.id.toString(), it.name, it.presetKey) }

internal fun oneDecimal(x: Double): Double = Math.round(x * 10) / 10.0

/** La carte « Nuit et siestes » (H1.6, H4.3) : propose la plage de nuit du foyer. */
internal fun nightAndNapsCard(nightRange: NightRange) =
    SuggestionCard(Suggestion.NIGHT_AND_NAPS.code, nightRange.start.toString(), nightRange.end.toString())
