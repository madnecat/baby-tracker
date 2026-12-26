package fr.candelaresi.serelina.ui.trends.chart

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class TemperatureMarksTest {
    private val now = Instant.parse("2026-12-25T10:00:00Z")
    private val fever = TemperatureMark(now - 24.hours, 391, null)
    private val dose = TemperatureMark(now - 24.hours, null, "Paracétamol")
    private val latest = TemperatureMark(now - 2.hours, 378, null)
    private val marks = listOf(fever, dose, latest)
    private val scale = TemperatureScale(marks, now, metric = true)

    @Test
    fun la_hauteur_departage_une_prise_et_une_temperature_a_la_meme_heure() {
        assertEquals(0, marks.nearest(scale, 0.5f, 0.1f))
        assertEquals(1, marks.nearest(scale, 0.5f, 0.95f))
    }

    @Test
    fun plus_loin_l_heure_seule_compte() {
        assertEquals(2, marks.nearest(scale, 0.9f, 0.9f))
        assertEquals(2, marks.nearest(scale, 0.9f, null))
        assertNull(emptyList<TemperatureMark>().nearest(scale, 0.5f, 0.5f))
    }

    @Test
    fun les_graduations_entourent_les_valeurs() = assertEquals(360 to 400, scale.lowest to scale.highest)
}
