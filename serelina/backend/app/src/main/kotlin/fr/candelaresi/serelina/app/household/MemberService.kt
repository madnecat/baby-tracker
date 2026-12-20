package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.contract.ChangeRoleRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.Household
import fr.candelaresi.serelina.domain.household.MemberChange
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.household.createHouseholdForParent
import fr.candelaresi.serelina.persistence.household.deleteMembership
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.loadHousehold
import fr.candelaresi.serelina.persistence.household.lockHousehold
import fr.candelaresi.serelina.persistence.household.revokeInvitationsBy
import fr.candelaresi.serelina.persistence.household.updateMemberRole
import fr.candelaresi.serelina.persistence.live.LiveKind
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import java.time.Clock
import java.time.Instant
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * Changer le rôle d'un membre, le retirer du foyer (B-105 ; écrans H5.5, H5.6). La règle « au moins un
 * parent » est dans l'objet métier [Household] ; ici, la transaction, le verrou et l'enregistrement.
 */
class MemberService(
    private val database: Database,
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /** `PATCH /households/{h}/members/{accountId}`. `LAST_PARENT` s'il ne resterait aucun parent. */
    fun changeRole(accountId: AccountId, rawHouseholdId: String?, rawTarget: String?, request: ChangeRoleRequest) {
        val role = requestedRole(request.role)
        val id = access.parent(accountId, rawHouseholdId).householdId
        // Lu après le contrôle d'accès : un aidant reçoit 403, même avec un identifiant mal formé.
        val target = memberIdOf(rawTarget)
        val now = Instant.now(clock)
        val changed = database.inHousehold(id) {
            when (load(id, accountId).changeRole(target, role)) {
                MemberChange.NotMember -> throw notFound()
                MemberChange.LastParent -> throw lastParent()
                MemberChange.Unchanged -> false
                is MemberChange.Done -> {
                    updateMemberRole(id, target, role, displayNameOf(target), now)
                    // Un parent passé aidant ne peut plus inviter : ses liens en attente ne marchent plus.
                    if (!role.managesHousehold) revokeInvitationsBy(id, target, now)
                    // Ses connexions du temps réel se ferment : l'app se reconnecte avec ses nouveaux droits.
                    publishLive(LiveSignal.Access(target))
                    publishLive(LiveSignal.Notice(id, LiveKind.HOUSEHOLD, parentsOnly = true))
                    true
                }
            }
        }
        if (changed) log(LogEvent.HOUSEHOLD_MEMBER_ROLE_CHANGED, id, target, role)
    }

    /**
     * `DELETE /households/{h}/members/{accountId}`. Ses saisies et sa fiche adulte restent dans ce foyer.
     * La personne retirée retrouve un foyer vide à elle, au fuseau de celui qu'elle quitte (décision de
     * Thomas du 2026-12-20) : l'app a toujours un foyer à afficher, et une nouvelle invitation marche pareil.
     */
    fun remove(accountId: AccountId, rawHouseholdId: String?, rawTarget: String?) {
        val id = access.parent(accountId, rawHouseholdId).householdId
        val target = memberIdOf(rawTarget)
        val now = Instant.now(clock)
        database.inHousehold(id) {
            val household = load(id, accountId)
            when (household.remove(target)) {
                MemberChange.NotMember -> throw notFound()
                MemberChange.LastParent -> throw lastParent()
                MemberChange.Unchanged -> Unit
                is MemberChange.Done -> {
                    val timezone = checkNotNull(findHousehold(id)).timezone
                    deleteMembership(id, target)
                    publishLive(LiveSignal.Access(target))
                    publishLive(LiveSignal.Notice(id, LiveKind.HOUSEHOLD, parentsOnly = true))
                    // Ses liens en attente ne marchent plus : il ne pourrait pas revenir par l'un d'eux.
                    revokeInvitationsBy(id, target, now)
                    // Déclare le nouveau foyer pour la fin de la transaction : rien ne s'écrit plus dans l'ancien.
                    createHouseholdForParent(target, displayNameOf(target), timezone, now)
                }
            }
        }
        log(LogEvent.HOUSEHOLD_MEMBER_REMOVED, id, target, role = null)
    }

    /** Le foyer verrouillé et ses membres ; l'auteur doit en être encore parent (revérifié sous le verrou). */
    private fun JdbcTransaction.load(id: HouseholdId, actor: AccountId): Household {
        // D'abord le verrou, puis la lecture des membres : elle voit l'état à jour.
        val household = if (lockHousehold(id)) loadHousehold(id) else null
        if (household == null || !household.isMember(actor)) {
            access.denied(id)
            throw notFound()
        }
        if (!household.canManage(actor)) {
            access.denied(id)
            throw forbiddenRole()
        }
        return household
    }

    private fun JdbcTransaction.displayNameOf(account: AccountId): String = checkNotNull(findAccount(account)).displayName

    private fun log(event: LogEvent, household: HouseholdId, target: AccountId, role: Role?) {
        AppLog.info(event, LogField.HOUSEHOLD_ID to household.value, LogField.TARGET_ACCOUNT_ID to target.value, LogField.ROLE to role?.code)
    }
}
