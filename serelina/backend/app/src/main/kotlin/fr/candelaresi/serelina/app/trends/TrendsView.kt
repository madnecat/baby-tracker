package fr.candelaresi.serelina.app.trends

import fr.candelaresi.serelina.app.history.toResponse
import fr.candelaresi.serelina.contract.TrendChartResponse
import fr.candelaresi.serelina.contract.TrendPointResponse
import fr.candelaresi.serelina.domain.trends.TrendChartData
import fr.candelaresi.serelina.domain.trends.TrendPoint

// Les graphiques des Tendances dans le format de l'API (B-112). Les séries et les chiffres, communs avec le Journal : `HistoryView`.

internal fun TrendChartData.toResponse() = TrendChartResponse(
    chart = chart.code,
    series = series.map { it.toResponse() },
    figures = figures.map { it.toResponse() },
    points = points.map { it.toResponse() },
    doses = doses.map { it.toResponse() },
)

private fun TrendPoint.toResponse() = TrendPointResponse(at.toString(), value, label)
