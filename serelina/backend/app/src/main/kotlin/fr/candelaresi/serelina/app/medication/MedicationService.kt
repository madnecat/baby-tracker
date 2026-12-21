package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.live.medicationChanged
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.medication.MedicationForm
import fr.candelaresi.serelina.domain.medication.MedicationResult
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.activeMedications
import fr.candelaresi.serelina.persistence.household.archiveMedication
import fr.candelaresi.serelina.persistence.household.enabledFeaturesOf
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.insertMedication
import fr.candelaresi.serelina.persistence.household.lockMedication
import fr.candelaresi.serelina.persistence.household.updateMedication
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant

/**
 * Les fiches de médicament (B-108 ; api.md « Médicaments », écrans H2.13 à H2.17). Les règles sont dans
 * l'objet métier `Medication` (fiche) et `stateAt` (prochaine dose) ; ici, la transaction, les droits,
 * l'enregistrement et l'avis du temps réel. Donner une dose passe par les saisies (`EventService`).
 *
 * Lire : parents et aidants (un aidant ne voit que les enfants). Ajouter, modifier, retirer : parents seulement.
 */
class MedicationService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `GET …/persons/{p}/medications` (H2.13) : les fiches actives et leur état. */
    fun list(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?): List<MedicationResponse> {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val person = findPerson(member.householdId, personId) ?: throw notFound()
            if (member.role.seesChildrenOnly && person.kind != PersonKind.CHILD) throw notFound()
            medicationViews(member.householdId, activeMedications(member.householdId, personId), now)
        }
    }

    /** `POST …/persons/{p}/medications` (H2.15). Refusé si « Médicaments et température » est retirée pour cette personne. */
    fun create(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, request: MedicationRequest): MedicationResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val person = findPerson(household, personId) ?: throw notFound()
            if (Feature.MEDICATION_TEMPERATURE !in enabledFeaturesOf(household, personId)) throw ApiException(ErrorCode.FEATURE_DISABLED, "Medications are turned off for this person")
            val medication = Medication.create(MedicationId.random(), personId, person.kind, request.presetKey, request.toForm()).orThrow()
            insertMedication(household, medication, now)
            medicationChanged(household, personId, person.kind)
            medicationViews(household, listOf(medication), now).single()
        }
    }

    /** `PUT /households/{h}/medications/{id}` (H2.16) : le formulaire complet remplace la fiche. */
    fun replace(accountId: AccountId, rawHouseholdId: String?, rawMedicationId: String?, request: MedicationRequest): MedicationResponse {
        val medicationId = medicationIdOf(rawMedicationId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val current = activeMedication(household, medicationId)
            val edited = current.edit(request.toForm()).orThrow()
            if (edited != current) {
                updateMedication(household, edited, now)
                notifyChanged(household, edited)
            }
            medicationViews(household, listOf(edited), now).single()
        }
    }

    /** `DELETE /households/{h}/medications/{id}` (H2.17) : retire la fiche ; ses prises restent. */
    fun archive(accountId: AccountId, rawHouseholdId: String?, rawMedicationId: String?) {
        val medicationId = medicationIdOf(rawMedicationId)
        val now = Instant.now(clock)
        access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val current = activeMedication(household, medicationId)
            archiveMedication(household, medicationId, now)
            notifyChanged(household, current)
        }
    }

    /** La fiche active [medicationId], verrouillée ; `404` si elle n'existe pas ou a été retirée. */
    private fun JdbcTransaction.activeMedication(household: HouseholdId, medicationId: MedicationId): Medication =
        lockMedication(household, medicationId)?.takeUnless { it.archived }?.medication ?: throw notFound()

    private fun JdbcTransaction.notifyChanged(household: HouseholdId, medication: Medication) {
        val kind = checkNotNull(findPerson(household, medication.personId)).kind
        medicationChanged(household, medication.personId, kind)
    }
}

private fun medicationIdOf(raw: String?): MedicationId = raw?.let(::parseUuid)?.let(::MedicationId) ?: throw notFound()

private fun MedicationRequest.toForm() = MedicationForm(
    name = name,
    doseAmount = doseAmount?.let(BigDecimal::valueOf),
    doseUnit = doseUnit,
    intervalMinutes = intervalMinutes,
    daily = daily,
    maxDosesPer24h = maxDosesPer24h,
)

/** La fiche acceptée, ou `400 VALIDATION_FAILED` avec le champ en faute (le message ne recopie jamais la valeur). */
private fun MedicationResult.orThrow(): Medication = when (this) {
    is MedicationResult.Valid -> medication
    is MedicationResult.Invalid -> throw ApiException(ErrorCode.VALIDATION_FAILED, problem.message, problem.field)
}
