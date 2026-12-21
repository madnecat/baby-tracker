package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.event.TemperatureDetails
import java.time.Duration

/**
 * « Température » (H2.19, H4.5) : les mesures des dernières 48 h, quelle que soit la période, avec les prises de
 * médicament de la même fenêtre (repères sur la courbe). Chiffres : dernière mesure, la plus haute, le nombre.
 * Aucun seuil ni zone colorée (design/decisions.md).
 */
internal object TemperatureChart {
    val WINDOW: Duration = Duration.ofHours(48)

    fun of(input: TrendInput): TrendChartData {
        val from = input.now.minus(WINDOW)
        val recent = input.events.filter { it.startedAt >= from && it.startedAt <= input.now }
        val points = recent.filter { it.type == EventType.TEMPERATURE }
            .map { TrendPoint(it.startedAt, (it.details as? TemperatureDetails)?.tenthsC?.toLong(), null) }
        val doses = recent.filter { it.type == EventType.MEDICATION }
            .map { TrendPoint(it.startedAt, null, it.medicationId?.let(input.medicationNames::get)) }
        val values = points.mapNotNull { it.value }
        return TrendChartData(
            TrendChart.TEMPERATURE,
            series = emptyList(),
            figures = listOf(
                TrendFigure("lastTenthsC", TrendUnit.TENTHS_CELSIUS, values.lastOrNull()?.toDouble()),
                TrendFigure("highestTenthsC", TrendUnit.TENTHS_CELSIUS, values.maxOrNull()?.toDouble()),
                TrendFigure("count", TrendUnit.COUNT, values.size.toDouble()),
            ),
            points = points,
            doses = doses,
        )
    }
}
