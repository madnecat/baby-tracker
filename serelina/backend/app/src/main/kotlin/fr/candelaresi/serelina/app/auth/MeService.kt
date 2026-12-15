package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findHousehold
import fr.candelaresi.serelina.persistence.account.findMembership
import fr.candelaresi.serelina.persistence.account.isAdmin
import fr.candelaresi.serelina.persistence.account.listPersons

/** Le compte connecté tel que l'app le voit : `GET /me`, et la réponse d'une connexion (B-103). */
class MeService(private val database: Database) {
    /** `GET /me` : le compte, son foyer et les personnes qu'il peut voir (les enfants seulement pour un aidant). */
    fun of(accountId: AccountId): MeResponse {
        val (account, admin) = database.central { (findAccount(accountId) ?: throw unauthenticated()) to isAdmin(accountId) }
        val membership = database.asAccount(accountId) { findMembership(accountId) }
        val household = membership?.let { m ->
            database.inHousehold(m.householdId) {
                val h = findHousehold(m.householdId) ?: return@inHousehold null
                val persons = listPersons(childrenOnly = m.role == "caregiver")
                MeHousehold(
                    id = h.id.value.toString(),
                    timezone = h.timezone.value,
                    role = m.role,
                    persons = persons.map {
                        MePerson(
                            id = it.id.value.toString(),
                            kind = it.kind,
                            displayName = it.displayName,
                            sex = it.sex,
                            birthDate = it.birthDate?.toString(),
                            dueDate = it.dueDate?.toString(),
                        )
                    },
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
