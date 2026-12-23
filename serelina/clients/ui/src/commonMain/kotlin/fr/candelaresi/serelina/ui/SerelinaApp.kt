package fr.candelaresi.serelina.ui

import androidx.compose.animation.Crossfade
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
import fr.candelaresi.serelina.ui.links.AppLink
import fr.candelaresi.serelina.ui.live.FollowWhileVisible
import fr.candelaresi.serelina.ui.navigation.entryDecorators
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.platform.provideLanguage
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.welcome.LanguageChoice
import fr.candelaresi.serelina.ui.welcome.OpeningScreen

/**
 * Le point d'entrée commun : chaque app (Android, iOS, web) n'affiche que ça.
 *
 * `@Composable` marque une fonction qui décrit un bout d'écran, un peu comme un composant Razor dans Blazor :
 * Compose la rappelle quand son état change.
 *
 * Tant qu'on ne sait pas qui est connecté, l'écran d'ouverture ; ensuite, la pile des étapes ([AreaStack]).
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
    var mode by rememberSaveable { mutableStateOf(ThemeMode.Light) }
    // La plage de nuit, dite par les onglets : ils passent alors en Nuit, quel que soit le thème choisi.
    var night by remember { mutableStateOf(false) }

    // D'après l'écran affiché, et pas dans chaque écran : pendant un retour en glissant, deux sont visibles.
    val open = known.ready || stack.current is Area.Demo
    val bars = when {
        !open || stack.current == Area.Welcome -> SystemBars.Welcome
        night && stack.current.hasTabs -> SystemBars.of(ThemeMode.Night.colors.isDark)
        else -> SystemBars.of(mode.colors.isDark)
    }
    LaunchedEffect(bars) { onSystemBars(bars) }

    WithLanguage(platform.settings) { language ->
        Crossfade(open) { shown ->
            if (shown) {
                NavDisplay(stack.areas, entryDecorators = entryDecorators(), onBack = { stack.back() }) { area ->
                    NavEntry(area) { AreaContent(it, AreaScope(app, platform, stack, known.me, language, mode, { mode = it }, { night = it })) }
                }
            } else {
                val openShowcase = { stack.open(Area.Showcase) }.takeIf { platform.testBuild }
                SerelinaTheme { OpeningScreen(known.problem, onRetry = { app.session.refresh() }, onLogoLongPress = openShowcase) }
            }
        }
    }
}

/** La langue choisie sur l'écran de bienvenue, sinon celle de l'appareil. */
@Composable
private fun WithLanguage(settings: LocalSettings, content: @Composable (LanguageChoice) -> Unit) {
    var chosen by remember { mutableStateOf(settings.read(SettingKeys.LANGUAGE)?.let(AppLanguage::of)) }
    val choose = { language: AppLanguage ->
        settings.write(SettingKeys.LANGUAGE, language.code)
        chosen = language
    }
    val language = chosen
    val typing = remember { TypingZone() }
    val inLanguage = @Composable {
        CompositionLocalProvider(LocalTypingZone provides typing) {
            Box(Modifier.endsTyping(typing)) { content(LanguageChoice(AppLanguage.of(currentLanguage()), choose)) }
        }
    }
    // `key` : Compose relit tous ses textes, y compris ceux déjà affichés.
    if (language == null) inLanguage() else key(language) { CompositionLocalProvider(provideLanguage(language.code)) { inLanguage() } }
}
