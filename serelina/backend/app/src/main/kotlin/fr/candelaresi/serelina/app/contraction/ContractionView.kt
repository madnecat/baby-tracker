package fr.candelaresi.serelina.app.contraction

import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionSeriesDetailResponse
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.contract.ContractionSpreadResponse
import fr.candelaresi.serelina.contract.ContractionWindowResponse
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.contraction.Contraction
import fr.candelaresi.serelina.domain.contraction.ContractionSeries
import fr.candelaresi.serelina.domain.contraction.ContractionWindow
import fr.candelaresi.serelina.domain.contraction.SeriesEntry
import fr.candelaresi.serelina.domain.contraction.Spread
import java.time.Instant

// Les contractions dans le format de l'API (B-111). Aucun calcul de règle ici : seulement la mise en forme de ce
// que le domaine a calculé (durées en secondes, heures en ISO 8601).

/**
 * La réponse de `GET …/contractions` pour [contractions] (une personne) à [now]. [requested] : une contraction de
 * la série à ouvrir ; `404` si elle n'est pas (ou plus) une contraction de cette personne. Sans [requested], la
 * série la plus récente.
 */
internal fun contractionsView(contractions: List<Contraction>, now: Instant, requested: EventId?): ContractionsResponse {
    val series = ContractionSeries.group(contractions)
    val selected = if (requested == null) series.lastOrNull() else series.firstOrNull { it.contains(requested) } ?: throw notFound()
    return ContractionsResponse(
        serverNow = now.toString(),
        lastHour = ContractionWindow.of(contractions, now, ContractionWindow.LAST_HOUR).toResponse(),
        lastTwoHours = ContractionWindow.of(contractions, now, ContractionWindow.LAST_TWO_HOURS).toResponse(),
        last = series.lastOrNull()?.entries?.last()?.toResponse(),
        series = series.reversed().map { it.toResponse(now) },
        selected = selected?.let { ContractionSeriesDetailResponse(it.toResponse(now), it.entries.map { entry -> entry.toResponse() }) },
    )
}

private fun SeriesEntry.toResponse() = ContractionResponse(
    id = contraction.id.toString(),
    startedAt = contraction.startedAt.toString(),
    endedAt = contraction.endedAt?.toString(),
    durationSeconds = contraction.duration?.seconds,
    gapSeconds = gapFromPrevious?.seconds,
    intensity = contraction.intensity?.code,
)

private fun ContractionSeries.toResponse(now: Instant) = ContractionSeriesResponse(
    id = id.toString(),
    startedAt = startedAt.toString(),
    endedAt = endedAt?.toString(),
    ongoing = isOngoing(now),
    count = count,
    gaps = gaps?.toResponse(),
    durations = durations?.toResponse(),
)

private fun Spread.toResponse() = ContractionSpreadResponse(first.seconds, last.seconds, min.seconds, max.seconds, mean.seconds)

private fun ContractionWindow.toResponse() = ContractionWindowResponse(
    minutes = length.toMinutes().toInt(),
    count = count,
    meanGapSeconds = meanGap?.seconds,
    meanDurationSeconds = meanDuration?.seconds,
)
