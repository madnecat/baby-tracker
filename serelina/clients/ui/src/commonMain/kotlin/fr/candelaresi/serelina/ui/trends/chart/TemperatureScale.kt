package fr.candelaresi.serelina.ui.trends.chart

import fr.candelaresi.serelina.ui.units.fahrenheitTenths
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.datetime.plus

/** Au moins cette étendue, en dixièmes de °C : sinon, 0,2 °C de plus ressemblerait à une forte fièvre. */
private val Usual = 365..390

/** Où se pose chaque marque sur les 48 heures d'avant [now], dans l'unité affichée. Les graduations vont de [step] en [step], en dixièmes de degré. */
internal class TemperatureScale(marks: List<TemperatureMark>, private val now: Instant, private val metric: Boolean) {
    val step = if (metric) 10 else 20
    private val values = marks.mapNotNull { it.tenthsC }
    val lowest = shown(minOf(values.minOrNull() ?: Usual.first, Usual.first)).floorDiv(step) * step
    val highest = -(-shown(maxOf(values.maxOrNull() ?: Usual.last, Usual.last))).floorDiv(step) * step
    val range = lowest.toFloat()..highest.toFloat()

    fun shown(tenthsC: Int) = if (metric) tenthsC else fahrenheitTenths(tenthsC)

    /** De 0, il y a 48 heures, à 1, maintenant. */
    fun x(mark: TemperatureMark) = 1 - ((now - mark.at) / TemperaturePeriod).toFloat()

    /** De 0, en haut, à 1. Une prise est tout en bas. */
    fun y(mark: TemperatureMark) = mark.tenthsC?.let { 1 - (shown(it) - lowest).toFloat() / (highest - lowest) } ?: 1f
}

/** La marque la plus proche en [x]. À la même heure, une prise et une température : la plus proche en hauteur, si on la connaît. */
internal fun List<TemperatureMark>.nearest(scale: TemperatureScale, x: Float, y: Float?): Int? {
    fun far(index: Int) = abs(scale.x(this[index]) - x)
    val first = indices.minByOrNull(::far) ?: return null
    if (y == null) return first
    return indices.filter { far(it) <= far(first) + SAME_PLACE }.minBy { abs(scale.y(this[it]) - y) }
}

/** Trop près pour choisir du doigt sans regarder la hauteur. */
private const val SAME_PLACE = 0.04f
