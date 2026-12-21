package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.contract.GrowthCurvePoint
import fr.candelaresi.serelina.contract.GrowthCurvesResponse
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.domain.growth.GrowthIndicator
import fr.candelaresi.serelina.domain.growth.WhoCurves
import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.persistence.household.GrowthMeasurementRow
import fr.candelaresi.serelina.persistence.household.PersonRow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// La croissance d'un enfant dans le format de l'API (B-109, H4.6) : ses mesures et les courbes OMS de sa référence.

/** `GET …/growth` : les mesures de [child] et, si sa référence est connue, les courbes jusqu'à son âge plus un mois. */
internal fun growthView(child: PersonRow, measurements: List<GrowthMeasurementRow>, today: LocalDate): GrowthResponse {
    val birthDate = child.birthDate
    val reference = GrowthReference.of(child.sex, child.growthReference)
    return GrowthResponse(
        birthDate = birthDate?.toString(),
        reference = reference?.code,
        percentiles = WhoCurves.PERCENTILES,
        curves = if (birthDate != null && reference != null) curves(reference, WhoCurves.untilMonthFor(birthDate, today)) else null,
        measurements = if (birthDate == null) emptyList() else measurements.map { it.toResponse(birthDate) },
    )
}

/**
 * Une mesure ; [birthDate] place le point sur l'axe des âges. Si la naissance a été corrigée après coup pour une
 * date plus tardive que la mesure, son âge vaut 0 (le point reste au début de la courbe, la mesure reste corrigeable).
 */
internal fun GrowthMeasurementRow.toResponse(birthDate: LocalDate) = GrowthMeasurementResponse(
    id = measurement.id.toString(),
    personId = measurement.personId.toString(),
    measuredOn = measurement.measuredOn.toString(),
    ageDays = ChronoUnit.DAYS.between(birthDate, measurement.measuredOn).coerceAtLeast(0).toInt(),
    weightG = measurement.weightG,
    lengthMm = measurement.lengthMm,
    headCircumferenceMm = measurement.headCircumferenceMm,
    notes = measurement.notes,
    enteredBy = enteredBy?.toString(),
)

private fun curves(reference: GrowthReference, untilMonth: Int) = GrowthCurvesResponse(
    weight = curve(GrowthIndicator.WEIGHT, reference, untilMonth),
    length = curve(GrowthIndicator.LENGTH, reference, untilMonth),
    headCircumference = curve(GrowthIndicator.HEAD_CIRCUMFERENCE, reference, untilMonth),
)

private fun curve(indicator: GrowthIndicator, reference: GrowthReference, untilMonth: Int): List<GrowthCurvePoint> =
    WhoCurves.curve(indicator, reference, untilMonth).map { GrowthCurvePoint(it.ageMonths, it.values) }
