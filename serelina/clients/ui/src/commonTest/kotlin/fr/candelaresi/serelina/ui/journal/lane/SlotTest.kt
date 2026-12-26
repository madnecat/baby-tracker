package fr.candelaresi.serelina.ui.journal.lane

import fr.candelaresi.serelina.ui.event.EventKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private fun at(time: String) = Instant.parse("2026-12-20T$time:00Z")

private val Now = at("16:02")
private val Day = DaySpan(at("00:00"), at("00:00") + 24.hours)
private val Nap = Mark("sieste", EventKind.Sleep, at("13:00"), at("14:00"))

class SlotTest {
    private val slot = Slot(EventKind.Sleep, at("10:00"), at("11:00"))

    @Test
    fun une_poignee_avance_par_5_min_sans_croiser_l_autre() {
        assertEquals(at("10:25"), slot.startingAt(at("10:23"), Now).start)
        assertEquals(at("10:55"), slot.startingAt(at("12:00"), Now).start)
        assertEquals(at("10:05"), slot.endingAt(at("09:00"), Now).end)
    }

    @Test
    fun une_saisie_de_moins_de_5_min_ne_s_allonge_pas_toute_seule() {
        val short = Slot(EventKind.TummyTime, at("10:02"), at("10:03"))
        assertEquals(at("10:03"), short.startingAt(at("10:00"), Now).end)
        assertEquals(at("10:03"), short.endingAt(at("10:00"), Now).end)
    }

    @Test
    fun une_contraction_se_deplace_a_la_minute_avec_ses_secondes_et_sa_duree() {
        val contraction = Slot(EventKind.Contraction, at("10:02") + 30.seconds, at("10:03") + 33.seconds)
        assertEquals(contraction.copy(start = at("09:58") + 30.seconds, end = at("09:59") + 33.seconds), contraction.movedTo(at("09:58") + 40.seconds, Now))
        assertEquals(Now, contraction.movedTo(at("18:00"), Now).end)
    }

    @Test
    fun une_contraction_oubliee_se_raccourcit() {
        val forgotten = Slot(EventKind.Contraction, at("10:02"), at("11:22"))
        assertEquals(at("10:03") + 5.seconds, forgotten.lasting(65.seconds, Now).end)
        assertEquals(Now, Slot(EventKind.Contraction, Now - 30.seconds, Now - 10.seconds).lasting(5.minutes, Now).end)
    }

    /** Retour de Thomas : une fenêtre pleine d'heures à venir laissait croire qu'on pouvait y tirer la poignée. */
    @Test
    fun la_frise_agrandie_ne_montre_guere_les_heures_a_venir() {
        val zoom = Slot(EventKind.Sleep, Now - 90.minutes, Now).zoom(Now)
        assertEquals(6.hours, zoom.length)
        assertTrue(zoom.to >= Now + 30.minutes && zoom.to <= Now + 90.minutes)
    }

    @Test
    fun rien_ne_finit_apres_maintenant() {
        assertEquals(Now, slot.endingAt(at("18:00"), Now).end)
        val moved = slot.movedTo(at("18:00"), Now)
        assertEquals(Now, moved.end)
        assertEquals(1.hours, moved.end!! - moved.start)
        assertEquals(Now, Slot(EventKind.Bottle, at("10:00")).startingAt(at("18:00"), Now).start)
    }

    @Test
    fun se_toucher_n_est_pas_se_chevaucher() {
        assertTrue(Slot(EventKind.Sleep, at("12:00"), at("13:00")).overlapped(listOf(Nap), Now).isEmpty())
        assertEquals(listOf(Nap), Slot(EventKind.Sleep, at("12:00"), at("13:05")).overlapped(listOf(Nap), Now))
        // Un autre type a le droit : dormir pendant une sortie.
        assertTrue(Slot(EventKind.Outing, at("12:00"), at("13:05")).overlapped(listOf(Nap), Now).isEmpty())
        assertEquals(listOf(Nap), Slot(EventKind.Sleep, at("12:00"), running = true).overlapped(listOf(Nap), Now))
    }

    @Test
    fun un_creneau_dessine_s_arrete_a_la_saisie_voisine() {
        fun drawn(from: String, to: String) = Slot.drawn(EventKind.Sleep, at(from), at(to), listOf(Nap), Day, Now)
        assertEquals(Slot(EventKind.Sleep, at("11:30"), at("13:00")), drawn("11:31", "13:40"))
        assertEquals(Slot(EventKind.Sleep, at("14:00"), at("15:00")), drawn("15:00", "12:00"))
        assertEquals(Now, drawn("15:00", "18:00")?.end)
        assertNull(drawn("13:30", "15:00"))
        assertNull(drawn("17:00", "18:00"))
        assertNull(drawn("11:30", "11:32"))
    }

    @Test
    fun la_frise_agrandie_contient_tout_le_creneau() {
        val nap = slot.zoom(Now)
        assertEquals(6.hours, nap.length)
        assertTrue(nap.from <= slot.start && slot.end!! <= nap.to)
        val night = Slot(EventKind.Sleep, at("00:10"), at("11:50"))
        val shown = night.zoom(Now)
        assertTrue(shown.from <= night.start && night.end!! <= shown.to)
    }

    @Test
    fun sans_rien_dessiner_on_propose_la_derniere_heure() {
        assertEquals(Slot(EventKind.Sleep, at("15:00"), at("16:00")), Slot.suggested(EventKind.Sleep, emptyList(), Day, Now))
        assertEquals(1.hours, Slot.suggested(EventKind.Sleep, emptyList(), Day, Day.from + 3.minutes).let { it.end!! - it.start })
        val short = Nap.copy(to = at("15:20"))
        assertEquals(at("15:20"), Slot.suggested(EventKind.Sleep, listOf(short), Day, Now).start)
        assertEquals(at("13:00"), Slot.suggested(EventKind.Sleep, emptyList(), Day, Now + 24.hours).end)
        assertEquals(at("10:10"), (at("10:07") + 30.minutes / 60).rounded())
    }
}
