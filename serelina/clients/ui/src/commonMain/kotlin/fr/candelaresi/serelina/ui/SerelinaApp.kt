package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import fr.candelaresi.serelina.ui.live.FollowWhileVisible
import fr.candelaresi.serelina.ui.navigation.entryDecorators
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.provisional.ConnectionScreen
import fr.candelaresi.serelina.ui.provisional.ProvisionalMain
import fr.candelaresi.serelina.ui.showcase.ShowcaseScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.welcome.WelcomeScreen
import kotlinx.serialization.Serializable

/** Les grandes parties de l'app. Une fois connecté (C-204), l'app affichera [Main] seule. */
@Serializable
private enum class Area { Welcome, Showcase, Connection, Main }

/**
 * Le point d'entrée commun : chaque app (Android, iOS, web) n'affiche que ça.
 *
 * `@Composable` marque une fonction qui décrit un bout d'écran, un peu comme un composant Razor dans Blazor :
 * Compose la rappelle quand son état change.
 *
 * Dans une version de test, un appui long sur le logo ouvre la page de démonstration du design system, qui mène à la
 * navigation et à l'essai de connexion ; dans l'app publiée, il ne fait rien.
 */
@Composable
fun SerelinaApp(
    platform: AppPlatform,
    onSystemBars: (SystemBars) -> Unit = {},
) {
    val app = viewModel { AppModel(platform) }
    FollowWhileVisible(app.live)
    // `rememberSaveable` et `rememberSerializable` gardent une valeur d'un affichage à l'autre, même après une rotation de l'écran.
    val areas = rememberSerializable(serializer = SnapshotStateListSerializer(Area.serializer())) {
        mutableStateListOf(Area.Welcome)
    }
    var mode by rememberSaveable { mutableStateOf(ThemeMode.Light) }

    // D'après l'écran affiché, et pas dans chaque écran : pendant un retour en glissant, deux sont visibles.
    val bars = if (areas.last() == Area.Welcome) SystemBars.Welcome else SystemBars.of(mode.colors.isDark)
    LaunchedEffect(bars) { onSystemBars(bars) }

    NavDisplay(areas, entryDecorators = entryDecorators()) { area ->
        NavEntry(area) {
            when (area) {
                Area.Welcome -> SerelinaTheme {
                    WelcomeScreen(
                        loadServerVersion = app.api::version,
                        onLogoLongPress = if (platform.testBuild) ({ areas.add(Area.Showcase) }) else null,
                    )
                }
                Area.Showcase -> ShowcaseScreen(
                    mode,
                    { mode = it },
                    onClose = { areas.remove(Area.Showcase) },
                    // Remplace tout : dans la navigation, glisser depuis le bord ne doit pas en sortir.
                    onOpenNavigation = { areas.replaceWith(Area.Main) },
                    onOpenConnection = { areas.add(Area.Connection) },
                )
                Area.Connection -> ConnectionScreen(app, mode, onClose = { areas.remove(Area.Connection) })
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
