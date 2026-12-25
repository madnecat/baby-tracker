package fr.candelaresi.serelina.ui.time

import fr.candelaresi.serelina.ui.platform.MemorySettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.toLocalDateTime

class KnownNightTest {
    private val settings = MemorySettings()

    /** Cette heure-là à Paris, en hiver. */
    private fun at(hour: Int, minute: Int = 0) = object : Clock {
        override fun now() = Instant.parse("2026-12-25T00:00:00+01:00") + hour.hours + minute.minutes
    }

    private fun range(start: String, end: String, zone: String = "Europe/Paris") = NightRange.of(start, end, zone)!!

    @Test
    fun la_plage_du_foyer_decide_des_la_prochaine_ouverture() {
        KnownNight(settings).received(range("20:30", "06:30"))
        val reopened = KnownNight(settings)
        assertFalse(reopened.isNight(at(20, 29)))
        assertTrue(reopened.isNight(at(20, 30)))
        assertTrue(reopened.isNight(at(3)))
        assertFalse(reopened.isNight(at(6, 30)))
    }

    @Test
    fun elle_se_lit_dans_le_fuseau_du_foyer() {
        val night = KnownNight(settings).apply { received(range("19:00", "07:00", "America/Montreal")) }
        assertTrue(night.isNight(at(12)))
        assertFalse(night.isNight(at(20)))
    }

    @Test
    fun une_plage_de_jour_est_permise() {
        val night = KnownNight(settings).apply { received(range("09:00", "17:00")) }
        assertTrue(night.isNight(at(12)))
        assertFalse(night.isNight(at(3)))
    }

    @Test
    fun sans_plage_connue_l_heure_de_l_appareil_decide() {
        val never = KnownNight(settings)
        fun hourHere(clock: Clock) = clock.now().toLocalDateTime(timeZones.get(deviceTimeZone())).hour
        val supposed = (0..23).map { at(it) }.filter { never.isNight(it) }.map { hourHere(it) }
        assertEquals((0..6).toSet() + (19..23), supposed.toSet())
    }

    @Test
    fun une_deconnexion_oublie_la_plage() {
        // Toute la journée, sauf une minute : rien à voir avec une supposition.
        KnownNight(settings).run {
            received(range("00:00", "23:59"))
            forget()
        }
        assertTrue((0..23).any { !KnownNight(settings).isNight(at(it)) })
    }

    @Test
    fun une_plage_illisible_est_ignoree() {
        assertNull(NightRange.restore(""))
        assertNull(NightRange.restore("19:00 07:00 Nulle/Part"))
        assertNull(NightRange.restore("soir matin Europe/Paris"))
    }
}
