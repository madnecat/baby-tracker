package fr.candelaresi.serelina.ui.growth

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.GrowthCurvePoint
import fr.candelaresi.serelina.contract.GrowthCurvesResponse
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.growth_head
import fr.candelaresi.serelina.ui.resources.growth_length
import fr.candelaresi.serelina.ui.resources.growth_weight
import fr.candelaresi.serelina.ui.units.lengthText
import fr.candelaresi.serelina.ui.units.weightText
import kotlin.math.abs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.StringResource

/** Le mois moyen des tables de l'OMS. */
private const val DAYS_PER_MONTH = 30.4375f

/**
 * Ce qui se mesure. Les valeurs sont en grammes ou en millimètres, comme au serveur. [range] : ce qu'il accepte.
 * [first] : d'où partir sans aucune mesure ni courbe. [curveEnd] : le mois où s'arrêtent les courbes de l'OMS.
 */
internal enum class MeasureKind(val label: StringResource, val range: IntRange, val first: Int, val usual: IntRange, val curveEnd: Int) {
    Weight(Res.string.growth_weight, 200..60_000, 3500, 3000..7000, 60),
    Length(Res.string.growth_length, 150..1800, 500, 480..650, 24),
    Head(Res.string.growth_head, 150..700, 350, 340..430, 60),
    ;

    fun of(measurement: GrowthMeasurementResponse): Int? = when (this) {
        Weight -> measurement.weightG
        Length -> measurement.lengthMm
        Head -> measurement.headCircumferenceMm
    }

    fun of(curves: GrowthCurvesResponse): List<GrowthCurvePoint> = when (this) {
        Weight -> curves.weight
        Length -> curves.length
        Head -> curves.headCircumference
    }

    /** La dernière fois qu'il a été mesuré. */
    fun latest(growth: GrowthResponse): GrowthMeasurementResponse? = growth.measurements.lastOrNull { of(it) != null }

    /** La valeur d'où partir pour une première mesure : le milieu des courbes à cet âge. */
    fun start(growth: GrowthResponse, ageMonths: Float): Int {
        val median = growth.percentiles.indexOf(MEDIAN)
        val curve = growth.curves?.let { of(it) }.orEmpty()
        return curve.minByOrNull { abs(it.ageMonths - ageMonths) }?.values?.getOrNull(median)?.let { it / ROUND * ROUND } ?: first
    }

    companion object {
        const val MEDIAN = 50
        private const val ROUND = 10
    }
}

/** « 5,9 kg », « 60 cm ». */
@Composable
internal fun measureText(kind: MeasureKind, value: Int) = if (kind == MeasureKind.Weight) weightText(value) else lengthText(value)

internal val GrowthMeasurementResponse.date: LocalDate get() = LocalDate.parse(measuredOn)

/** Sa place sur l'axe des courbes. */
internal val GrowthMeasurementResponse.ageMonths: Float get() = ageDays / DAYS_PER_MONTH

internal fun ageInMonths(birth: LocalDate, day: LocalDate): Float = birth.daysUntil(day).coerceAtLeast(0) / DAYS_PER_MONTH
