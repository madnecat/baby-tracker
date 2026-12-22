package fr.candelaresi.serelina.ui.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.timer_stop
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TimerCardTest {
    @Test
    fun le_temps_n_est_pas_annonce_a_chaque_seconde() = runComposeUiTest {
        setContent {
            SerelinaTheme { TimerCard(TimerKind.Sleep, "Sommeil en cours", "1:12:30") { PrimaryButton("Réveil", {}) } }
        }
        onNodeWithText("1:12:30").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun le_bouton_d_arret_a_un_nom_et_n_ouvre_pas_la_barre() = runComposeUiTest {
        var stops = 0
        var opens = 0
        var stop = ""
        setContent {
            SerelinaTheme {
                stop = stringResource(Res.string.timer_stop)
                MiniTimerBar(TimerKind.Feeding, "Tétée · gauche", "18:42", onClick = { opens++ }, onStop = { stops++ })
            }
        }
        onNodeWithContentDescription(stop).performClick()
        assertEquals(1 to 0, stops to opens)
        onNodeWithText("Tétée · gauche").performClick()
        assertEquals(1 to 1, stops to opens)
    }
}
