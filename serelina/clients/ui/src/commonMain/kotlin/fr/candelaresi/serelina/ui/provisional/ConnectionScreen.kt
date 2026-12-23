package fr.candelaresi.serelina.ui.provisional

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlinx.coroutines.launch

/**
 * L'essai de la connexion et du temps réel, dans les versions de test seulement. Provisoire : C-204 (Écran Bienvenue,
 * compte, onboarding, mot de passe oublié) fait la vraie connexion, et cet écran disparaît alors.
 */
@Composable
internal fun ConnectionScreen(app: AppModel, mode: ThemeMode, onClose: () -> Unit) = SerelinaTheme(mode) {
    val session by app.session.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().background(Serelina.surface.background).safeDrawingPadding()
            // Une colonne de téléphone au milieu, même sur une tablette ou sur le web.
            .verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 420.dp).padding(Space.l),
        Arrangement.spacedBy(Space.l),
    ) {
        Text("Connexion et temps réel", style = Serelina.type.screenTitle)
        when (val state = session) {
            SessionState.Starting -> InfoNote("Qui est connecté ? On demande au serveur…")
            is SessionState.Unavailable -> {
                val scope = rememberCoroutineScope()
                Failed(state.problem) { scope.launch { app.session.refresh() } }
            }
            SessionState.SignedOut -> LoginForm(viewModel { ConnectionModel(app) })
            is SessionState.SignedIn -> SignedIn(app, state.me, viewModel { ConnectionModel(app) })
        }
        SecondaryButton("Revenir", onClose, Modifier.fillMaxWidth())
    }
}

/** Un échec, et le bouton pour recommencer. */
@Composable
private fun Failed(problem: ApiProblem, onRetry: () -> Unit) {
    InfoNote(problemText(problem))
    SecondaryButton("Réessayer", onRetry, Modifier.fillMaxWidth())
}

/** L'appel en cours et son échec : dans un `ViewModel`, ils survivent à une fenêtre recréée. */
private class ConnectionModel(private val app: AppModel) : ViewModel() {
    var sending by mutableStateOf(false)
        private set
    var problem by mutableStateOf<ApiProblem?>(null)
        private set

    fun login(email: String, password: String) = send { app.session.login(email, password) }

    fun logout() = send { app.session.logout() }

    private fun send(call: suspend () -> ApiResult<*>) {
        sending = true
        viewModelScope.launch {
            problem = call().problem
            sending = false
        }
    }
}

/** Rempli avec le parent du foyer de démo (serelina/README.md) : des identifiants fictifs, de la base locale seulement. */
@Composable
private fun LoginForm(model: ConnectionModel) {
    val email = rememberTextFieldState("camille.demo@example.test")
    val password = rememberTextFieldState("serelina-demo-2026")
    val problem = model.problem
    // Seul ce refus parle du champ ; une panne s'affiche à part.
    val wrongPassword = problem is ApiProblem.Refused && problem.code == ErrorCode.INVALID_CREDENTIALS

    TextField(email, "E-mail")
    TextField(password, "Mot de passe", password = true, error = "E-mail ou mot de passe faux.".takeIf { wrongPassword })
    if (problem != null && !wrongPassword) InfoNote(problemText(problem))
    PrimaryButton(
        "Se connecter",
        onClick = { model.login(email.text.toString(), password.text.toString()) },
        Modifier.fillMaxWidth(),
        enabled = !model.sending,
    )
}

@Composable
private fun SignedIn(app: AppModel, me: MeResponse, connection: ConnectionModel) {
    ListCard {
        ListRow("Connecté", value = me.displayName, divider = true)
        ListRow("Rôle", value = me.household?.role)
    }
    me.household?.let { Members(viewModel(key = "${me.id}/${it.id}") { HouseholdModel(app, it.id) }) }
    Notices(app)
    SecondaryButton("Se déconnecter", connection::logout, Modifier.fillMaxWidth(), enabled = !connection.sending)
    connection.problem?.let { InfoNote(problemText(it)) }
}

private class HouseholdModel(app: AppModel, householdId: String) : ViewModel() {
    // Le nombre de saisies de chaque membre change aussi avec une saisie.
    val household = app.live.resource(viewModelScope, LiveKind.HOUSEHOLD, LiveKind.EVENT) { app.api.household(householdId) }
}

@Composable
private fun Members(model: HouseholdModel) {
    val household by model.household.state.collectAsStateWithLifecycle()
    household.problem?.let { Failed(it, model.household::reload) }
    household.value?.let { value ->
        ListCard {
            value.members.forEachIndexed { index, member ->
                ListRow(member.displayName, value = member.entryCount.toString(), divider = index < value.members.lastIndex)
            }
        }
    }
}

/** Les derniers avis reçus : `ready` à chaque connexion, puis un par changement fait sur un autre appareil. */
@Composable
private fun Notices(app: AppModel) {
    val kinds = remember { mutableStateListOf<String>() }
    LaunchedEffect(app) { app.live.notices.collect { kinds.add(it.kind) } }
    InfoNote("Avis du temps réel : " + if (kinds.isEmpty()) "aucun pour l’instant" else kinds.takeLast(8).joinToString(" · "))
}
