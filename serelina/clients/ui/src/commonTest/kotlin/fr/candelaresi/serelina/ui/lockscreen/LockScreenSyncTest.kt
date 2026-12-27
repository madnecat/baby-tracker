package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.ui.platform.MemorySettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LockScreenSyncTest {
    private val screen = FakeLockScreen()
    private val settings = MemorySettings()

    /** Une app relancée ne se souvient que de ses réglages. */
    private val sync get() = LockScreenSync(screen, settings)

    private var now = Instant.parse("2026-12-20T14:00:00Z")

    private fun show(personId: String, vararg wanted: WantedCard) = sync.show(personId, now, wanted.toList())

    private fun card(id: String, opens: Boolean = true, title: String = "") =
        WantedCard(LockScreenCard(id, "Léa", "feeding", title, 0, null, null, null, emptyList()), opens)

    @Test
    fun une_carte_s_ouvre_change_puis_se_ferme() {
        show("lea", card("lea/a", title = "gauche"))
        show("lea", card("lea/a", title = "droite"))
        assertEquals("droite", screen.cards["lea/a"]?.title)
        show("lea")
        assertEquals(emptyList(), screen.shown())
    }

    @Test
    fun une_carte_fermee_a_la_main_ne_revient_pas() {
        show("lea", card("lea/a"))
        screen.cards.clear()
        show("lea", card("lea/a"))
        show("lea", card("lea/a"), card("lea/b"))
        assertEquals(listOf("lea/b"), screen.shown())
    }

    @Test
    fun une_carte_refusee_par_le_systeme_est_reproposee() {
        screen.allowed = false
        show("lea", card("lea/a"))
        screen.allowed = true
        show("lea", card("lea/a"))
        assertEquals(listOf("lea/a"), screen.shown())
    }

    @Test
    fun une_carte_qui_ne_s_ouvre_pas_seule_tient_a_jour_celle_deja_ouverte() {
        show("camille", card("camille/c", opens = false))
        assertEquals(emptyList(), screen.shown())
        show("camille", card("camille/c"))
        show("camille", card("camille/c", opens = false, title = "entre deux"))
        assertEquals("entre deux", screen.cards["camille/c"]?.title)
    }

    @Test
    fun les_cartes_des_autres_restent_tant_qu_ils_sont_du_foyer() {
        show("lea", card("lea/a"))
        show("tom", card("tom/b"))
        assertEquals(listOf("lea/a", "tom/b"), screen.shown())
        sync.keepOnly(listOf("tom"))
        assertEquals(listOf("tom/b"), screen.shown())
        sync.clear()
        assertEquals(emptyList(), screen.shown())
    }

    @Test
    fun une_reponse_plus_ancienne_ne_rouvre_pas_une_carte_fermee() {
        show("lea", card("lea/a"))
        now += 2.seconds
        show("lea")
        now -= 1.seconds
        show("lea", card("lea/a"))
        assertEquals(emptyList(), screen.shown())
    }
}
