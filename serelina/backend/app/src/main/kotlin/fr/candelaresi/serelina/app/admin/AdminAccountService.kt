package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.account.AccountDeletion.deleteAccountAndSettleHousehold
import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.lockOwnHousehold
import fr.candelaresi.serelina.app.household.memberIdOf
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.contract.AdminAccountActionRequest
import fr.candelaresi.serelina.contract.AdminAccountHousehold
import fr.candelaresi.serelina.contract.AdminAccountResponse
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.SearchAccountRequest
import fr.candelaresi.serelina.contract.UnblockAccountRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.admin.AdminActionKind
import fr.candelaresi.serelina.domain.admin.AdminReason
import fr.candelaresi.serelina.domain.household.AccountClosure
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.accountCreatedAt
import fr.candelaresi.serelina.persistence.account.blockAccount
import fr.candelaresi.serelina.persistence.account.deleteAllSessions
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import fr.candelaresi.serelina.persistence.account.isAdmin
import fr.candelaresi.serelina.persistence.account.lastSessionUse
import fr.candelaresi.serelina.persistence.account.unblockAccount
import fr.candelaresi.serelina.persistence.admin.insertAdminAction
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.loadHousehold
import fr.candelaresi.serelina.persistence.household.revokeInvitationsBy
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/**
 * Les comptes vus par l'administration (B-114, H10.19) : en retrouver un par son adresse exacte, le bloquer, le
 * débloquer, le supprimer. Chaque action redemande le mot de passe et s'inscrit au journal dans sa transaction.
 */
class AdminAccountService(
    private val database: Database,
    private val access: AdminAccess,
    private val clock: Clock,
) {
    /** Le compte de cette adresse exacte (sans tenir compte des majuscules), ou `404`. */
    fun search(request: SearchAccountRequest): AdminAccountResponse {
        val email = EmailAddress.parse(request.email) ?: invalid("email", "E-mail address is not valid")
        return database.central {
            val account = findAccountByEmail(email) ?: throw notFound()
            account.toAdminResponse(
                household = householdOf(account.id),
                createdAt = checkNotNull(accountCreatedAt(account.id)),
                lastUsedAt = lastSessionUse(account.id),
                isAdmin = isAdmin(account.id),
            )
        }
    }

    private fun JdbcTransaction.householdOf(accountId: AccountId): AdminAccountHousehold? {
        val membership = findMembership(accountId) ?: return null
        declare(Database.HOUSEHOLD_SETTING, membership.householdId.toString())
        val ends = loadHousehold(membership.householdId).closeAccount(accountId) is AccountClosure.HouseholdEnds
        return AdminAccountHousehold(membership.householdId.toString(), membership.role.code, lastParent = ends)
    }

    /**
     * Bloque la connexion : ses sessions et son temps réel se ferment, ses invitations en attente sont annulées (comme
     * pour un parent retiré). Son foyer et ses données ne bougent pas. Déjà bloqué : rien ne change, rien n'est noté.
     */
    fun block(admin: AccountId, rawTarget: String?, request: AdminAccountActionRequest) {
        val reason = reasonOf(request.reason)
        access.confirmPassword(admin, request.adminPassword)
        val target = memberIdOf(rawTarget)
        val now = Instant.now(clock)
        val done = database.central {
            requireOrdinaryAccount(target)
            // Le foyer d'abord, puis le compte : le même ordre de verrous que partout.
            val household = lockOwnHousehold(target)?.householdId
            if (!blockAccount(target, now)) return@central false
            household?.let { revokeInvitationsBy(it, target, now) }
            deleteAllSessions(target)
            publishLive(LiveSignal.Access(target))
            insertAdminAction(admin, AdminActionKind.BLOCK, target, reason, now)
            true
        }
        if (done) log(admin, LogEvent.ADMIN_ACCOUNT_BLOCKED, target, reason)
    }

    /** Débloque la connexion. Pas bloqué : rien ne change, rien n'est noté. */
    fun unblock(admin: AccountId, rawTarget: String?, request: UnblockAccountRequest) {
        access.confirmPassword(admin, request.adminPassword)
        val target = memberIdOf(rawTarget)
        val now = Instant.now(clock)
        val done = database.central {
            findAccount(target) ?: throw notFound()
            unblockAccount(target, now).also { if (it) insertAdminAction(admin, AdminActionKind.UNBLOCK, target, null, now) }
        }
        if (done) log(admin, LogEvent.ADMIN_ACCOUNT_UNBLOCKED, target, null)
    }

    /** Supprime le compte, comme `POST /me/delete` : immédiat et définitif, le foyer part avec son dernier parent. */
    fun delete(admin: AccountId, rawTarget: String?, request: AdminAccountActionRequest) {
        val reason = reasonOf(request.reason)
        access.confirmPassword(admin, request.adminPassword)
        val target = memberIdOf(rawTarget)
        val now = Instant.now(clock)
        val deleted = database.central {
            requireOrdinaryAccount(target)
            val deleted = deleteAccountAndSettleHousehold(target, now) ?: throw notFound()
            insertAdminAction(admin, AdminActionKind.DELETE, target, reason, now)
            deleted
        }
        log(admin, LogEvent.ADMIN_ACCOUNT_DELETED, target, reason)
        deleted.endedHousehold?.let { household ->
            withAccount(admin) { AppLog.info(LogEvent.HOUSEHOLD_DELETED, LogField.HOUSEHOLD_ID to household.value) }
        }
    }

    /** Le compte existe et n'est pas administrateur : se bloquer soi-même enfermerait dehors. */
    private fun JdbcTransaction.requireOrdinaryAccount(target: AccountId) {
        findAccount(target) ?: throw notFound()
        if (isAdmin(target)) throw ApiException(ErrorCode.ADMIN_ACCOUNT_PROTECTED, "An administrator account cannot be blocked or deleted here")
    }

    private fun reasonOf(raw: String): AdminReason =
        AdminReason.parse(raw) ?: invalid("reason", "Must be one of ${AdminReason.entries.joinToString { it.code }}")

    private fun log(admin: AccountId, event: LogEvent, target: AccountId, reason: AdminReason?) = withAccount(admin) {
        AppLog.info(event, LogField.TARGET_ACCOUNT_ID to target.value, LogField.REASON to reason?.code)
    }
}
