package fr.candelaresi.serelina.ui.main

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.platform.MemorySettings
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString

private val lea = MePerson("lea", "child", "Léa", birthDate = "2026-09-01", features = emptyList())
private val tom = MePerson("tom", "child", "Tom", birthDate = "2023-09-01", features = emptyList())

class DisplayModelTest : ModelTest() {
    private val changes = mutableListOf<PatchDisplayPreferencesRequest>()
    private var held: CompletableDeferred<Unit>? = null
    private val server = FakeServer { request ->
        if (request.method == HttpMethod.Patch) {
            changes += ApiJson.decodeFromString<PatchDisplayPreferencesRequest>((request.body as TextContent).text)
            held?.await()
        }
        json(ApiJson.encodeToString(DisplayPreferencesBody(displayedPersonId = "tom")))
    }
    private val settings = MemorySettings()

    private fun model() = DisplayModel(SerelinaApi(server.client), settings, "foyer")

    @Test
    fun un_nouvel_appareil_reprend_la_personne_du_compte() = runTest {
        val model = model()
        awaitIdle(model, loops = 1)
        assertEquals("tom", model.personId)
    }

    @Test
    fun la_derniere_personne_choisie_ici_l_emporte_au_demarrage() = runTest {
        val model = model()
        model.show(lea)
        awaitIdle(model, loops = 1)
        val restarted = model()
        assertEquals("lea", restarted.personId)
        awaitIdle(restarted, loops = 1)
        assertEquals("lea", restarted.personId)
        assertEquals(PatchDisplayPreferencesRequest(displayedPersonId = "lea"), changes.single())
    }

    @Test
    fun dix_changements_de_cartes_pendant_un_envoi_n_en_font_qu_un_de_plus() = runTest {
        val model = model()
        awaitIdle(model, loops = 1)
        held = CompletableDeferred()
        var saved = 0
        repeat(10) { model.change(TodayCardsPreferences(hidden = List(it) { index -> "$index" })) { saved++ } }
        held!!.complete(Unit)
        await { saved == 2 }
        assertEquals(listOf(0, 9), changes.map { it.todayCards!!.hidden.size })
        assertNull(model.problem)
    }

    @Test
    fun la_personne_affichee_se_rabat_sur_le_premier_enfant_puis_sur_un_parent() {
        val parent = MePerson("moi", "adult", "Camille", accountId = "compte", features = emptyList())
        val people = People(listOf(lea, tom), listOf(parent), "compte")
        assertEquals(tom, people.shown("tom"))
        assertEquals(lea, people.shown("parti"))
        assertEquals(parent, People(emptyList(), listOf(parent), "compte").shown(null))
        assertNull(People(emptyList(), emptyList(), "compte").shown(null))
    }
}
