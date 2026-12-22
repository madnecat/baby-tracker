package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import fr.candelaresi.serelina.ui.api.PRODUCTION_API
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.provisional.ProvisionalMain
import fr.candelaresi.serelina.ui.showcase.ShowcaseScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.welcome.WelcomeScreen
import kotlinx.serialization.Serializable

/** Les grandes parties de l'app. Une fois connecté (C-204), l'app affichera [Main] seule. */
@Serializable
private enum class Area { Welcome, Showcase, Main }

/**
 * Le point d'entrée commun : chaque app (Android, iOS, web) n'affiche que ça.
 *
 * `@Composable` marque une fonction qui décrit un bout d'écran, un peu comme un composant Razor dans Blazor :
 * Compose la rappelle quand son état change.
 *
 * [testBuild] : une version de test (debug). Un appui long sur le logo y ouvre la page de démonstration du design
 * system, qui mène à la navigation ; dans l'app publiée, il ne fait rien.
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
    // `rememberSaveable` et `rememberSerializable` survivent en plus à une rotation de l'écran.
    val areas = rememberSerializable(serializer = SnapshotStateListSerializer(Area.serializer())) {
        mutableStateListOf(Area.Welcome)
    }
    var mode by rememberSaveable { mutableStateOf(ThemeMode.Light) }

    // D'après l'écran affiché, et pas dans chaque écran : pendant un retour en glissant, deux sont visibles.
    val bars = if (areas.last() == Area.Welcome) SystemBars.Welcome else SystemBars.of(mode != ThemeMode.Light)
    LaunchedEffect(bars) { onSystemBars(bars) }

    NavDisplay(areas) { area ->
        NavEntry(area) {
            when (area) {
                Area.Welcome -> SerelinaTheme {
                    WelcomeScreen(
                        loadServerVersion = { api.version().version },
                        onLogoLongPress = if (testBuild) ({ areas.add(Area.Showcase) }) else null,
                    )
                }
                Area.Showcase -> ShowcaseScreen(
                    mode,
                    { mode = it },
                    onClose = { areas.remove(Area.Showcase) },
                    // Remplace tout : dans la navigation, glisser depuis le bord ne doit pas en sortir.
                    onOpenNavigation = { areas.replaceWith(Area.Main) },
                )
                Area.Main -> ProvisionalMain(mode, { mode = it }, onQuit = { areas.replaceWith(Area.Welcome, Area.Showcase) })
            }
        }
    }
}

/** En une fois : une pile vide, même un instant, ferait échouer l'affichage. */
private fun MutableList<Area>.replaceWith(vararg areas: Area) {
    addAll(areas)
    repeat(size - areas.size) { removeAt(0) }
}
