package fr.candelaresi.serelina.ui.household

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.navigation.Panel
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class HouseholdModelsTest : ModelTest() {
    private val lea = MePerson("lea", "child", "Léa", features = listOf("diapers"))
    private val person = ApiJson.encodeToString(lea)
    private var quits = 0
    private var reads = 0
    private var unseen: Panel? = null

    private fun removal(server: FakeServer) = MemberRemovalModel(SerelinaApi(server.client), "foyer", "moi", { quits++ }, { reads++ }, { unseen = it })

    @Test
    fun retirer_quelqu_un_deja_parti_reussit() = runTest {
        val model = removal(FakeServer { error(HttpStatusCode.NotFound, "NOT_FOUND") })
        model.remove("nounou")
        await { !model.sending }
        assertNotNull(model.done)
        assertEquals(1, reads)
        assertEquals(0, quits)
    }

    @Test
    fun quitter_soi_meme_ne_relit_pas_la_liste_de_l_ancien_foyer() = runTest {
        val model = removal(FakeServer { json("", HttpStatusCode.NoContent) })
        model.remove("moi")
        await { !model.sending }
        assertNotNull(model.done)
        assertEquals(1, quits)
        assertEquals(0, reads)
    }

    /** L'autre parent est parti entre-temps : la liste relue montre pourquoi c'est refusé. */
    @Test
    fun le_dernier_parent_ne_part_pas() = runTest {
        val model = removal(FakeServer { error(HttpStatusCode.Conflict, "LAST_PARENT") })
        model.remove("moi")
        await { !model.sending }
        assertNull(model.done)
        assertNotNull(model.problem)
        assertEquals(0, quits)
        assertEquals(1, reads)
    }

    @Test
    fun un_interrupteur_touche_deux_fois_finit_sur_le_dernier_choix() = runTest {
        val first = CompletableDeferred<Unit>()
        var calls = 0
        val server = FakeServer {
            if (++calls == 1) first.await()
            json(person)
        }
        val model = FeatureSwitchesModel(SerelinaApi(server.client), "foyer") { true }
        model.set(lea, "diapers", false)
        assertFalse(model.isOn(lea, "diapers"))
        model.set(lea, "diapers", true)
        assertTrue(model.isOn(lea, "diapers"))
        first.complete(Unit)
        awaitIdle(model, loops = 0)
        assertEquals(2, calls)
        assertTrue(model.isOn(lea, "diapers"))
    }

    @Test
    fun un_interrupteur_refuse_revient_a_sa_place() = runTest {
        val model = FeatureSwitchesModel(SerelinaApi(FakeServer { throw IOException("coupé") }.client), "foyer") { true }
        model.set(lea, "diapers", false)
        awaitIdle(model, loops = 0)
        assertTrue(model.isOn(lea, "diapers"))
        assertNotNull(model.problem)
    }

    /** Enregistré, mais le compte n'a pas pu être relu. */
    @Test
    fun un_interrupteur_enregistre_ne_revient_pas_en_arriere() = runTest {
        val model = FeatureSwitchesModel(SerelinaApi(FakeServer { json(person) }.client), "foyer") { false }
        model.set(lea, "diapers", false)
        awaitIdle(model, loops = 0)
        assertFalse(model.isOn(lea, "diapers"))
        assertNull(model.problem)
        // Le compte relu plus tard fait foi : l'autre parent a pu la rallumer.
        assertTrue(model.isOn(lea.copy(), "diapers"))
    }

    @Test
    fun un_profil_ferme_avant_l_echec_se_rouvre_sur_sa_feuille() = runTest {
        val sent = CompletableDeferred<Unit>()
        val server = FakeServer {
            sent.await()
            throw IOException("coupé")
        }
        val model = ProfileModel(SerelinaApi(server.client), "foyer", { reads++ }, { id, _ -> Panel.ChildName(id) }, { unseen = it })
        model.opened("feuille")
        model.change("lea", UpdateChildRequest(displayName = "Léa-Lou"))
        model.closed("feuille")
        sent.complete(Unit)
        await { unseen != null }
        assertEquals(Panel.ChildName("lea"), assertIs<Panel.NotSaved>(unseen).form)
        assertEquals(0, reads)
    }
}
