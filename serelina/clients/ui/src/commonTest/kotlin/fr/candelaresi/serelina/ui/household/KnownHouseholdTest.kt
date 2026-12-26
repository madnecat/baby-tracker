package fr.candelaresi.serelina.ui.household

import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.platform.MemorySettings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KnownHouseholdTest {
    private val known = KnownHousehold(MemorySettings())
    private val me = MePerson("moi", "adult", "Camille", accountId = "compte", features = emptyList())
    private val child = MePerson("lea", "child", "Léa", features = emptyList())

    private fun household(id: String, vararg persons: MePerson, role: String = "parent") = MeHousehold(id, "Europe/Paris", role, persons.toList())

    @Test
    fun une_premiere_connexion_n_explique_rien() = assertFalse(known.wasReplaced("compte", household("a", me)))

    @Test
    fun un_foyer_vide_a_la_place_de_l_ancien_s_explique_une_fois() {
        known.seen("compte", "a")
        assertFalse(known.wasReplaced("compte", household("a", me)))
        assertTrue(known.wasReplaced("compte", household("b", me)))
        known.seen("compte", "b")
        assertFalse(known.wasReplaced("compte", household("b", me)))
    }

    /** Une invitation acceptée change aussi de foyer, mais celui-là a quelqu'un. */
    @Test
    fun rejoindre_un_foyer_n_est_pas_en_perdre_un() {
        known.seen("compte", "a")
        assertFalse(known.wasReplaced("compte", household("b", me, child)))
        assertFalse(known.wasReplaced("compte", household("b", role = "caregiver")))
    }

    @Test
    fun partir_de_soi_meme_ne_s_explique_pas() {
        known.seen("compte", "a")
        known.left("compte")
        assertFalse(known.wasReplaced("compte", household("b", me)))
    }

    @Test
    fun deux_comptes_du_meme_appareil_ne_se_melangent_pas() {
        known.seen("compte", "a")
        assertFalse(known.wasReplaced("autre", household("b")))
    }
}
