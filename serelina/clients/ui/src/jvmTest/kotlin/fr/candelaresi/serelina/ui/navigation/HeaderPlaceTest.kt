package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** L'en-tête ne bouge pas d'un onglet à l'autre, qu'il y ait ou non une ligne au-dessus du titre. */
@OptIn(ExperimentalTestApi::class)
class HeaderPlaceTest : ModelTest() {
    private fun ComposeUiTest.avatar(name: String) =
        onNode(hasClickAction() and (hasContentDescription("$name, changer", substring = true) or hasContentDescription("$name, switch", substring = true)))

    /** En français ou en anglais, selon la machine. */
    private val names = mapOf(
        Tab.Today to listOf("Aujourd’hui", "Today", "Nuit", "Night"),
        Tab.Journal to listOf("Journal"),
        Tab.Trends to listOf("Tendances", "Trends"),
        Tab.Household to listOf("Foyer", "Household"),
    )

    private fun ComposeUiTest.open(tab: Tab) {
        val title = any(names.getValue(tab)) { hasTextExactly(it) }
        // La nuit, l'onglet n'a que son icône.
        onNode(isSelectable() and (title or any(names.getValue(tab)) { hasContentDescription(it) })).performClick().assertIsSelected()
        onAllNodes(isHeading()).onFirst().assert(title)
    }

    private fun any(names: List<String>, matcher: (String) -> SemanticsMatcher) = names.map(matcher).reduce(SemanticsMatcher::or)

    private fun ComposeUiTest.choose(from: String, to: String) {
        // Le Foyer montre aussi leurs noms.
        open(Tab.Trends)
        avatar(from).performClick()
        onNode(hasClickAction() and hasText(to)).performClick()
        waitForIdle()
    }

    /** Le coin de l'avatar et celui du titre, dans chaque onglet. */
    private fun ComposeUiTest.places(name: String): Map<String, Pair<Offset, Offset>> =
        Tab.entries.associate { tab ->
            open(tab)
            tab.name to (avatar(name).fetchSemanticsNode().positionInRoot to onAllNodes(isHeading()).onFirst().fetchSemanticsNode().positionInRoot)
        }

    private fun check(width: Dp, mode: ThemeMode, textScale: Float = 1f) = runDesktopComposeUiTest(width = 1440, height = 900) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, textScale)) {
                Box(Modifier.requiredSize(width, 900.dp)) { SampleMain(mode, {}, onQuit = {}) }
            }
        }
        val places = places("Léa").mapKeys { "Léa, ${it.key}" }.toMutableMap()
        choose("Léa", "Maman")
        places += places("Maman").mapKeys { "Maman, ${it.key}" }
        assertEquals(setOf(places.values.first()), places.values.toSet(), "$width $mode x$textScale : $places")
    }

    @Test
    fun de_jour_sur_telephone() = check(390.dp, ThemeMode.Light)

    @Test
    fun en_sombre_sur_telephone() = check(390.dp, ThemeMode.Dark)

    @Test
    fun la_nuit_sur_telephone() = check(390.dp, ThemeMode.Night)

    @Test
    fun avec_un_texte_agrandi() = check(390.dp, ThemeMode.Light, textScale = 1.5f)

    @Test
    fun sur_tablette() = check(768.dp, ThemeMode.Light)
}
