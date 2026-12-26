package fr.candelaresi.serelina.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.LocalTypingZone
import fr.candelaresi.serelina.ui.components.TypingZone
import fr.candelaresi.serelina.ui.components.endsTyping
import fr.candelaresi.serelina.ui.components.unreachable
import fr.candelaresi.serelina.ui.links.AppLink
import fr.candelaresi.serelina.ui.live.FollowWhileVisible
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.entryDecorators
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.opening.LaunchGround
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.opening.OpeningCover
import fr.candelaresi.serelina.ui.opening.symbolExit
import fr.candelaresi.serelina.ui.opening.uncoverMillis
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.platform.provideLanguage
import fr.candelaresi.serelina.ui.settings.AccountPreferences
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.theme.mode
import fr.candelaresi.serelina.ui.welcome.LanguageChoice
import fr.candelaresi.serelina.ui.welcome.OpeningScreen

/**
 * Le point d'entrée commun : chaque app (Android, iOS, web) n'affiche que ça.
 *
 * `@Composable` marque une fonction qui décrit un bout d'écran, un peu comme un composant Razor dans Blazor :
 * Compose la rappelle quand son état change.
 *
 * L'écran d'ouverture couvre la pile des étapes ([AreaStack]) jusqu'à ce que la première ait de quoi s'afficher. Au
 * retour dans l'app après une longue absence, la fleur la couvre à nouveau ([Opening]).
 */
@Composable
fun SerelinaApp(
    platform: AppPlatform,
    onSystemBars: (SystemBars) -> Unit = {},
) {
    val app = viewModel { AppModel(platform) }
    FollowWhileVisible(app.live)
    val stack = rememberAreaStack(platform.openedLink?.let(AppLink::parse)?.area())
    val known = rememberKnownSession(app.session, stack)
    val navigator = tabsNavigator(stack)
    // La page de démonstration a son propre thème, sans toucher à celui du compte.
    var demoMode by rememberSaveable { mutableStateOf(ThemeMode.Light) }
    val mode = if (stack.areas.any { it is Area.Demo }) demoMode else app.preferences.theme.mode()
    // La plage de nuit, dite par les onglets : ils passent alors en Nuit, quel que soit le thème choisi.
    var night by remember { mutableStateOf(false) }

    // D'après l'écran affiché, et pas dans chaque écran : pendant un retour en glissant, deux sont visibles.
    val open = known.ready || stack.current is Area.Demo
    val opening = remember { Opening.of(starting = !open, platform.testBuild) }
    // Les onglets disent eux-mêmes quand leur première réponse est là.
    val waiting = !open || (opening.starting && stack.current == Area.Main)
    LaunchedEffect(waiting) { if (!waiting) opening.screenReady() }
    val nightOpening = remember { app.night.isNight() }
    val cover = opening.cover
    val bars = when {
        cover != null -> SystemBars.of(cover.colors.isDark)
        waiting -> if (nightOpening) SystemBars.of(darkTheme = true) else SystemBars.Welcome
        else -> barsOf(stack.current, mode, night)
    }
    LaunchedEffect(bars) { onSystemBars(bars) }

    WithLanguage(app.preferences) { language ->
        if (open) {
            Box(if (waiting || cover != null) Modifier.unreachable() else Modifier) {
                NavDisplay(stack.areas, entryDecorators = entryDecorators(), onBack = { stack.back() }) { area ->
                    NavEntry(area) { 
                            AreaContent(it, AreaScope(app, platform, stack, opening, known.me, language, mode, { demoMode = it }, { night = it }, navigator))
                        }
                }
            }
        }
        AnimatedVisibility(waiting, enter = EnterTransition.None, exit = fadeOut(tween(uncoverMillis(nightOpening)))) {
            val reducedMotion = remember { platform.device.reducedMotion }
            SerelinaTheme {
                OpeningScreen(
                    known.problem,
                    { app.session.refresh() },
                    night = nightOpening,
                    leaving = !waiting,
                    reducedMotion = reducedMotion,
                    onLogoLongPress = { stack.open(Area.Showcase) }.takeIf { platform.testBuild },
                    // L'écran de bienvenue a la même marque au même endroit : elle y reste.
                    markModifier = if (stack.current == Area.Welcome) Modifier else Modifier.animateEnterExit(EnterTransition.None, symbolExit(nightOpening, reducedMotion)),
                )
            }
            LaunchGround()
        }
        OpeningCover(opening, reducedMotion = { platform.device.reducedMotion })
    }
}

private fun barsOf(area: Area, mode: ThemeMode, night: Boolean) = when {
    area == Area.Welcome -> SystemBars.Welcome
    night && area.hasTabs -> SystemBars.of(ThemeMode.Night.colors.isDark)
    else -> SystemBars.of(mode.colors.isDark)
}

/**
 * Où l'on en est dans les onglets, tant qu'ils sont dans la pile. Au-dessus de [WithLanguage], qui refait tout l'affichage :
 * changer de langue laisse sur l'écran où on l'a changée.
 */
@Composable
private fun tabsNavigator(stack: AreaStack): Navigator? = stack.areas.find { it.hasTabs }?.let { key(it) { rememberNavigator() } }

/** La langue du compte, ou celle choisie sur l'écran de bienvenue ; sinon celle de l'appareil. */
@Composable
private fun WithLanguage(preferences: AccountPreferences, content: @Composable (LanguageChoice) -> Unit) {
    val chosen = preferences.language
    val language = chosen ?: AppLanguage.of(currentLanguage())
    val typing = remember { TypingZone() }
    val provided = listOfNotNull(chosen?.let { provideLanguage(it.code) }, LocalTypingZone provides typing)
    // `key` : Compose relit tous ses textes, y compris ceux déjà affichés. Rien à refaire si le compte a la langue de l'appareil.
    key(language) {
        CompositionLocalProvider(*provided.toTypedArray()) {
            Box(Modifier.endsTyping(typing)) { content(LanguageChoice(language, preferences::choose)) }
        }
    }
}
