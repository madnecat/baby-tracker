package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Quatre lignes de 50 de haut, qu'on tire où l'on veut. */
@OptIn(ExperimentalTestApi::class)
class ReorderableColumnTest {
    private var order by mutableStateOf(listOf("a", "b", "c", "d"))
    private var changes = 0

    private fun ComposeUiTest.show() = setContent {
        ReorderableColumn(order, { order = it; changes++ }) { item, handle, _ ->
            Box(Modifier.size(50.dp).testTag(item).then(handle.drag))
        }
    }

    private fun ComposeUiTest.drag(item: String, rows: Float) {
        onNodeWithTag(item).performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, height * rows / 20)) }
            up()
        }
        waitForIdle()
    }

    @Test
    fun la_derniere_ligne_monte_d_ou_elle_est_et_pas_du_haut() = runComposeUiTest {
        show()
        drag("d", rows = -1.2f)
        assertEquals(listOf("a", "b", "d", "c"), order)
        assertEquals(1, changes)
        assertEquals(100.dp, onNodeWithTag("d").getBoundsInRoot().top)
    }

    @Test
    fun un_second_geste_repart_de_la_nouvelle_place() = runComposeUiTest {
        show()
        drag("a", rows = 3f)
        drag("b", rows = 1.2f)
        assertEquals(listOf("c", "b", "d", "a"), order)
    }

    @Test
    fun un_petit_geste_ne_change_rien() = runComposeUiTest {
        show()
        drag("d", rows = -0.4f)
        assertEquals(listOf("a", "b", "c", "d"), order)
        assertEquals(0, changes)
    }
}
