package fr.candelaresi.serelina.app.contraction

import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionSeriesDetailResponse
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.contract.ContractionSpreadResponse
import fr.candelaresi.serelina.contract.ContractionWindowResponse
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.domain.contraction.ContractionSeries
import fr.candelaresi.serelina.domain.contraction.ContractionWindow
import fr.candelaresi.serelina.domain.contraction.SeriesEntry
import fr.candelaresi.serelina.domain.contraction.Spread
import java.time.Instant

// Les contractions dans le format de l'API (B-111). Aucun calcul de règle ici : seulement la mise en forme de ce
// que le domaine a calculé (durées en secondes, heures en ISO 8601).

/**
 * La réponse de `GET …/contractions` : [series] (toutes les contractions d'une personne, groupées par le
 * domaine, de la plus ancienne à la plus récente) et [selected] (la série à ouvrir) à [now].
 */
internal fun contractionsView(
    series: List<ContractionSeries>,
    selected: ContractionSeries?,
    now: Instant,
): ContractionsResponse =
    ContractionsResponse(
        serverNow = now.toString(),
        lastHour = ContractionWindow.of(series.lastOrNull(), now, ContractionWindow.LAST_HOUR).toResponse(),
        lastTwoHours = ContractionWindow.of(series.lastOrNull(), now, ContractionWindow.LAST_TWO_HOURS).toResponse(),
        last = series.lastOrNull()?.entries?.last()?.toResponse(),
        series = series.reversed().map { it.toResponse(now) },
        selected = selected?.let { ContractionSeriesDetailResponse(it.toResponse(now), it.entries.map { entry -> entry.toResponse() }) },
    )

internal fun SeriesEntry.toResponse() = ContractionResponse(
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

internal fun Spread.toResponse() = ContractionSpreadResponse(first.seconds, last.seconds, min.seconds, max.seconds, mean.seconds)

internal fun ContractionWindow.toResponse() = ContractionWindowResponse(
    minutes = length.toMinutes().toInt(),
    count = count,
    meanGapSeconds = meanGap?.seconds,
    meanDurationSeconds = meanDuration?.seconds,
)
