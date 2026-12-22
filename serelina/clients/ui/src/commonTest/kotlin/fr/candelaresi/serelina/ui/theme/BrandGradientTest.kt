package fr.candelaresi.serelina.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrandGradientTest {
    @Test
    fun le_degrade_suit_la_convention_de_css() {
        // 180° : de haut en bas.
        val (start, end) = gradientLine(Size(100f, 200f), degrees = 180.0)
        assertClose(Offset(50f, 0f), start)
        assertClose(Offset(50f, 200f), end)
        // 165° : descend en penchant vers la droite.
        val (from, to) = gradientLine(Size(100f, 200f), degrees = 165.0)
        assertTrue(from.x < to.x && from.y < to.y)
    }

    private fun assertClose(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 0.01f)
        assertEquals(expected.y, actual.y, 0.01f)
    }
}
