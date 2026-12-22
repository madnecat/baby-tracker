package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.growth.GrowthMeasurement
import java.math.BigDecimal
import java.time.Instant

/** Une mesure convertie, avec son auteur et sa date d'écriture dans la 0.20. */
class ConvertedGrowth(val measurement: GrowthMeasurement, val enteredBy: AccountId?, val createdAt: Instant)

// Les plages de la base (V002), plus larges que celles de l'app : une vieille mesure hors des plages de l'app est
// reprise telle quelle, et se corrige ensuite dans l'app (migration-0.20.md, « Croissance »).
private val WEIGHT_G = 1..200_000
private val LENGTH_MM = 1..2_500
private val HEAD_MM = 1..1_000

/** Kilogrammes en grammes, centimètres en millimètres. */
internal fun LegacyGrowth.convert(child: PersonId, enteredBy: AccountId?): ConvertedGrowth {
    val note = cleanNote(notes)
    if (note != null && codePoints(note) > GrowthMeasurement.NOTES_MAX) reject("notes : plus de ${GrowthMeasurement.NOTES_MAX} caractères")
    val weight = scaled(weightKg, 1_000, WEIGHT_G, "weight_kg")
    val length = scaled(heightCm, 10, LENGTH_MM, "height_cm")
    val head = scaled(headCircumferenceCm, 10, HEAD_MM, "head_circumference_cm")
    if (weight == null && length == null && head == null) reject("mesure vide")
    return ConvertedGrowth(
        GrowthMeasurement(GrowthMeasurementId.random(), child, legacyDate(measuredAt, "measured_at"), weight, length, head, note),
        enteredBy,
        legacyInstant(createdAt, "created_at"),
    )
}

private fun scaled(value: Double?, factor: Long, range: IntRange, column: String): Int? {
    // `BigDecimal.valueOf` : 4,35 kg reste 4,35 (et non 4,3499999…).
    val scaled = value?.let { BigDecimal.valueOf(it).multiply(BigDecimal(factor)).rounded() } ?: return null
    return scaled.takeIf { it in range } ?: reject("$column : valeur impossible")
}
