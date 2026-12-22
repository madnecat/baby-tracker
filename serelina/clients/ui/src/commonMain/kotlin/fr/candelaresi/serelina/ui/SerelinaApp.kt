package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.api.PRODUCTION_API
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.showcase.ShowcaseScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.welcome.WelcomeScreen

/** Le dégradé de marque : Indigo en haut, Sable en bas, le même en thème clair et sombre. */
private val WelcomeBars = SystemBars(lightTopIcons = true, lightBottomIcons = false)

/**
 * Le point d'entrée commun : chaque app (Android, iOS, web) n'affiche que ça.
 *
 * `@Composable` marque une fonction qui décrit un bout d'écran, un peu comme un composant Razor dans Blazor :
 * Compose la rappelle quand son état change.
 *
 * [testBuild] : une version de test (debug). Un appui long sur le logo y ouvre la page de démonstration du design
 * system ; dans l'app publiée, il ne fait rien.
 */
@Composable
fun SerelinaApp(
    apiBaseUrl: String = PRODUCTION_API,
    testBuild: Boolean = false,
    onSystemBars: (SystemBars) -> Unit = {},
) {
    // `remember` garde l'objet d'un affichage à l'autre ; `onDispose` est l'équivalent de `IDisposable`.
    val api = remember(apiBaseUrl) { SerelinaApi(apiBaseUrl) }
    DisposableEffect(api) { onDispose { api.close() } }
    // `rememberSaveable` survit en plus à une rotation de l'écran.
    var showcase by rememberSaveable { mutableStateOf(false) }

    if (showcase) {
        ShowcaseScreen(onClose = { showcase = false }, onSystemBars)
    } else {
        LaunchedEffect(Unit) { onSystemBars(WelcomeBars) }
        SerelinaTheme {
            WelcomeScreen(
                loadServerVersion = { api.version().version },
                onLogoLongPress = { showcase = true }.takeIf { testBuild },
            )
        }
    }
}
