package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.live.householdChanged
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.ProfileChanges
import fr.candelaresi.serelina.domain.account.ProfileCheck
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.updateProfile
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.renameAdultPerson
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/** `PATCH /me` (B-113 ; écrans H6.5, H6.6) : prénom, langue, unités, apparence. Les règles : [ProfileChanges]. */
class ProfileService(private val database: Database, private val clock: Clock) {
    fun update(accountId: AccountId, request: UpdateMeRequest) {
        val changes = when (val check = ProfileChanges.check(request.displayName, request.language, request.units, request.theme)) {
            is ProfileCheck.Invalid -> invalid(check.field, check.message)
            is ProfileCheck.Valid -> check.changes
        }
        val now = Instant.now(clock)
        database.central {
            updateProfile(accountId, changes, now)
            changes.displayName?.let { renameInHousehold(accountId, it, now) }
        }
    }

    /** Le prénom s'affiche aussi dans le foyer (membres, fiche adulte) : la fiche suit, et l'autre parent est prévenu. */
    private fun JdbcTransaction.renameInHousehold(accountId: AccountId, displayName: String, now: Instant) {
        val membership = findMembership(accountId) ?: return
        declare(Database.HOUSEHOLD_SETTING, membership.householdId.value.toString())
        membership.personId?.let { renameAdultPerson(membership.householdId, it, displayName, now) }
        householdChanged(membership.householdId, parentsOnly = true)
    }
}
