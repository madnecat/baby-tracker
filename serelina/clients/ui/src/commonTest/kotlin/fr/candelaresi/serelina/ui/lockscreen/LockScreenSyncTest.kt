package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.ui.platform.MemorySettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** L'écran verrouillé, en mémoire. */
internal class FakeLockScreen(var allowed: Boolean = true) : LockScreen {
    val cards = linkedMapOf<String, LockScreenCard>()
    val warnings = mutableMapOf<String, String>()
    override fun shown() = cards.keys.toList()
    override fun show(card: LockScreenCard): Boolean {
        if (allowed) cards[card.id] = card
        return allowed
    }
    override fun warn(id: String, text: String) {
        warnings[id] = text
    }
    override fun remove(id: String) {
        cards.remove(id)
    }
}

class LockScreenSyncTest {
    private val screen = FakeLockScreen()
    private val settings = MemorySettings()

    /** Une app relancée ne se souvient que de ses réglages. */
    private val sync get() = LockScreenSync(screen, settings)

    private fun card(id: String, opens: Boolean = true, title: String = "") =
        WantedCard(LockScreenCard(id, "Léa", "feeding", title, 0, null, null, null, emptyList()), opens)

    @Test
    fun une_carte_s_ouvre_change_puis_se_ferme() {
        sync.show("lea", listOf(card("lea/a", title = "gauche")))
        sync.show("lea", listOf(card("lea/a", title = "droite")))
        assertEquals("droite", screen.cards["lea/a"]?.title)
        sync.show("lea", emptyList())
        assertEquals(emptyList(), screen.shown())
    }

    @Test
    fun une_carte_fermee_a_la_main_ne_revient_pas() {
        sync.show("lea", listOf(card("lea/a")))
        screen.cards.clear()
        sync.show("lea", listOf(card("lea/a")))
        sync.show("lea", listOf(card("lea/a"), card("lea/b")))
        assertEquals(listOf("lea/b"), screen.shown())
    }

    @Test
    fun une_carte_refusee_par_le_systeme_est_reproposee() {
        screen.allowed = false
        sync.show("lea", listOf(card("lea/a")))
        screen.allowed = true
        sync.show("lea", listOf(card("lea/a")))
        assertEquals(listOf("lea/a"), screen.shown())
    }

    @Test
    fun une_carte_qui_ne_s_ouvre_pas_seule_tient_a_jour_celle_deja_ouverte() {
        sync.show("camille", listOf(card("camille/c", opens = false)))
        assertEquals(emptyList(), screen.shown())
        sync.show("camille", listOf(card("camille/c")))
        sync.show("camille", listOf(card("camille/c", opens = false, title = "entre deux")))
        assertEquals("entre deux", screen.cards["camille/c"]?.title)
    }

    @Test
    fun les_cartes_des_autres_restent_tant_qu_ils_sont_du_foyer() {
        sync.show("lea", listOf(card("lea/a")))
        sync.show("tom", listOf(card("tom/b")))
        assertEquals(listOf("lea/a", "tom/b"), screen.shown())
        sync.keepOnly(listOf("tom"))
        assertEquals(listOf("tom/b"), screen.shown())
        sync.clear()
        assertEquals(emptyList(), screen.shown())
    }
}
