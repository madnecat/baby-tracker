package fr.candelaresi.serelina.ui.provisional

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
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
import fr.candelaresi.serelina.ui.live.LiveResource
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
            .verticalScroll(rememberScrollState()).padding(Space.l).widthIn(max = 420.dp),
        Arrangement.spacedBy(Space.l),
    ) {
        Text("Connexion et temps réel", style = Serelina.type.screenTitle)
        when (val state = session) {
            SessionState.Starting -> InfoNote("Qui est connecté ? On demande au serveur…")
            is SessionState.Unavailable -> InfoNote(problemText(state.problem) + " L'app réessaie toute seule.")
            SessionState.SignedOut -> LoginForm(app)
            is SessionState.SignedIn -> SignedIn(app, state.me)
        }
        SecondaryButton("Revenir", onClose, Modifier.fillMaxWidth())
    }
}

/** Rempli avec le parent du foyer de démo (serelina/README.md) : des identifiants fictifs, de la base locale seulement. */
@Composable
private fun LoginForm(app: AppModel) {
    val email = rememberTextFieldState("camille.demo@example.test")
    val password = rememberTextFieldState("serelina-demo-2026")
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<ApiProblem?>(null) }
    var sending by remember { mutableStateOf(false) }

    TextField(email, "E-mail")
    TextField(password, "Mot de passe", password = true, error = problem?.let { loginProblem(it) })
    PrimaryButton(
        "Se connecter",
        onClick = {
            sending = true
            scope.launch {
                problem = app.session.login(email.text.toString(), password.text.toString()).problem
                sending = false
            }
        },
        Modifier.fillMaxWidth(),
        enabled = !sending,
    )
}

@Composable
private fun loginProblem(problem: ApiProblem): String =
    if (problem is ApiProblem.Refused && problem.code == ErrorCode.INVALID_CREDENTIALS) "E-mail ou mot de passe faux." else problemText(problem)

/** L'exemple à suivre pour un écran qui charge des données : l'appel et l'état ici, l'affichage dans le `@Composable`. */
private class HouseholdModel(app: AppModel, householdId: String) : ViewModel() {
    val household = LiveResource(
        viewModelScope,
        app.live.notices,
        // Le nombre de saisies de chaque membre change aussi avec une saisie.
        concerns = { it.kind == LiveKind.HOUSEHOLD || it.kind == LiveKind.EVENT },
        load = { app.api.household(householdId) },
    )
}

@Composable
private fun SignedIn(app: AppModel, me: MeResponse) {
    val scope = rememberCoroutineScope()
    var logoutProblem by remember { mutableStateOf<ApiProblem?>(null) }
    ListCard {
        ListRow("Connecté", value = me.displayName, divider = true)
        ListRow("Rôle", value = me.household?.role)
    }
    // Un modèle par foyer : la clé en crée un neuf si le compte change de foyer.
    me.household?.let { Members(viewModel(key = it.id) { HouseholdModel(app, it.id) }) }
    Notices(app)
    SecondaryButton(
        "Se déconnecter",
        onClick = { scope.launch { logoutProblem = (app.session.logout() as? ApiResult.Failure)?.problem } },
        Modifier.fillMaxWidth(),
    )
    logoutProblem?.let { InfoNote(problemText(it)) }
}

@Composable
private fun Members(model: HouseholdModel) {
    val household by model.household.state.collectAsStateWithLifecycle()
    household.problem?.let { InfoNote(problemText(it)) }
    household.value?.let { value ->
        ListCard {
            value.members.forEachIndexed { index, member ->
                ListRow(member.displayName, value = "${member.entryCount} saisies", divider = index < value.members.lastIndex)
            }
        }
    }
}

/** Les derniers avis reçus : `ready` à chaque connexion, puis un par changement fait sur un autre appareil. */
@Composable
private fun Notices(app: AppModel) {
    val kinds = remember { mutableStateListOf<String>() }
    LaunchedEffect(app) { app.live.notices.collect { kinds.add(it.kind) } }
    InfoNote("Avis du temps réel : " + if (kinds.isEmpty()) "aucun pour l'instant" else kinds.takeLast(8).joinToString(" · "))
}
