package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.account.isAdmin
import fr.candelaresi.serelina.persistence.household.PersonRow
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.listPersons

/** Le compte connecté tel que l'app le voit : `GET /me`, et la réponse d'une connexion (B-103). */
class MeService(private val database: Database) {
    /** `GET /me` : le compte, son foyer et les personnes qu'il peut voir (les enfants seulement pour un aidant). */
    fun of(accountId: AccountId): MeResponse {
        val (account, admin) = database.central { (findAccount(accountId) ?: throw unauthenticated()) to isAdmin(accountId) }
        val membership = database.asAccount(accountId) { findMembership(accountId) }
        val household = membership?.let { m ->
            database.inHousehold(m.householdId) {
                val h = findHousehold(m.householdId) ?: return@inHousehold null
                val persons = listPersons(childrenOnly = m.role == Role.CAREGIVER)
                MeHousehold(
                    id = h.id.value.toString(),
                    timezone = h.timezone.value,
                    role = m.role.code,
                    persons = persons.map { it.toMePerson() },
                )
            }
        }
        return MeResponse(
            id = account.id.value.toString(),
            displayName = account.displayName,
            email = account.email.value,
            language = account.language,
            units = account.units,
            theme = account.theme,
            healthConsentAt = account.healthConsentAt?.toString(),
            isAdmin = admin,
            household = household,
        )
    }
}

/** Une personne telle que l'API la montre (`GET /me`, `GET /households/{h}`). */
internal fun PersonRow.toMePerson() = MePerson(
    id = id.value.toString(),
    kind = kind,
    displayName = displayName,
    sex = sex,
    birthDate = birthDate?.toString(),
    dueDate = dueDate?.toString(),
)
