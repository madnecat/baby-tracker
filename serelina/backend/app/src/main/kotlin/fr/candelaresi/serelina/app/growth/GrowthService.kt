package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.live.growthChanged
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.growth.GrowthMeasurement
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.GrowthMeasurementRow
import fr.candelaresi.serelina.persistence.household.PersonRow
import fr.candelaresi.serelina.persistence.household.deleteGrowthMeasurement
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.growthMeasurements
import fr.candelaresi.serelina.persistence.household.insertGrowthMeasurement
import fr.candelaresi.serelina.persistence.household.lockGrowthMeasurement
import fr.candelaresi.serelina.persistence.household.updateGrowthMeasurement
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/**
 * La croissance d'un enfant (B-109 ; api.md « Tendances et croissance », écrans H4.6 et H4.7). Les règles
 * d'une mesure sont dans l'objet métier `GrowthMeasurement`, les courbes dans `WhoCurves` ; ici, la transaction,
 * les droits, l'enregistrement et l'avis du temps réel. Parents seulement (Tendances), enfants seulement
 * (une fiche adulte répond `404`). La référence d'un enfant de sexe « non précisé » se choisit par
 * `PATCH …/persons/{p}` (B-106).
 */
class GrowthService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `GET …/persons/{p}/growth` (H4.6) : les mesures et les courbes OMS. */
    fun read(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?): GrowthResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val child = child(household, personId)
            growthView(child, growthMeasurements(household, personId), today(household, now))
        }
    }

    /**
     * `POST …/persons/{p}/growth` (H4.6 « + mesure ») ; refusé si « Croissance » est retirée pour cet enfant.
     * Pas idempotent (l'identifiant est tiré par le serveur) : un double envoi crée deux mesures, visibles et
     * supprimables (risque accepté, api.md ; le mode hors ligne, P-12, choisira peut-être l'identifiant côté app).
     */
    fun create(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, request: GrowthMeasurementRequest): GrowthMeasurementResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val child = child(household, personId)
            if (Feature.GROWTH !in child.features) throw growthDisabled()
            // Le formulaire est lu après les droits : un aidant ou un inconnu reçoit 403 ou 404, jamais 400.
            val measurement = GrowthMeasurement.create(GrowthMeasurementId.random(), personId, request.toForm(), child.birthDate, today(household, now)).orThrow()
            insertGrowthMeasurement(household, measurement, accountId, now)
            growthChanged(household, personId)
            GrowthMeasurementRow(measurement, accountId).toResponse(checkNotNull(child.birthDate))
        }
    }

    /** `PUT …/persons/{p}/growth/{id}` : corriger une mesure ; le formulaire complet la remplace. */
    fun replace(
        accountId: AccountId,
        rawHouseholdId: String?,
        rawPersonId: String?,
        rawMeasurementId: String?,
        request: GrowthMeasurementRequest,
    ): GrowthMeasurementResponse {
        val personId = personIdOf(rawPersonId)
        val measurementId = measurementIdOf(rawMeasurementId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val child = child(household, personId)
            val current = lockGrowthMeasurement(household, personId, measurementId) ?: throw notFound()
            val edited = current.measurement.edit(request.toForm(), child.birthDate, today(household, now)).orThrow()
            if (edited != current.measurement) {
                updateGrowthMeasurement(household, edited, now)
                growthChanged(household, personId)
            }
            current.copy(measurement = edited).toResponse(checkNotNull(child.birthDate))
        }
    }

    /** `DELETE …/persons/{p}/growth/{id}` : supprimer une mesure (définitivement). */
    fun delete(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, rawMeasurementId: String?) {
        val personId = personIdOf(rawPersonId)
        val measurementId = measurementIdOf(rawMeasurementId)
        access.inParentHousehold(accountId, rawHouseholdId) { household ->
            if (!deleteGrowthMeasurement(household, personId, measurementId)) throw notFound()
            growthChanged(household, personId)
        }
    }

    /** L'enfant [personId] du foyer ; `404` pour une fiche adulte ou une personne inconnue. */
    private fun JdbcTransaction.child(household: HouseholdId, personId: PersonId): PersonRow =
        findPerson(household, personId)?.takeIf { it.kind == PersonKind.CHILD } ?: throw notFound()

    private fun JdbcTransaction.today(household: HouseholdId, now: Instant): LocalDate = checkNotNull(findHousehold(household)).timezone.today(now)
}
