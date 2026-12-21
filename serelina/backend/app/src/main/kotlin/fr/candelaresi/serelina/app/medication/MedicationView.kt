package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.contract.MedicationPresetResponse
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.MedicationStateResponse
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.medication.MedicationDoses
import fr.candelaresi.serelina.domain.medication.MedicationPreset
import fr.candelaresi.serelina.domain.medication.MedicationState
import fr.candelaresi.serelina.domain.medication.stateAt
import fr.candelaresi.serelina.persistence.household.doseTimes
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.findMedication
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

// Les fiches de médicament dans le format de l'API (B-108), avec leur état calculé à [now].

/** Les fiches [medications] du foyer, chacune avec son état (une seule lecture des prises pour toutes). */
internal fun JdbcTransaction.medicationViews(householdId: HouseholdId, medications: List<Medication>, now: Instant): List<MedicationResponse> {
    val timezone = checkNotNull(findHousehold(householdId)).timezone
    val personId = medications.firstOrNull()?.personId ?: return emptyList()
    check(medications.all { it.personId == personId }) { "medications of one person" }
    val doses = doseTimes(householdId, personId, medications.map { it.id }, now.minus(MedicationDoses.LOOKBACK))
    return medications.map { it.toResponse(it.stateAt(doses[it.id].orEmpty(), now, timezone)) }
}

/** La fiche [medicationId] et son état (réponse d'une prise, B-107), retirée ou non ; `null` si elle n'existe pas. */
internal fun JdbcTransaction.medicationView(householdId: HouseholdId, medicationId: MedicationId, now: Instant): MedicationResponse? =
    findMedication(householdId, medicationId)?.let { medicationViews(householdId, listOf(it.medication), now).single() }

private fun Medication.toResponse(state: MedicationState) = MedicationResponse(
    id = id.toString(),
    personId = personId.toString(),
    name = name,
    presetKey = presetKey,
    doseAmount = doseAmount?.toDouble(),
    doseUnit = doseUnit,
    intervalMinutes = intervalMinutes,
    daily = daily,
    maxDosesPer24h = maxDosesPer24h,
    state = MedicationStateResponse(
        canGiveNow = state.canGiveNow,
        nextPossibleAt = state.nextPossibleAt?.toString(),
        dosesLast24h = state.dosesLast24h,
        givenToday = state.givenToday,
        lastGivenAt = state.lastGivenAt?.toString(),
        recentDoseTimes = state.recentDoses.map { it.toString() },
    ),
)

internal fun MedicationPreset.toResponse() = MedicationPresetResponse(
    key = key,
    personKind = personKind.code,
    doseAmount = doseAmount?.toDouble(),
    doseUnit = doseUnit,
    intervalMinutes = intervalMinutes,
    daily = daily,
    maxDosesPer24h = maxDosesPer24h,
)
