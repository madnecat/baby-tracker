package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.account.ConfirmEmailModel
import fr.candelaresi.serelina.ui.account.ConfirmEmailScreen
import fr.candelaresi.serelina.ui.account.ForgotPasswordModel
import fr.candelaresi.serelina.ui.account.ForgotPasswordScreen
import fr.candelaresi.serelina.ui.account.LoginModel
import fr.candelaresi.serelina.ui.account.LoginScreen
import fr.candelaresi.serelina.ui.account.NewPassword
import fr.candelaresi.serelina.ui.account.NewPasswordModel
import fr.candelaresi.serelina.ui.account.NewPasswordScreen
import fr.candelaresi.serelina.ui.account.ResetLinkSentModel
import fr.candelaresi.serelina.ui.account.ResetLinkSentScreen
import fr.candelaresi.serelina.ui.account.SignupModel
import fr.candelaresi.serelina.ui.account.SignupScreen
import fr.candelaresi.serelina.ui.account.VerifyEmailModel
import fr.candelaresi.serelina.ui.account.VerifyEmailScreen
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.invitation.InvitationExits
import fr.candelaresi.serelina.ui.invitation.InvitationModel
import fr.candelaresi.serelina.ui.invitation.InvitationScreen
import fr.candelaresi.serelina.ui.invitation.JoinScreen

/** Sans compte, ou pas encore : créer, se connecter, retrouver son mot de passe, rejoindre un foyer. */
@Composable
internal fun EntranceAreas(area: Area, scope: AreaScope) {
    val app = scope.app
    val stack = scope.stack
    val back = { stack.back(area) }
    when (area) {
        is Area.Signup -> SignupScreen(
            area.email,
            viewModel { SignupModel(app.session, area.invitation) },
            back,
            // Le compte est créé : revenir en arrière mène à Bienvenue, où l'on se connecte, et pas au formulaire.
            onSent = { stack.restart(Area.Welcome, Area.ConfirmEmail(it, area.invitation)) },
        )
        is Area.ConfirmEmail -> ConfirmEmailScreen(
            area.email,
            viewModel { ConfirmEmailModel(app.api, area.email, area.sent) },
            scope.platform.device,
            back,
            onChangeEmail = { stack.restart(Area.Welcome, Area.Signup(area.email, area.invitation)) },
            sent = area.sent,
        )
        is Area.VerifyEmail -> VerifyEmailScreen(
            viewModel { VerifyEmailModel(app.session, app.api, area.token) },
            back,
            onVerified = { stack.restart(if (it.hasOwnEmptyHousehold) Area.NowWhat else Area.Main) },
            onResent = { stack.restart(Area.Welcome, Area.ConfirmEmail(it)) },
            onLogin = { stack.login() },
            onForgot = { stack.open(Area.ForgotPassword()) },
        )
        is Area.Login -> LoginScreen(
            area.email,
            viewModel { LoginModel(app.session) },
            back,
            onForgot = { stack.open(Area.ForgotPassword(it, area.invitation)) },
            onConfirmEmail = { stack.open(Area.ConfirmEmail(it, area.invitation, sent = false)) },
            // L'invitation se confirme une fois connecté : on voit alors si ce compte peut rejoindre le foyer.
            onLoggedIn = {
                if (area.invitation == null) stack.restart(Area.Main) else stack.restart(Area.Main, Area.Invitation(area.invitation))
            },
        )
        is Area.ForgotPassword -> ForgotPasswordScreen(
            area.email,
            viewModel { ForgotPasswordModel(app.api) },
            back,
            onSent = { stack.open(Area.ResetLinkSent(it, area.invitation)) },
        )
        is Area.ResetLinkSent -> ResetLinkSentScreen(
            area.email,
            viewModel { ResetLinkSentModel(app.api, area.email) },
            back,
            onLogin = { stack.login(Area.Login(area.email, area.invitation)) },
        )
        is Area.NewPassword -> NewPasswordScreen(
            viewModel { NewPasswordModel(app.session, app.api, area.token) },
            back,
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
        Area.Welcome, is Area.Demo, is Area.NeedsAccount -> error("$area s'affiche ailleurs")
    }
}

/** Un foyer tout neuf : personne d'autre que ce parent. Rejoindre un foyer par une invitation n'en laisse pas. */
private val MeResponse.hasOwnEmptyHousehold get() = household?.let { it.role == "parent" && it.persons.size <= 1 } ?: false
