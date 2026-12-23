package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Qui est connecté : ce qui décide entre l'écran de bienvenue et Aujourd'hui. */
internal sealed interface SessionState {
    /** L'app vient de s'ouvrir, on ne sait pas encore. */
    data object Starting : SessionState
    data object SignedOut : SessionState

    /** Une session existe peut-être, mais le serveur n'a pas répondu à l'ouverture : proposer de réessayer, jamais de se reconnecter. */
    data class Unavailable(val problem: ApiProblem) : SessionState
    data class SignedIn(val me: MeResponse) : SessionState
}

/** Le compte connecté sur cet appareil. Une seule instance pour toute l'app. */
internal class AccountSession(private val client: ApiClient) {
    private val current = MutableStateFlow<SessionState>(SessionState.Starting)

    /** Un `StateFlow` est une valeur qu'on peut observer, comme un `BehaviorSubject` : l'affichage suit chaque changement. */
    val state: StateFlow<SessionState> = current.asStateFlow()

    /** Change à chaque connexion et déconnexion : la réponse à une question posée avant ne compte plus. */
    private var generation = 0

    init {
        client.onSessionLost = ::forget
    }

    /** Demande qui est connecté : à l'ouverture, au retour au premier plan, et quand le foyer change. */
    suspend fun refresh() {
        val asked = generation
        val result = client.get<MeResponse>(ApiPaths.ME)
        if (asked != generation) return
        when (result) {
            is ApiResult.Success -> current.value = SessionState.SignedIn(result.value)
            // Une panne passagère ne déconnecte pas : on garde ce qu'on savait.
            is ApiResult.Failure ->
                if (current.value !is SessionState.SignedIn) current.value = SessionState.Unavailable(result.problem)
        }
    }

    suspend fun login(email: String, password: String): ApiResult<MeResponse> =
        open(client.post(ApiPaths.AUTH_LOGIN, LoginRequest(email, password)))

    /** Le lien de confirmation de l'e-mail ouvre la session. [timezone] : celui du téléphone, pour le nouveau foyer. */
    suspend fun verifyEmail(token: String, timezone: String): ApiResult<MeResponse> =
        open(client.post(ApiPaths.AUTH_VERIFY_EMAIL, VerifyEmailRequest(token, timezone)))

    /** Choisir un nouveau mot de passe ouvre aussi la session. */
    suspend fun confirmPasswordReset(token: String, newPassword: String, timezone: String): ApiResult<MeResponse> =
        open(client.post(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM, PasswordResetConfirmRequest(token, newPassword, timezone)))

    /**
     * En cas de panne, la personne reste connectée et on le lui dit : sinon elle croirait sa session fermée, alors que
     * le serveur l'accepterait encore (sur le web, elle se rouvrirait même toute seule).
     */
    suspend fun logout(): ApiResult<Unit> {
        val result = client.post<Unit>(ApiPaths.AUTH_LOGOUT)
        val alreadyClosed = (result.problem as? ApiProblem.Refused)?.code == ErrorCode.UNAUTHENTICATED
        if (result is ApiResult.Failure && !alreadyClosed) return result
        forget()
        return ApiResult.Success(Unit)
    }

    private fun open(result: ApiResult<SessionResponse>): ApiResult<MeResponse> {
        if (result is ApiResult.Success) {
            generation++
            client.keepToken(result.value.token)
            current.value = SessionState.SignedIn(result.value.me)
        }
        return result.map { it.me }
    }

    private fun forget() {
        generation++
        client.keepToken(null)
        current.value = SessionState.SignedOut
    }
}
