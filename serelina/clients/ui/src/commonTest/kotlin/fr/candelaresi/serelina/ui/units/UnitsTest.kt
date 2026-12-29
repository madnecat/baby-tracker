package fr.candelaresi.serelina.ui.units

import kotlin.test.Test
import kotlin.test.assertEquals

class UnitsTest {
    @Test
    fun trois_pays_comptent_en_unites_imperiales() {
        for (region in listOf("US", "LR", "MM")) assertEquals(Units.Imperial, Units.ofRegion(region), region)
        for (region in listOf("GB", "FR", null)) assertEquals(Units.Metric, Units.ofRegion(region), region)
    }
}
