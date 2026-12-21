package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.live.medicationChanged
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.activeMedications
import fr.candelaresi.serelina.persistence.household.archiveMedication
import fr.candelaresi.serelina.persistence.household.enabledFeaturesOf
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.lockMedicationNamed
import fr.candelaresi.serelina.persistence.household.lockPersonForEvents
import fr.candelaresi.serelina.persistence.household.restoreMedication
import fr.candelaresi.serelina.persistence.household.insertMedication
import fr.candelaresi.serelina.persistence.household.lockMedication
import fr.candelaresi.serelina.persistence.household.updateMedication
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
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

    /**
     * `POST …/persons/{p}/medications` (H2.15). Refusé si « Médicaments et température » est retirée pour cette
     * personne. Une seule fiche par préréglage (ou par nom pour « Autre… ») : sinon l'intervalle et le maximum ne
     * verraient pas les prises de l'autre. Déjà active : `MEDICATION_ALREADY_EXISTS` ; retirée : elle revient
     * (H2.17 « on peut le rajouter »), avec ses prises et les nouvelles valeurs.
     */
    fun create(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, request: MedicationRequest): SavedMedication {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            // La personne verrouillée : deux « Ajouter » en même temps passent l'un après l'autre.
            val kind = lockPersonForEvents(household, personId) ?: throw notFound()
            if (Feature.MEDICATION_TEMPERATURE !in enabledFeaturesOf(household, personId)) throw medicationsDisabled()
            val form = request.toForm()
            val candidate = Medication.create(MedicationId.random(), personId, kind, request.presetKey, form).orThrow()
            val existing = lockMedicationNamed(household, personId, candidate.presetKey, candidate.name)
            if (existing != null && !existing.archived) throw medicationAlreadyExists()
            val saved = if (existing != null) {
                existing.medication.edit(form).orThrow().also { restoreMedication(household, it, now) }
            } else {
                candidate.also { insertMedication(household, it, now) }
            }
            medicationChanged(household, personId, kind)
            SavedMedication(medicationViews(household, listOf(saved), now).single(), created = existing == null)
        }
    }

    /** `PUT /households/{h}/medications/{id}` (H2.16) : le formulaire complet remplace la fiche. */
    fun replace(accountId: AccountId, rawHouseholdId: String?, rawMedicationId: String?, request: MedicationRequest): MedicationResponse {
        val medicationId = medicationIdOf(rawMedicationId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val current = activeMedication(household, medicationId)
            val edited = current.edit(request.toForm()).orThrow()
            if (edited.name != current.name) {
                val other = lockMedicationNamed(household, current.personId, edited.presetKey, edited.name)
                if (other != null && other.medication.id != current.id && !other.archived) throw medicationAlreadyExists()
            }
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

/** Une fiche ajoutée (`201`) ou une fiche retirée qui revient (`200`). */
class SavedMedication(val medication: MedicationResponse, val created: Boolean)
