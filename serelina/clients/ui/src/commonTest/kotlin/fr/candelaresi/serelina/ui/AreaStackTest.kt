package fr.candelaresi.serelina.ui

import androidx.compose.runtime.mutableStateListOf
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.api.me
import kotlin.test.Test
import kotlin.test.assertEquals

class AreaStackTest {
    private fun stack(vararg areas: Area) = AreaStack(mutableStateListOf(*areas))

    @Test
    fun deux_appuis_rapides_n_ouvrent_qu_un_ecran() {
        val stack = stack(Area.Welcome)
        stack.open(Area.Join)
        stack.open(Area.Join)
        stack.back(Area.Join)
        stack.back(Area.Join)
        assertEquals(listOf<Area>(Area.Welcome), stack.areas)
    }

    @Test
    fun la_pile_n_est_jamais_vide() {
        val stack = stack(Area.Welcome)
        stack.back()
        assertEquals(listOf<Area>(Area.Welcome), stack.areas)
    }

    @Test
    fun une_session_retrouvee_ouvre_les_onglets_sans_fermer_un_lien() {
        val opened = stack(Area.Welcome)
        opened.follow(SessionState.SignedIn(me()))
        assertEquals(listOf<Area>(Area.Main), opened.areas)

        val invitation = Area.Invitation("jeton")
        val byLink = stack(Area.Welcome, invitation)
        byLink.follow(SessionState.SignedIn(me()))
        assertEquals<Area>(invitation, byLink.current)
    }

    @Test
    fun une_session_perdue_ramene_a_bienvenue_seulement_depuis_un_ecran_du_compte() {
        val inside = stack(Area.Main, Area.Child(firstSteps = false))
        inside.follow(SessionState.SignedOut)
        assertEquals(listOf<Area>(Area.Welcome), inside.areas)

        val outside = stack(Area.Welcome, Area.Join)
        outside.follow(SessionState.SignedOut)
        assertEquals<Area>(Area.Join, outside.current)
    }
}
