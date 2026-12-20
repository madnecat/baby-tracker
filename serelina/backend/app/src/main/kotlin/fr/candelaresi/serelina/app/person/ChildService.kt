package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Child
import fr.candelaresi.serelina.domain.person.ChildChanges
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.contractionsEndAfterBirth
import fr.candelaresi.serelina.persistence.household.deleteChild
import fr.candelaresi.serelina.persistence.household.disableForAdults
import fr.candelaresi.serelina.persistence.household.enableUnsetFeatures
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.insertChild
import fr.candelaresi.serelina.persistence.household.lockChild
import fr.candelaresi.serelina.persistence.household.lockExpectedChildren
import fr.candelaresi.serelina.persistence.household.updateChild
import fr.candelaresi.serelina.persistence.live.LiveKind
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/**
 * Les enfants d'un foyer (B-106 ; api.md « Personnes et fonctions à la carte ») : ajouter (H7.4, H7.4 bis,
 * Foyer → Ajouter un enfant), modifier le profil (H5.3), le jour J (H7.10), supprimer. Parents seulement.
 * Les règles sont dans l'objet métier [Child] ; ici, la transaction, le jour du foyer et l'enregistrement.
 */
class ChildService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `POST /households/{h}/persons` : l'enfant, avec les fonctions essentielles activées d'office. */
    fun create(accountId: AccountId, rawHouseholdId: String?, request: CreateChildRequest): MePerson {
        val sex = sexOf(request.sex)
        val reference = growthReferenceOf(request.growthReference)
        val birthDate = dateOf("birthDate", request.birthDate)
        val dueDate = dateOf("dueDate", request.dueDate)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { id ->
            val child = Child.create(PersonId.random(), request.displayName, sex, birthDate, dueDate, reference, today(id, now)).orThrow()
            insertChild(id, child, now)
            enableUnsetFeatures(id, child.id, Feature.ESSENTIALS, now)
            householdChanged(id)
            personView(id, child.id)
        }
    }

    /** `PATCH /households/{h}/persons/{p}` : seuls les champs envoyés changent. */
    fun edit(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, request: UpdateChildRequest): MePerson {
        val changes = ChildChanges(
            displayName = request.displayName,
            sex = request.sex?.let(::sexOf),
            birthDate = dateOf("birthDate", request.birthDate),
            dueDate = dateOf("dueDate", request.dueDate),
            growthReference = growthReferenceOf(request.growthReference),
        )
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { id ->
            val child = lockChild(id, personIdOf(rawPersonId)) ?: throw notFound()
            updateChild(id, child.edit(changes, today(id, now)).orThrow(), now)
            householdChanged(id)
            personView(id, child.id)
        }
    }

    /**
     * `POST /households/{h}/persons/{p}/birth` : la naissance d'un enfant à venir. Active ses essentiels
     * (sauf ceux déjà choisis avant), et masque « Grossesse et contractions » des fiches adultes s'il ne
     * reste plus d'enfant à venir (l'historique reste).
     */
    fun birth(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, request: BirthRequest): MePerson {
        val birthDate = requiredDateOf("birthDate", request.birthDate)
        val sex = request.sex?.let(::sexOf)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { id ->
            val child = lockChild(id, personIdOf(rawPersonId)) ?: throw notFound()
            updateChild(id, child.born(birthDate, request.displayName, sex, today(id, now)).orThrow(), now)
            enableUnsetFeatures(id, child.id, Feature.ESSENTIALS, now)
            if (contractionsEndAfterBirth(lockExpectedChildren(id))) disableForAdults(id, Feature.CONTRACTIONS, now)
            householdChanged(id)
            personView(id, child.id)
        }
    }

    /** `DELETE /households/{h}/persons/{p}` : l'enfant et toutes ses saisies (confirmé dans l'app avant). */
    fun delete(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?) {
        val household = access.inParentHousehold(accountId, rawHouseholdId) { id ->
            val child = lockChild(id, personIdOf(rawPersonId)) ?: throw notFound()
            deleteChild(id, child.id)
            householdChanged(id)
            id
        }
        AppLog.info(LogEvent.HOUSEHOLD_CHILD_DELETED, LogField.HOUSEHOLD_ID to household.value)
    }

    /** Avis du temps réel (B-107) : les apps du foyer, aidants compris, rechargent `GET /me` (ses enfants). */
    private fun JdbcTransaction.householdChanged(id: HouseholdId) = publishLive(LiveSignal.Notice(id, LiveKind.HOUSEHOLD))

    /** Le jour en cours dans le fuseau du foyer (la règle : `HouseholdTimezone.today`, dans le domaine). */
    private fun JdbcTransaction.today(id: HouseholdId, now: Instant): LocalDate = checkNotNull(findHousehold(id)).timezone.today(now)
}
