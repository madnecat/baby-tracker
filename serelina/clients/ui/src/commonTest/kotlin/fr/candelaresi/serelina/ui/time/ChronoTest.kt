package fr.candelaresi.serelina.ui.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class ChronoTest {
    private val now = Instant.parse("2026-12-20T14:00:00Z")

    @Test
    fun les_heures_n_apparaissent_qu_a_partir_d_une_heure() {
        assertEquals("00:00", clockText(Duration.ZERO))
        assertEquals("08:12", clockText(8.minutes + 12.seconds))
        assertEquals("1:04:10", clockText(1.hours + 4.minutes + 10.seconds))
    }

    @Test
    fun un_chrono_ajoute_le_temps_deja_compte_et_s_arrete_en_pause() {
        assertEquals(7.minutes, Chrono(5.minutes, now - 2.minutes).at(now))
        assertEquals(5.minutes, Chrono(5.minutes).at(now))
        // Une montre en retard sur le serveur ne donne pas un temps négatif.
        assertEquals(Duration.ZERO, Chrono(Duration.ZERO, now + 3.seconds).at(now))
    }

    @Test
    fun l_heure_du_foyer_suit_le_serveur_et_ignore_un_ecart_minime() {
        val device = object : Clock {
            override fun now() = now
        }
        val clock = HouseholdClock(TimeZone.UTC, device = device)
        assertSame(clock, clock.syncedWith(now + 800.milliseconds))
        assertEquals(now + 5.minutes, clock.syncedWith(now + 5.minutes).now())
    }

    @Test
    fun l_age_se_dit_en_jours_puis_semaines_mois_et_annees() {
        val birth = LocalDate(2026, 1, 10)
        assertEquals(Age(0, Age.Step.Days), Age.of(birth, birth))
        assertEquals(Age(13, Age.Step.Days), Age.of(birth, LocalDate(2026, 1, 23)))
        assertEquals(Age(2, Age.Step.Weeks), Age.of(birth, LocalDate(2026, 1, 24)))
        assertEquals(Age(2, Age.Step.Months), Age.of(birth, LocalDate(2026, 3, 10)))
        assertEquals(Age(23, Age.Step.Months), Age.of(birth, LocalDate(2028, 1, 9)))
        assertEquals(Age(2, Age.Step.Years), Age.of(birth, LocalDate(2028, 1, 10)))
    }
}
