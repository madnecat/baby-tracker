package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import fr.candelaresi.serelina.ui.api.PRODUCTION_API
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.welcome.WelcomeScreen

/**
 * Le point d'entrée commun : chaque app (Android, iOS, web) n'affiche que ça.
 *
 * `@Composable` marque une fonction qui décrit un bout d'écran, un peu comme un composant Razor dans Blazor :
 * Compose la rappelle quand son état change.
 */
@Composable
fun SerelinaApp(apiBaseUrl: String = PRODUCTION_API) {
    // `remember` garde l'objet d'un affichage à l'autre ; `onDispose` est l'équivalent de `IDisposable`.
    val api = remember(apiBaseUrl) { SerelinaApi(apiBaseUrl) }
    DisposableEffect(api) { onDispose { api.close() } }

    SerelinaTheme {
        WelcomeScreen(loadServerVersion = { api.version().version })
    }
}
