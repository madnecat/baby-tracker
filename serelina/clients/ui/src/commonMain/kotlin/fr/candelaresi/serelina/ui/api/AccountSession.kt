package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.DeleteAccountRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.InvitationTokenRequest
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.ui.platform.deviceRegion
import fr.candelaresi.serelina.ui.time.deviceTimeZone
import fr.candelaresi.serelina.ui.units.Units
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
internal class AccountSession(private val client: ApiClient, private val region: () -> String? = ::deviceRegion) {
    private val current = MutableStateFlow<SessionState>(SessionState.Starting)

    /** Un `StateFlow` est une valeur qu'on peut observer, comme un `BehaviorSubject` : l'affichage suit chaque changement. */
    val state: StateFlow<SessionState> = current.asStateFlow()

    /**
     * Le mot de passe d'un compte pas encore confirmé, à joindre au lien de l'e-mail pour que la confirmation se fasse
     * toute seule. En mémoire seulement : l'app fermée entre-temps, l'écran du lien le redemande.
     */
    private var signupPassword: String? = null

    /** Change quand un appel a donné un compte plus récent que ce qu'une demande déjà partie peut rapporter. */
    private var revision = 0

    init {
        client.onSessionLost = ::forget
    }

    /**
     * Demande qui est connecté : à l'ouverture, au retour au premier plan, et quand le foyer change. Vrai si le serveur
     * a répondu.
     */
    suspend fun refresh(): Boolean {
        val askedIn = client.sessionNumber
        val asked = revision
        val result = client.get<MeResponse>(ApiPaths.ME)
        if (askedIn != client.sessionNumber || asked != revision) return result is ApiResult.Success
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

    /** Crée le compte, à confirmer par le lien de l'e-mail. Répond pareil que l'adresse soit inscrite ou non. */
    suspend fun signup(request: SignupRequest): ApiResult<Unit> {
        val result = client.post<_, Unit>(ApiPaths.AUTH_SIGNUP, request)
        if (result is ApiResult.Success) signupPassword = request.password
        return result
    }

    suspend fun login(email: String, password: String): ApiResult<MeResponse> {
        val result = keepSession(client.post(ApiPaths.AUTH_LOGIN, LoginRequest(email, password)))
        // Le bon mot de passe, sur une adresse pas confirmée : le lien va suivre.
        if (result.problem.refusal == ErrorCode.EMAIL_NOT_VERIFIED) signupPassword = password
        return result
    }

    /**
     * En cas de panne, la personne reste connectée et on le lui dit : sinon elle croirait sa session fermée, alors que
     * le serveur l'accepterait encore (sur le web, elle se rouvrirait même toute seule).
     */
    suspend fun logout(): ApiResult<Unit> {
        val result = client.post<Unit>(ApiPaths.AUTH_LOGOUT)
        val alreadyClosed = result.problem.refusal == ErrorCode.UNAUTHENTICATED
        if (result is ApiResult.Failure && !alreadyClosed) return result
        forget()
        return ApiResult.Success(Unit)
    }

    /**
     * Le lien de confirmation : crée le foyer au fuseau de l'appareil, ou rejoint celui de l'invitation. [password] : celui
     * de l'inscription, `null` pour celui que l'app a gardé.
     */
    suspend fun verifyEmail(token: String, password: String?): ApiResult<MeResponse> {
        val request = VerifyEmailRequest(token, deviceTimeZone(), password ?: signupPassword.orEmpty())
        val verified = keepSession(client.post(ApiPaths.AUTH_VERIFY_EMAIL, request))
        return if (verified is ApiResult.Success) withLocalUnits(verified) else verified
    }

    /** Un compte neuf est en métrique : il prend les unités du pays. En cas d'échec il y reste, et cela se change dans les Réglages. */
    private suspend fun withLocalUnits(verified: ApiResult.Success<MeResponse>): ApiResult<MeResponse> {
        val units = Units.ofRegion(region())
        if (units.code == verified.value.units) return verified
        return update(UpdateMeRequest(units = units.code)) as? ApiResult.Success ?: verified
    }

    /** Mot de passe oublié : le nouveau. Ferme les autres sessions du compte, et ouvre celle-ci. */
    suspend fun resetPassword(token: String, password: String): ApiResult<MeResponse> =
        keepSession(client.post(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM, PasswordResetConfirmRequest(token, password, deviceTimeZone())))

    /** Le compte change de foyer : la réponse dit lequel, sans attendre le temps réel. */
    suspend fun acceptInvitation(token: String): ApiResult<MeResponse> =
        keepAccount { client.post(ApiPaths.INVITATIONS_ACCEPT, InvitationTokenRequest(token)) }

    /** Le prénom, la langue, les unités, l'apparence. */
    suspend fun update(changes: UpdateMeRequest): ApiResult<MeResponse> = keepAccount { client.patch(ApiPaths.ME, changes) }

    /** Supprime le compte. Immédiat et définitif. */
    suspend fun delete(password: String): ApiResult<Unit> {
        val result = client.post<_, Unit>(ApiPaths.ME_DELETE, DeleteAccountRequest(password))
        if (result is ApiResult.Success) forget()
        return result
    }

    /** Commun aux appels qui répondent le compte. Déconnecté entre-temps : la réponse ne rouvre pas la session. */
    private suspend fun keepAccount(call: suspend () -> ApiResult<MeResponse>): ApiResult<MeResponse> {
        val askedIn = client.sessionNumber
        val result = call()
        if (result is ApiResult.Success && askedIn == client.sessionNumber) {
            revision++
            current.value = SessionState.SignedIn(result.value)
        }
        return result
    }

    /** Commun aux appels qui ouvrent une session. */
    private fun keepSession(result: ApiResult<SessionResponse>): ApiResult<MeResponse> {
        if (result is ApiResult.Success) {
            client.keepToken(result.value.token)
            signupPassword = null
            current.value = SessionState.SignedIn(result.value.me)
        }
        return result.map { it.me }
    }

    private fun forget() {
        client.keepToken(null)
        current.value = SessionState.SignedOut
    }
}
