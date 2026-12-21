package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.app.auth.unauthenticated
import fr.candelaresi.serelina.app.event.toResponse
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.toResponse
import fr.candelaresi.serelina.app.person.toMePerson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.ExportedAccount
import fr.candelaresi.serelina.contract.ExportedFreezerBag
import fr.candelaresi.serelina.contract.ExportedGrowthMeasurement
import fr.candelaresi.serelina.contract.ExportedHousehold
import fr.candelaresi.serelina.contract.ExportedMedication
import fr.candelaresi.serelina.contract.HouseholdExport
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.household.FreezerBagRow
import fr.candelaresi.serelina.persistence.household.GrowthMeasurementRow
import fr.candelaresi.serelina.persistence.household.HouseholdRow
import fr.candelaresi.serelina.persistence.household.MedicationRow
import fr.candelaresi.serelina.persistence.household.allEvents
import fr.candelaresi.serelina.persistence.household.allGrowthMeasurements
import fr.candelaresi.serelina.persistence.household.allMedications
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.freezerBags
import fr.candelaresi.serelina.persistence.household.listMembers
import fr.candelaresi.serelina.persistence.household.listPersons
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.time.LocalDate

// Le foyer dans le format de l'export (B-113). Le JSON est ce format tel quel (`JsonExport`) ; le CSV en est tiré (`CsvTables`).

/** Tout le foyer sauf les saisies ([exportedEvents]) : elles peuvent être très nombreuses et s'écrivent au fil de l'eau. */
internal fun JdbcTransaction.exportWithoutEvents(id: HouseholdId, accountId: AccountId, now: Instant): HouseholdExport {
    val household = findHousehold(id) ?: throw notFound()
    val today = household.timezone.today(now)
    return HouseholdExport(
        exportedAt = now.toString(),
        account = (findAccount(accountId) ?: throw unauthenticated()).toExport(),
        household = household.toExport(),
        members = listMembers(id).map { it.toResponse() },
        persons = listPersons(id, childrenOnly = false).map { it.toMePerson() },
        events = emptyList(),
        medications = allMedications(id).map { it.toExport() },
        growthMeasurements = allGrowthMeasurements(id).map { it.toExport() },
        freezerBags = freezerBags(id).sortedBy { it.bag.reference }.map { it.toExport(today) },
    )
}

internal fun JdbcTransaction.exportedEvents(id: HouseholdId): Sequence<EventResponse> = allEvents(id).map { it.toResponse() }

private fun Account.toExport() = ExportedAccount(
    id = id.toString(),
    displayName = displayName,
    email = email.value,
    language = language,
    units = units,
    theme = theme,
    healthConsentAt = healthConsentAt?.toString(),
)

private fun HouseholdRow.toExport() = ExportedHousehold(
    id = id.toString(),
    timezone = timezone.value,
    nightStart = nightStart.toString(),
    nightEnd = nightEnd.toString(),
    freezerEnabled = freezerEnabled,
)

private fun MedicationRow.toExport() = ExportedMedication(
    id = medication.id.toString(),
    personId = medication.personId.toString(),
    name = medication.name,
    presetKey = medication.presetKey,
    doseAmount = medication.doseAmount?.toDouble(),
    doseUnit = medication.doseUnit,
    intervalMinutes = medication.intervalMinutes,
    daily = medication.daily,
    maxDosesPer24h = medication.maxDosesPer24h,
    archived = archived,
)

private fun GrowthMeasurementRow.toExport() = ExportedGrowthMeasurement(
    id = measurement.id.toString(),
    personId = measurement.personId.toString(),
    measuredOn = measurement.measuredOn.toString(),
    weightG = measurement.weightG,
    lengthMm = measurement.lengthMm,
    headCircumferenceMm = measurement.headCircumferenceMm,
    notes = measurement.notes,
    enteredBy = enteredBy?.toString(),
)

private fun FreezerBagRow.toExport(today: LocalDate) = ExportedFreezerBag(
    id = bag.id.toString(),
    reference = bag.reference,
    quantityMl = bag.quantityMl,
    frozenOn = bag.frozenOn.toString(),
    expiresOn = bag.expiresOn.toString(),
    status = bag.shownStatus(today).code,
    statusAt = bag.statusAt?.toString(),
    notes = bag.notes,
    enteredBy = enteredBy?.toString(),
)
