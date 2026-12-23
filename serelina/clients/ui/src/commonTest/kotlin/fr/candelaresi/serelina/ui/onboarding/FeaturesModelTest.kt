package fr.candelaresi.serelina.ui.onboarding

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.me
import fr.candelaresi.serelina.ui.child.ChildDraft
import fr.candelaresi.serelina.ui.child.ChildSex
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString

private val parent = MePerson("parent-1", "adult", "Camille", accountId = "compte-1")
private val household = MeHousehold("foyer-1", "Europe/Paris", "parent", listOf(parent))
private val account = me()
private val born = ChildDraft("Léa", ChildSex.Female, birthDate = LocalDate(2026, 9, 1), known = listOf("parent-1"))
private val lea = MePerson("enfant-1", "child", "Léa", birthDate = "2026-09-01", features = EssentialFeatures)
private val expected = ChildDraft("", ChildSex.Unspecified, dueDate = LocalDate(2026, 11, 1), known = listOf("parent-1"))

class FeaturesModelTest : ModelTest() {
    /** Ce qui est parti au serveur, hors « qui suis-je ». */
    private val sent = mutableListOf<String>()
    private var failing: String? = null
    private var lost: String? = null
    private var onServer = household

    private val server = FakeServer { request ->
        val path = request.url.encodedPath
        if (path.endsWith("/me")) return@FakeServer json(ApiJson.encodeToString(account.copy(household = onServer)))
        val call = "${request.method.value} ${path.substringAfter("/persons").trimStart('/')}"
        sent += call
        if (call == lost) throw IOException("réponse perdue")
        if (call == failing) return@FakeServer error(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE")
        val status = if (request.method == HttpMethod.Post) HttpStatusCode.Created else HttpStatusCode.OK
        json(ApiJson.encodeToString(MePerson("enfant-1", "child", features = EssentialFeatures)), status)
    }

    private fun model(child: ChildDraft) =
        FeaturesModel(AccountSession(server.client), SerelinaApi(server.client), household, child)

    @Test
    fun seuls_les_reglages_qui_different_partent() = runTest {
        val model = model(born)
        model.confirm(EssentialFeatures - "bottle" + "growth")
        await { model.done != null }
        assertEquals(listOf("POST ", "PUT enfant-1/features/bottle", "PUT enfant-1/features/growth"), sent)
    }

    @Test
    fun reessayer_ne_recree_jamais_l_enfant() = runTest {
        val model = model(born)
        failing = "PUT enfant-1/features/growth"
        model.confirm(EssentialFeatures + "growth")
        await { !model.sending }
        assertTrue(model.noWayBack)
        assertTrue(model.locked)
        assertNull(model.done)

        failing = null
        sent.clear()
        model.confirm(EssentialFeatures + "growth")
        await { model.done != null }
        assertEquals(listOf("PUT enfant-1/features/growth"), sent)
    }

    @Test
    fun un_echec_a_la_creation_laisse_revenir_en_arriere() = runTest {
        val model = model(born)
        failing = "POST "
        model.confirm(EssentialFeatures)
        await { !model.sending }
        assertFalse(model.noWayBack)
        assertFalse(model.locked)
    }

    @Test
    fun un_enfant_cree_sans_reponse_n_est_pas_recree_meme_en_repassant_par_l_ecran() = runTest {
        val first = model(born)
        lost = "POST "
        first.confirm(EssentialFeatures)
        await { !first.sending }
        lost = null
        sent.clear()
        onServer = household.copy(persons = listOf(parent, lea))
        val second = model(born)
        second.confirm(EssentialFeatures)
        await { second.done != null }
        assertEquals(emptyList(), sent)
    }

    @Test
    fun un_jumeau_aux_memes_reponses_est_bien_cree() = runTest {
        onServer = household.copy(persons = listOf(parent, lea))
        val model = model(born.copy(known = listOf("parent-1", "enfant-1")))
        model.confirm(EssentialFeatures)
        await { model.done != null }
        assertEquals(listOf("POST "), sent)
    }

    @Test
    fun la_grossesse_n_est_proposee_que_pour_un_enfant_a_venir() = runTest {
        assertEquals(emptyList(), model(born).parents)
        val model = model(expected)
        assertEquals(listOf(parent), model.parents)
        assertFalse("parent-1" in model.initialChoices)

        model.confirm(model.initialChoices + "parent-1")
        await { model.done != null }
        assertEquals(listOf("POST ", "PUT parent-1/features/contractions"), sent)
    }

    @Test
    fun passer_cree_l_enfant_sans_rien_regler() = runTest {
        val model = model(born)
        model.skip()
        await { model.done != null }
        assertEquals(listOf("POST "), sent)
    }

    @Test
    fun passer_apres_un_reglage_rate_n_envoie_plus_rien() = runTest {
        val model = model(born)
        failing = "PUT enfant-1/features/growth"
        model.confirm(EssentialFeatures + "growth")
        await { !model.sending }
        sent.clear()
        model.skip()
        await { model.done != null }
        assertEquals(emptyList(), sent)
    }
}
