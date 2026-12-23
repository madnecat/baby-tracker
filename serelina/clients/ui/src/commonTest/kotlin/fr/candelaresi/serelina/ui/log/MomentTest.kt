package fr.candelaresi.serelina.ui.log

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class MomentTest {
    private val now = Instant.parse("2025-12-02T13:07:42Z")

    @Test
    fun la_roue_remonte_de_24_heures_par_pas_de_5_minutes() {
        val times = Moment.wheelTimes(now)
        assertEquals(Instant.parse("2025-12-02T13:05:00Z"), times.last())
        assertEquals(times.last() - 24.hours, times.first())
        assertEquals(289, times.size)
    }

    @Test
    fun il_y_a_se_compte_au_moment_d_enregistrer() {
        assertEquals(Instant.parse("2025-12-02T12:57:42Z"), Moment.Ago(10).at(now))
    }
}
