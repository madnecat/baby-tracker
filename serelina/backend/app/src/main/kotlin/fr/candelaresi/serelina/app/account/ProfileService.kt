package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.lockOwnHousehold
import fr.candelaresi.serelina.app.live.householdChanged
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.ProfileChanges
import fr.candelaresi.serelina.domain.account.ProfileResult
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.updateProfile
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.renameAdultPerson
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/** `PATCH /me` (B-113 ; écrans H6.5, H6.6) : prénom, langue, unités, apparence. Les règles : [ProfileChanges]. */
class ProfileService(private val database: Database, private val clock: Clock) {
    fun update(accountId: AccountId, request: UpdateMeRequest) {
        val changes = when (val check = ProfileChanges.check(request.displayName, request.language, request.units, request.theme)) {
            is ProfileResult.Invalid -> invalid(check.field, check.message)
            is ProfileResult.Valid -> check.changes
        }
        val now = Instant.now(clock)
        database.central {
            // Le prénom touche aussi le foyer : son verrou d'abord, pour qu'une invitation acceptée au même moment lise le bon.
            val newName = changes.displayName
            val membership = newName?.let { lockOwnHousehold(accountId) }
            updateProfile(accountId, changes, now)
            if (newName != null && membership != null) renameInHousehold(membership, newName, now)
        }
    }

    /** Le prénom s'affiche aussi dans le foyer (membres, fiche adulte) : la fiche suit, et l'autre parent est prévenu. */
    private fun JdbcTransaction.renameInHousehold(membership: MembershipRow, displayName: String, now: Instant) {
        membership.personId?.let { renameAdultPerson(membership.householdId, it, displayName, now) }
        householdChanged(membership.householdId, parentsOnly = true)
    }
}
