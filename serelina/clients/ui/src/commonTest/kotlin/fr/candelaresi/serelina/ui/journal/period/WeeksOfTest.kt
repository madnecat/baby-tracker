package fr.candelaresi.serelina.ui.journal.period

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class WeeksOfTest {
    @Test
    fun le_mois_se_range_du_lundi_au_dimanche() {
        // Le 1er décembre 2026 est un mardi.
        val weeks = weeksOf(List(31) { LocalDate(2026, 12, it + 1) })
        assertEquals(5, weeks.size)
        assertNull(weeks.first().first())
        assertEquals(1, weeks.first()[1]?.day)
        assertEquals(listOf(28, 29, 30, 31, null, null, null), weeks.last().map { it?.day })
        assertEquals(emptyList(), weeksOf(emptyList()))
    }
}
