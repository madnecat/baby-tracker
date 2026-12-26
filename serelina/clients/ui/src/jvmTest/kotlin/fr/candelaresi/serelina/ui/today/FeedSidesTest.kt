package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.side_left_tile
import fr.candelaresi.serelina.ui.resources.side_right_tile
import fr.candelaresi.serelina.ui.showcase.sampleEvent
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalTestApi::class)
class FeedSidesTest {
    private class Recorder(override val busy: TodayButton?) : TodayActions {
        val done = mutableListOf<Any>()
        override fun timer(event: EventResponse, action: TimerAction) { done += action }
        override fun switchSide(event: EventResponse, side: Side) { done += side }
        override fun startFeed(side: Side) { done += side }
        override fun startContraction() = Unit
        override fun cancel(event: EventResponse) = Unit
        override fun answerSuggestion(accept: Boolean) = Unit
        override fun retry() = Unit
    }

    private val leftFeed = Clock.System.now().let { now ->
        sampleEvent("feed", "lea", EventKind.Breastfeeding.code, now, end = null, details = buildJsonObject {
            put("currentSide", "left")
            put("sideSince", now.toString())
        })
    }

    @Test
    fun toucher_l_autre_cote_y_passe_et_toucher_celui_en_cours_ne_fait_rien() = withSides({ FeedSideTiles(leftFeed, it) }) { left, right, done ->
        left.assertIsSelected().performClick()
        assertEquals(emptyList(), done)
        right.performClick()
        assertEquals(listOf<Any>(Side.Right), done)
    }

    @Test
    fun le_jour_le_selecteur_fait_pareil() = withSides({ FeedSideSelector(leftFeed, it) }) { left, right, done ->
        left.assertIsSelected().performClick()
        assertEquals(emptyList(), done)
        right.performClick()
        assertEquals(listOf<Any>(Side.Right), done)
    }

    @Test
    fun le_cote_touche_s_affiche_sans_attendre_et_on_peut_se_raviser() =
        withSides({ FeedSideTiles(leftFeed, it) }, busy = TodayButton.SwitchSide("feed", Side.Right)) { left, right, done ->
            right.assertIsSelected().performClick()
            assertEquals(emptyList(), done)
            left.performClick()
            assertEquals(listOf<Any>(Side.Left), done)
        }

    @Test
    fun la_nuit_on_demarre_aussi_du_cote_qui_n_est_pas_suggere() = withSides({ StartFeedTiles(Side.Right, starting = null, it::startFeed) }) { left, _, done ->
        left.performClick()
        assertEquals(listOf<Any>(Side.Left), done)
    }

    private fun withSides(
        content: @Composable (TodayActions) -> Unit,
        busy: TodayButton? = null,
        check: (left: SemanticsNodeInteraction, right: SemanticsNodeInteraction, done: List<Any>) -> Unit,
    ) = runComposeUiTest {
        val actions = Recorder(busy)
        var left = ""
        var right = ""
        setContent {
            SerelinaTheme {
                left = stringResource(Res.string.side_left_tile)
                right = stringResource(Res.string.side_right_tile)
                CompositionLocalProvider(LocalHouseholdClock provides HouseholdClock(TimeZone.UTC)) { content(actions) }
            }
        }
        waitForIdle()
        check(onNodeWithText(left, substring = true), onNodeWithText(right, substring = true), actions.done)
    }
}
