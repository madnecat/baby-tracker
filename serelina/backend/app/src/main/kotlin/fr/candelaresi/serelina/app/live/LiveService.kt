package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall

/**
 * Qui peut se brancher au temps réel, et le rester (B-107 ; api.md « Temps réel ») :
 * - la même authentification que le reste (cookie du web, jeton des apps), membre du foyer demandé ;
 * - **origine vérifiée** avec le cookie : `X-Requested-With` ne protège pas ce `GET` ; seule l'origine du
 *   site de Serelina passe, et pas une connexion sans `Origin`. Les apps (`Authorization: Bearer`) ne sont pas concernées ;
 * - les droits sont revérifiés pendant la connexion ([stillAllowed]) : déconnexion, blocage, retrait du
 *   foyer, changement de rôle la ferment.
 */
class LiveService(
    private val sessions: SessionService,
    private val access: HouseholdAccess,
    private val webOrigin: String,
) {
    /** Avant l'ouverture de la connexion : `401`, `403` ou `404` en HTTP, comme les autres routes. */
    suspend fun admit(call: ApplicationCall): LiveConnection {
        val withCookie = call.request.headers[HttpHeaders.Authorization] == null
        if (withCookie && call.request.headers[HttpHeaders.Origin] != webOrigin) {
            throw ApiException(ErrorCode.ORIGIN_NOT_ALLOWED, "Live updates with a cookie only from the Serelina web app")
        }
        val session = call.session(sessions)
        val membership = blocking { access.member(session.accountId, call.parameters["householdId"]) }
        return LiveConnection(membership.householdId, session.accountId, session.tokenHash, membership.role)
    }

    /** La session est encore ouverte, et le compte toujours membre de ce foyer avec le même rôle. */
    fun stillAllowed(connection: LiveConnection): Boolean {
        if (!sessions.isStillOpen(connection.tokenHash)) return false
        val membership = access.currentMembership(connection.accountId)
        return membership != null && membership.householdId == connection.householdId && membership.role == connection.role
    }
}
