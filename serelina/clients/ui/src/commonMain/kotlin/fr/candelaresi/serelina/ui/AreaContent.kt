package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.showcase.ShowcaseScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.welcome.AnnouncementModel
import fr.candelaresi.serelina.ui.welcome.LanguageChoice
import fr.candelaresi.serelina.ui.welcome.WelcomeDoors
import fr.candelaresi.serelina.ui.welcome.WelcomeScreen

/** Ce dont les écrans hors des onglets ont besoin. [me] : `null` sans compte. */
internal class AreaScope(
    val app: AppModel,
    val platform: AppPlatform,
    val stack: AreaStack,
    val opening: Opening,
    val me: MeResponse?,
    val language: LanguageChoice,
    /** Le thème choisi, ou celui de la page de démonstration. */
    val mode: ThemeMode,
    val onDemoMode: (ThemeMode) -> Unit,
    val onNight: (Boolean) -> Unit,
    /** Où l'on en est dans les onglets. `null` : aucun n'est ouvert. */
    val navigator: Navigator?,
)

/** Le plan de l'app hors des onglets : quel écran pour chaque étape, et où il mène. Aucune mise en page ici. */
@Composable
internal fun AreaContent(area: Area, scope: AreaScope) = when (area) {
    Area.Showcase -> with(scope) {
        // Remplace tout : dans la navigation, glisser depuis le bord ne doit pas en sortir.
        ShowcaseScreen(mode, onDemoMode, onClose = { stack.back() }, onOpenNavigation = { stack.restart(Area.ShowcaseNavigation) })
    }
    Area.ShowcaseNavigation -> with(scope) {
        navigator?.let { SampleMain(mode, onDemoMode, onNight, language, it, onQuit = { stack.restart(Area.Welcome, Area.Showcase) }) } ?: Unit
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
