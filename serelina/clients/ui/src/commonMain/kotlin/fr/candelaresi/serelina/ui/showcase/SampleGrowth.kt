package fr.candelaresi.serelina.ui.showcase

import fr.candelaresi.serelina.contract.GrowthCurvePoint
import fr.candelaresi.serelina.contract.GrowthCurvesResponse
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.growth.GrowthReader
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.growth.MeasureForm
import fr.candelaresi.serelina.ui.growth.MeasureRemoval
import fr.candelaresi.serelina.ui.growth.ReferenceForm
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

/** Le milieu des courbes des filles, de la naissance à deux ans (kg × 100, mm), assez pour un exemple. */
private val MedianWeight = listOf(323, 419, 513, 585, 642, 690, 730, 764, 795, 822, 848, 872, 895, 917, 939, 960, 981, 1002, 1023, 1044, 1065, 1085, 1106, 1127, 1148)
private val MedianLength = listOf(491, 537, 571, 598, 621, 640, 657, 673, 687, 701, 715, 728, 740, 752, 764, 775, 786, 797, 807, 817, 827, 837, 846, 855, 864)
private val MedianHead = listOf(339, 365, 383, 395, 406, 415, 422, 428, 434, 438, 442, 446, 449, 451, 454, 457, 459, 461, 462, 464, 466, 467, 469, 470, 472)
private val Percentiles = listOf(3, 15, 50, 85, 97)

/** La croissance de la page de démonstration : ajouter, corriger et supprimer marchent ; les courbes ressemblent à celles de l'OMS. */
internal class SampleGrowth(private val person: MePerson, private val clock: HouseholdClock) : GrowthReader {
    private val birth = person.birthDate?.let(LocalDate::parse)
    private val flow = MutableStateFlow(Resource(GrowthResponse(person.birthDate, person.sex.takeIf { it != "unspecified" }, Percentiles, curves(), startMeasures())))
    override val growth: StateFlow<Resource<GrowthResponse>> = flow

    override fun retry() = Unit

    val session = GrowthSession(person, this, Form(), Removal(), Reference())

    private fun update(change: (GrowthResponse) -> GrowthResponse) {
        flow.value = Resource(change(flow.value.value!!))
    }

    private inner class Form : SampleSending<String>(), MeasureForm {
        override fun save(id: String?, measurement: GrowthMeasurementRequest) {
            val saved = with(measurement) { measure(id ?: "$measuredOn-${clock.now()}", LocalDate.parse(measuredOn), weightG, lengthMm, headCircumferenceMm, notes) }
            update { growth -> growth.copy(measurements = (growth.measurements.filter { it.id != saved.id } + saved).sortedBy { it.measuredOn }) }
            done = saved.id
        }
    }

    private inner class Removal : SampleSending<String>(), MeasureRemoval {
        override fun remove(id: String) {
            update { growth -> growth.copy(measurements = growth.measurements.filter { it.id != id }) }
            done = id
        }
    }

    private inner class Reference : SampleSending<ChildSex>(), ReferenceForm {
        override fun choose(reference: ChildSex) {
            update { it.copy(reference = reference.code, curves = curves(chosen = true)) }
            done = reference
        }
    }

    private fun measure(id: String, date: LocalDate, weightG: Int?, lengthMm: Int?, headMm: Int?, notes: String? = null) =
        GrowthMeasurementResponse(id, person.id, "$date", birth!!.daysUntil(date), weightG, lengthMm, headMm, notes)

    private fun startMeasures(): List<GrowthMeasurementResponse> {
        val from = birth ?: return emptyList()
        return listOf(
            measure("m1", from, 3300, 500, null),
            measure("m2", from.plus(33, DateTimeUnit.DAY), 4400, 540, 370, "pesée à la PMI, sans couche."),
            measure("m3", from.plus(63, DateTimeUnit.DAY), 5200, 570, null),
            measure("m4", from.plus(77, DateTimeUnit.DAY), null, null, 395),
        ).filter { it.measuredOn <= "${clock.today()}" }
    }

    private fun curves(chosen: Boolean = false): GrowthCurvesResponse? {
        val from = birth ?: return null
        if (!chosen && person.sex == "unspecified") return null
        val last = from.monthsUntil(clock.today()) + 1
        fun curve(median: List<Int>, factor: Int, spread: Double) = median.take(last + 1).mapIndexed { month, value ->
            GrowthCurvePoint(month, listOf(-1.88, -1.04, 0.0, 1.04, 1.88).map { (value * factor * (1 + it * spread)).roundToInt() })
        }
        return GrowthCurvesResponse(curve(MedianWeight, 10, 0.12), curve(MedianLength, 1, 0.036), curve(MedianHead, 1, 0.03))
    }
}
