package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.auth.CurrentSession
import fr.candelaresi.serelina.app.auth.PasswordService
import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.isAdmin
import io.ktor.server.application.ApplicationCall

/**
 * Qui a le droit d'entrer dans `/admin/…` (B-114 ; docs/v1/api.md, « Administration ») : les comptes de la table
 * `admins`, remplie à la main sur le serveur. Les autres : `403 FORBIDDEN_ROLE`, loggé `authz.denied`.
 */
class AdminAccess(
    private val database: Database,
    private val sessions: SessionService,
    private val passwords: PasswordService,
) {
    /** La session de la requête, si c'est celle d'un administrateur. Première ligne de chaque route `/admin`. */
    suspend fun admin(call: ApplicationCall): CurrentSession {
        val session = call.session(sessions)
        blocking {
            if (!database.central { isAdmin(session.accountId) }) {
                withAccount(session.accountId) { AppLog.warn(LogEvent.AUTHZ_DENIED) }
                throw ApiException(ErrorCode.FORBIDDEN_ROLE, "Only administrators can do this")
            }
        }
        return session
    }

    /** Le mot de passe de l'administrateur, redemandé à chaque action sur un compte : 5 faux en 15 minutes au plus. */
    fun confirmPassword(admin: AccountId, password: String) {
        passwords.confirmPassword(admin, password, "adminPassword", ErrorCode.ADMIN_PASSWORD_WRONG)
    }
}
