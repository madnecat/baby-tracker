package fr.candelaresi.serelina.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.error
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.account.ConfirmEmailModel
import fr.candelaresi.serelina.ui.account.ConfirmEmailScreen
import fr.candelaresi.serelina.ui.account.ForgotPasswordModel
import fr.candelaresi.serelina.ui.account.ForgotPasswordScreen
import fr.candelaresi.serelina.ui.account.LoginModel
import fr.candelaresi.serelina.ui.account.LoginScreen
import fr.candelaresi.serelina.ui.account.NewPasswordModel
import fr.candelaresi.serelina.ui.account.NewPasswordScreen
import fr.candelaresi.serelina.ui.account.PasswordChangedScreen
import fr.candelaresi.serelina.ui.account.ResetLinkSentScreen
import fr.candelaresi.serelina.ui.account.SignupModel
import fr.candelaresi.serelina.ui.account.SignupScreen
import fr.candelaresi.serelina.ui.account.VerifyEmailModel
import fr.candelaresi.serelina.ui.account.VerifyEmailScreen
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.invitation.InvitationExits
import fr.candelaresi.serelina.ui.invitation.InvitationModel
import fr.candelaresi.serelina.ui.invitation.InvitationScreen
import fr.candelaresi.serelina.ui.invitation.JoinScreen
import fr.candelaresi.serelina.ui.nochild.NoChildActions
import fr.candelaresi.serelina.ui.onboarding.ChildScreen
import fr.candelaresi.serelina.ui.onboarding.FeaturesModel
import fr.candelaresi.serelina.ui.onboarding.FeaturesScreen
import fr.candelaresi.serelina.ui.onboarding.InviteModel
import fr.candelaresi.serelina.ui.onboarding.InviteScreen
import fr.candelaresi.serelina.ui.onboarding.NowWhatScreen
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.provisional.ProvisionalHousehold
import fr.candelaresi.serelina.ui.provisional.ProvisionalMain
import fr.candelaresi.serelina.ui.provisional.SampleHousehold
import fr.candelaresi.serelina.ui.showcase.ShowcaseScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.householdToday
import fr.candelaresi.serelina.ui.welcome.AnnouncementModel
import fr.candelaresi.serelina.ui.welcome.LanguageChoice
import fr.candelaresi.serelina.ui.welcome.WelcomeDoors
import fr.candelaresi.serelina.ui.welcome.WelcomeScreen
import kotlinx.coroutines.launch

/** Ce dont les écrans hors des onglets ont besoin. [me] : `null` sans compte. */
internal class AreaScope(
    val app: AppModel,
    val platform: AppPlatform,
    val stack: AreaStack,
    val me: MeResponse?,
    val language: LanguageChoice,
    val mode: ThemeMode,
    val onMode: (ThemeMode) -> Unit,
)

/** Le plan de l'app hors des onglets : quel écran pour chaque étape, et où il mène. Aucune mise en page ici. */
@Composable
internal fun AreaContent(area: Area, scope: AreaScope) = when (area) {
    Area.Showcase -> with(scope) {
        // Remplace tout : dans la navigation, glisser depuis le bord ne doit pas en sortir.
        ShowcaseScreen(mode, onMode, onClose = { stack.back() }, onOpenNavigation = { stack.restart(Area.ShowcaseNavigation) })
    }
    Area.ShowcaseNavigation -> with(scope) {
        ProvisionalMain(mode, onMode, SampleHousehold, onQuit = { stack.restart(Area.Welcome, Area.Showcase) })
    }
    // Le dégradé est hors des thèmes ; sur une grande fenêtre, la page à côté est claire.
    Area.Welcome -> SerelinaTheme { Welcome(scope) }
    is Area.NeedsAccount -> SerelinaTheme(scope.mode) { scope.me?.let { AccountAreas(area, scope, it) } ?: Unit }
    else -> SerelinaTheme(scope.mode) { EntranceAreas(area, scope) }
}

@Composable
private fun Welcome(scope: AreaScope) = with(scope) {
    WelcomeScreen(
        WelcomeDoors(
            onSignup = { stack.open(Area.Signup()) },
            onLogin = { stack.open(Area.Login()) },
            onInvitation = { stack.open(Area.Join) },
        ),
        viewModel(key = language.current.code) { AnnouncementModel(app.api, platform.settings, language.current) },
        language,
        onLogoLongPress = if (platform.testBuild) ({ stack.open(Area.Showcase) }) else null,
    )
}

