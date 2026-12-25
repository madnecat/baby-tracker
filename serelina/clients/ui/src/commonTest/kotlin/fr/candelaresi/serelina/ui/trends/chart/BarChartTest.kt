package fr.candelaresi.serelina.ui.trends.chart

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class BarChartTest {
    @Test
    fun le_haut_du_dessin_est_rond_et_au_dessus_de_la_plus_haute_barre() {
        assertEquals(10L, BarScale.Minutes.topFor(0.0))
        assertEquals(20L, BarScale.Minutes.topFor(18.0))
        // 13 h 20 : jusqu'à 16 h, le trait du milieu à 8 h.
        assertEquals(960L, BarScale.Minutes.topFor(800.0))
        assertEquals(8L, BarScale.Counts.topFor(7.0))
        assertEquals(300L, BarScale.Millilitres.topFor(260.0))
    }

    @Test
    fun au_dela_du_plus_grand_pas_le_dessin_grandit_encore() = assertEquals(2160L, BarScale.Minutes.topFor(2000.0))

    @Test
    fun une_semaine_nomme_chaque_jour_un_mois_un_jour_sur_sept_trois_mois_le_premier_de_chacun() {
        fun days(count: Int) = List(count) { LocalDate(2026, 9, 20).plus(it, DateTimeUnit.DAY) }
        assertEquals((0..6).toList(), labelledDays(days(7)))
        assertEquals(listOf(0, 7, 14, 21, 28, 29), labelledDays(days(30)))
        val quarter = days(92)
        assertEquals(listOf(LocalDate(2026, 10, 1), LocalDate(2026, 11, 1), LocalDate(2026, 12, 1), quarter.last()), labelledDays(quarter).map { quarter[it] })
    }
}
