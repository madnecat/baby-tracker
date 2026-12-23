package fr.candelaresi.serelina.ui.medication

import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class DoseRuleTest {
    private val clock = HouseholdClock(TimeZone.UTC)
    private val now = Instant.parse("2025-12-02T13:00:00Z")

    private fun rule(interval: Duration? = null, daily: Boolean = false, max: Int? = null, ago: List<Duration> = emptyList()) = DoseRule(interval, daily, max, ago.map { now - it }, clock)

    @Test
    fun l_ecart_compte_depuis_la_derniere_prise() {
        val rule = rule(6.hours, ago = listOf(4.hours, 11.hours))
        assertEquals(now + 2.hours, rule.nextPossible())
        assertEquals(DoseWarning.TooSoon, rule.warningAt(now))
        assertNull(rule.warningAt(now + 2.hours))
    }

    @Test
    fun une_dose_notee_apres_compte_aussi() {
        assertEquals(DoseWarning.TooSoon, rule(6.hours, ago = listOf(1.hours)).warningAt(now - 3.hours))
    }

    @Test
    fun le_maximum_attend_que_la_plus_ancienne_ait_24_heures() {
        val rule = rule(4.hours, max = 3, ago = listOf(5.hours, 10.hours, 20.hours))
        assertEquals(now + 4.hours, rule.nextPossible())
        assertEquals(DoseWarning.TooSoon, rule.warningAt(now))
        assertNull(rule(4.hours, max = 3, ago = listOf(5.hours, 10.hours, 25.hours)).warningAt(now))
    }

    @Test
    fun une_fois_par_jour_attend_minuit() {
        val rule = rule(daily = true, ago = listOf(5.hours))
        assertEquals(Instant.parse("2025-12-03T00:00:00Z"), rule.nextPossible())
        assertEquals(DoseWarning.TooSoon, rule.warningAt(now))
        // Notée hier soir : aujourd'hui est un autre jour.
        assertNull(rule(daily = true, ago = listOf(15.hours)).warningAt(now))
    }

    @Test
    fun a_la_demande_previent_seulement_dans_l_heure() {
        assertEquals(DoseWarning.JustGiven, rule(ago = listOf(20.minutes)).warningAt(now))
        assertNull(rule(ago = listOf(2.hours)).warningAt(now))
        assertNull(rule().warningAt(now))
    }

    @Test
    fun l_apercu_ajoute_la_dose_qu_on_s_apprete_a_noter() {
        assertEquals(now + 6.hours, rule(6.hours, ago = listOf(7.hours)).nextPossible(extra = now))
    }
}
