package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.day.CalendarDay
import java.time.Instant
import java.time.LocalDate

/** L'unité d'une valeur, pour que l'app la formate (« 13 h 20 », « 8 », « 120 ml », « 38,1 °C »). */
enum class TrendUnit(val code: String) {
    MINUTES("minutes"), COUNT("count"), MILLILITRES("ml"), PERCENT("percent"), TENTHS_CELSIUS("tenthsC"),
}

/** Une série : une valeur par jour (`null` : rien à mesurer ce jour-là), et sa moyenne par jour. */
data class TrendSeries(val key: String, val unit: TrendUnit, val values: List<Long?>, val average: Double?)

/** Un chiffre de la carte ou de la vue en grand (H4.4 : trois chiffres). */
data class TrendFigure(val key: String, val unit: TrendUnit, val value: Double?)

/** Une mesure de la courbe de température (48 h) ; [label] : le nom du médicament pour une prise. */
data class TrendPoint(val at: Instant, val value: Long?, val label: String?)

/** Un graphique prêt à dessiner. [points] et [doses] : seulement pour la température (48 h, pas de jours). */
data class TrendChartData(
    val chart: TrendChart,
    val series: List<TrendSeries>,
    val figures: List<TrendFigure>,
    val points: List<TrendPoint> = emptyList(),
    val doses: List<TrendPoint> = emptyList(),
)

/**
 * Les jours d'une période et la règle des moyennes : la moyenne par jour se fait sur les **jours finis** (pas
 * aujourd'hui, en cours : le pointillé de H4.1) depuis la première saisie de la personne (un enfant de 3 jours n'a
 * pas de moyenne tirée vers zéro par 27 jours vides). Sans jour fini, pas de moyenne.
 */
class TrendDays(val days: List<CalendarDay>, private val now: Instant, private val firstEntry: LocalDate?) {
    /** Les index des jours qui comptent dans une moyenne. */
    val counted: List<Int> = days.indices.filter { i ->
        val day = days[i]
        !day.isPartial(now) && firstEntry != null && day.date >= firstEntry
    }

    /** Une valeur par jour ; `null` avant la première saisie de la personne et pour un jour pas encore commencé. */
    fun series(key: String, unit: TrendUnit, value: (CalendarDay) -> Long?): TrendSeries {
        val values = days.map { day -> if (firstEntry == null || day.date < firstEntry || day.from >= now) null else value(day) }
        return TrendSeries(key, unit, values, average(values))
    }

    /** La moyenne des jours comptés, en ignorant les jours sans valeur (`null`). */
    fun average(values: List<Long?>): Double? = counted.mapNotNull { values[it] }.takeIf { it.isNotEmpty() }?.average()

    /** Les jours comptés seulement (pour un chiffre fait sur toute la période). */
    fun countedDays(): List<CalendarDay> = counted.map { days[it] }
}
