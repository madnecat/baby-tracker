package fr.candelaresi.serelina.ui.growth.measure

import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.ui.growth.MeasureKind
import fr.candelaresi.serelina.ui.growth.date
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** La saisie d'une mesure. Une valeur `null` n'a pas été touchée : elle ne s'enregistre pas. */
@Serializable
internal data class MeasureDraft(
    val measuredOn: LocalDate,
    val otherDay: Boolean = false,
    val weightG: Int? = null,
    val lengthMm: Int? = null,
    val headMm: Int? = null,
) {
    val isEmpty get() = MeasureKind.entries.all { this[it] == null }

    operator fun get(kind: MeasureKind): Int? = when (kind) {
        MeasureKind.Weight -> weightG
        MeasureKind.Length -> lengthMm
        MeasureKind.Head -> headMm
    }

    fun with(kind: MeasureKind, value: Int?) = when (kind) {
        MeasureKind.Weight -> copy(weightG = value)
        MeasureKind.Length -> copy(lengthMm = value)
        MeasureKind.Head -> copy(headMm = value)
    }

    /** [notes] : reprises de l'ancienne app. La feuille ne les change pas, mais le serveur efface ce qu'on ne lui renvoie pas. */
    fun toRequest(notes: String?) = GrowthMeasurementRequest(measuredOn.toString(), weightG, lengthMm, headMm, notes)

    companion object {
        fun of(measurement: GrowthMeasurementResponse) =
            MeasureDraft(measurement.date, false, measurement.weightG, measurement.lengthMm, measurement.headCircumferenceMm)
    }
}
