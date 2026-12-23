package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.SessionResponse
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

    init {
        client.onSessionLost = ::forget
    }

    /**
     * Demande qui est connecté : à l'ouverture, au retour au premier plan, et quand le foyer change. Vrai si le serveur
     * a répondu.
     */
    suspend fun refresh(): Boolean {
        val askedIn = client.sessionNumber
        val result = client.get<MeResponse>(ApiPaths.ME)
        if (askedIn != client.sessionNumber) return result is ApiResult.Success
        val known = current.value
        when (result) {
            is ApiResult.Success -> current.value = SessionState.SignedIn(result.value)
            // Une panne passagère ne change pas ce qu'on savait : ni déconnexion, ni formulaire de connexion effacé.
            is ApiResult.Failure ->
                if (known == SessionState.Starting || known is SessionState.Unavailable) {
                    current.value = SessionState.Unavailable(result.problem)
                }
        }
        return result is ApiResult.Success
    }

    suspend fun login(email: String, password: String): ApiResult<MeResponse> =
        keepSession(client.post(ApiPaths.AUTH_LOGIN, LoginRequest(email, password)))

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

    /** Aussi pour les autres appels qui ouvrent une session : lien de confirmation, nouveau mot de passe (C-204). */
    private fun keepSession(result: ApiResult<SessionResponse>): ApiResult<MeResponse> {
        if (result is ApiResult.Success) {
            client.keepToken(result.value.token)
            current.value = SessionState.SignedIn(result.value.me)
        }
        return result.map { it.me }
    }

    private fun forget() {
        client.keepToken(null)
        current.value = SessionState.SignedOut
    }
}
