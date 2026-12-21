package fr.candelaresi.serelina.app.trends

import fr.candelaresi.serelina.contract.TrendChartResponse
import fr.candelaresi.serelina.contract.TrendFigureResponse
import fr.candelaresi.serelina.contract.TrendPointResponse
import fr.candelaresi.serelina.contract.TrendSeriesResponse
import fr.candelaresi.serelina.domain.trends.TrendChartData
import fr.candelaresi.serelina.domain.trends.TrendFigure
import fr.candelaresi.serelina.domain.trends.TrendPoint
import fr.candelaresi.serelina.domain.trends.TrendSeries

// Les graphiques des Tendances (et les séries du Journal) dans le format de l'API (B-112). Les moyennes gardent une
// décimale : l'app arrondit à l'affichage (« 13 h 20 », « 8 »).

internal fun TrendChartData.toResponse() = TrendChartResponse(
    chart = chart.code,
    series = series.map { it.toResponse() },
    figures = figures.map { it.toResponse() },
    points = points.map { it.toResponse() },
    doses = doses.map { it.toResponse() },
)

internal fun TrendSeries.toResponse() = TrendSeriesResponse(key, unit.code, values, average?.let(::oneDecimal))

internal fun TrendFigure.toResponse() = TrendFigureResponse(key, unit.code, value?.let(::oneDecimal))

private fun TrendPoint.toResponse() = TrendPointResponse(at.toString(), value, label)

private fun oneDecimal(x: Double): Double = Math.round(x * 10) / 10.0