/** Sans compte, ou pas encore : créer, se connecter, retrouver son mot de passe, rejoindre un foyer. */
@Composable
private fun EntranceAreas(area: Area, scope: AreaScope) {
    val app = scope.app
    val stack = scope.stack
    val back = { stack.back(area) }
    when (area) {
        is Area.Signup -> SignupScreen(
            area.email,
            viewModel { SignupModel(app.api, area.invitation) },
            back,
            onSent = { stack.open(Area.ConfirmEmail(it, area.invitation)) },
        )
        is Area.ConfirmEmail -> ConfirmEmailScreen(
            area.email,
            viewModel { ConfirmEmailModel(app.api, area.email) },
            scope.platform.device,
            back,
            onChangeEmail = { stack.restart(Area.Welcome, Area.Signup(area.email, area.invitation)) },
        )
        is Area.VerifyEmail -> VerifyEmailScreen(
            viewModel { VerifyEmailModel(app.session, app.api, area.token) },
            onVerified = { stack.restart(if (it.hasOwnEmptyHousehold) Area.NowWhat else Area.Main) },
            onResent = { stack.restart(Area.Welcome, Area.ConfirmEmail(it)) },
            onLogin = { stack.restart(Area.Welcome, Area.Login()) },
        )
        is Area.Login -> LoginScreen(
            area.email,
            viewModel { LoginModel(app.session) },
            back,
            onForgot = { stack.open(Area.ForgotPassword(it)) },
            onConfirmEmail = { stack.open(Area.ConfirmEmail(it)) },
            // L'invitation se confirme une fois connecté : on voit alors si ce compte peut rejoindre le foyer.
            onLoggedIn = {
                if (area.invitation == null) stack.restart(Area.Main) else stack.restart(Area.Main, Area.Invitation(area.invitation))
            },
        )
        is Area.ForgotPassword -> ForgotPasswordScreen(
            area.email,
            viewModel { ForgotPasswordModel(app.api) },
            back,
            onSent = { stack.open(Area.ResetLinkSent(it)) },
        )
        is Area.ResetLinkSent -> ResetLinkSentScreen(
            area.email,
            viewModel { ForgotPasswordModel(app.api) },
            back,
            onLogin = { stack.restart(Area.Welcome, Area.Login(area.email)) },
        )
        is Area.NewPassword -> NewPasswordScreen(
            viewModel { NewPasswordModel(app.session, app.api, area.token) },
            onChanged = { stack.restart(Area.PasswordChanged) },
            onNewLink = { stack.restart(Area.Welcome, Area.ForgotPassword()) },
        )
        Area.Join -> JoinScreen(scope.platform.device, back, onLink = { stack.open(it.area()) })
        is Area.Invitation -> InvitationScreen(
            viewModel { InvitationModel(app.session, app.api, area.token) },
            signedIn = app.session.state.collectAsStateWithLifecycle().value is SessionState.SignedIn,
            InvitationExits(
                back,
                onSignup = { stack.open(Area.Signup(invitation = area.token)) },
                onLogin = { stack.open(Area.Login(invitation = area.token)) },
                onJoined = { stack.restart(Area.Main) },
            ),
        )
        Area.Welcome, Area.Showcase, Area.ShowcaseNavigation, is Area.NeedsAccount -> error("$area s'affiche ailleurs")
    }
}

/** Une fois connecté : les premiers pas, puis les onglets. */
@Composable
private fun AccountAreas(area: Area.NeedsAccount, scope: AreaScope, me: MeResponse) {
    val app = scope.app
    val stack = scope.stack
    val back = { stack.back(area) }
    val household = me.household ?: return
    when (area) {
        Area.PasswordChanged -> PasswordChangedScreen(onContinue = { stack.restart(Area.Main) })
        Area.NowWhat -> NowWhatScreen(
            onAddChild = { stack.open(Area.Child(firstSteps = true)) },
            onJoin = { stack.open(Area.Join) },
            onLater = { stack.restart(Area.Main) },
        )
        is Area.Child -> ChildScreen(
            householdToday(household.timezone),
            area.firstSteps,
            back,
            onSkip = { stack.open(Area.Invite(firstSteps = true)) },
            onContinue = { stack.open(Area.Features(it, area.firstSteps)) },
        )
        is Area.Features -> FeaturesScreen(
            viewModel { FeaturesModel(app.session, app.api, household, area.child) },
            area.firstSteps,
            back,
            // L'enfant est créé : on ne revient pas à son formulaire.
            onDone = { if (area.firstSteps) stack.restart(Area.Main, Area.Invite(firstSteps = true)) else stack.returnTo(Area.Main) },
        )
        is Area.Invite -> InviteScreen(
            viewModel { InviteModel(app.api, household.id) },
            scope.platform.device,
            area.firstSteps,
            back,
            onFinish = { stack.returnTo(Area.Main) },
        )
        Area.Main -> ConnectedMain(scope, me, household)
    }
}

/** Les onglets, encore provisoires : ils viennent avec C-205 à C-211. Un foyer sans enfant a déjà ses vrais écrans. */
@Composable
private fun ConnectedMain(scope: AreaScope, me: MeResponse, household: MeHousehold) {
    val coroutines = rememberCoroutineScope()
    ProvisionalMain(
        scope.mode,
        scope.onMode,
        ProvisionalHousehold.of(me, household),
        NoChildActions(
            onAddChild = { scope.stack.open(Area.Child(firstSteps = false)) },
            onJoin = { scope.stack.open(Area.Join) },
            onInvite = { scope.stack.open(Area.Invite(firstSteps = false)) },
        ),
        onQuit = { coroutines.launch { scope.app.session.logout() } },
    )
}

/** Un foyer tout neuf : personne d'autre que ce parent. Rejoindre un foyer par une invitation n'en laisse pas. */
private val MeResponse.hasOwnEmptyHousehold get() = household?.let { it.role == "parent" && it.persons.size <= 1 } ?: false
