package fr.candelaresi.serelina.ui.opening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AnswerFadeTest {
    private val firstPerson = MutableStateFlow(Color.Red)
    private val secondPerson = MutableStateFlow(Color.Green)
    private var answers by mutableStateOf(firstPerson)
    private lateinit var fade: AnswerFade

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    private fun ComposeUiTest.show() {
        setContent {
            fade = rememberAnswerFade()
            val color = fade.collectWithFade(answers, covered = { false })
            Box(fade.modifier.testTag("screen").size(20.dp)) { Box(Modifier.size(20.dp).background(color)) }
        }
        waitForIdle()
        fade.expect()
        waitForIdle()
        mainClock.autoAdvance = false
    }

    private fun ComposeUiTest.color() = onNodeWithTag("screen").captureToImage().toPixelMap()[5, 5]

    @Test
    fun la_reponse_arrive_en_fondu() = runComposeUiTest {
        show()
        firstPerson.value = Color.Blue
        mainClock.advanceTimeBy(200)
        assertTrue(color().run { red in 0.05f..0.95f && blue in 0.05f..0.95f }, "au milieu du fondu : ${color()}")
        mainClock.advanceTimeBy(500)
        assertEquals(Color.Blue, color())
    }

    @Test
    fun un_fondu_interrompu_ne_laisse_pas_l_ancienne_image() = runComposeUiTest {
        show()
        firstPerson.value = Color.Blue
        mainClock.advanceTimeBy(200)
        answers = secondPerson
        mainClock.advanceTimeBy(100)
        assertEquals(Color.Green, color())
    }
}
