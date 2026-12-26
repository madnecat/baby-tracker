package fr.candelaresi.serelina.ui.trends.customize

import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.TrendKind.Diapers
import fr.candelaresi.serelina.ui.trends.TrendKind.Feeds
import fr.candelaresi.serelina.ui.trends.TrendKind.Growth
import fr.candelaresi.serelina.ui.trends.TrendKind.Sleep
import kotlin.test.Test
import kotlin.test.assertEquals

class ShownChartsTest {
    private val charts = ShownCharts(listOf(Sleep, Feeds, Diapers), available = listOf(Sleep, Feeds, Growth, Diapers))

    private fun assertShown(vararg kinds: TrendKind, of: ShownCharts) = assertEquals(kinds.toList(), of.shown)

    @Test
    fun un_graphique_s_ajoute_a_la_fin_ou_a_une_place() {
        assertShown(Sleep, Feeds, Diapers, Growth, of = charts.show(Growth))
        assertShown(Growth, Sleep, Feeds, Diapers, of = charts.show(Growth, 0))
        assertEquals(emptyList(), charts.show(Growth).rest)
    }

    @Test
    fun un_graphique_deja_affiche_change_de_place_sans_se_doubler() {
        assertShown(Feeds, Diapers, Sleep, of = charts.show(Sleep, 2))
        assertShown(Feeds, Diapers, Sleep, of = charts.show(Sleep, 9))
    }

    @Test
    fun le_dernier_graphique_ne_se_retire_pas() {
        val last = charts.hide(Sleep).hide(Feeds)
        assertShown(Diapers, of = last)
        assertShown(Diapers, of = last.hide(Diapers))
    }
}
