package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.me
import fr.candelaresi.serelina.ui.onboarding.BirthChoice
import fr.candelaresi.serelina.ui.onboarding.ChildForm
import fr.candelaresi.serelina.ui.onboarding.ChildSex
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString

class BirthModelTest : ModelTest() {
    private var refusal: String? = null
    private var sent: String? = null
    private var refreshed = 0
    private val server = FakeServer(storedToken = "jeton") { request ->
        if (request.url.encodedPath.endsWith("/me")) {
            refreshed++
            return@FakeServer me()
        }
        sent = (request.body as TextContent).text
        refusal?.let { return@FakeServer error(HttpStatusCode.Conflict, it) }
        json(ApiJson.encodeToString(MePerson("enfant", "child", "Noé", birthDate = "2026-12-19", features = emptyList())))
    }
    private val model = BirthModel(SerelinaApi(server.client), AccountSession(server.client), PersonKey("foyer", "enfant"))
    private val form = ChildForm(sex = ChildSex.Male).choose(BirthChoice.Yesterday, LocalDate(2026, 12, 20))

    @Test
    fun la_naissance_part_avec_le_prenom_et_l_enfant_est_relu() = runTest {
        model.save(form, " Noé ")
        await { model.done != null }
        assertEquals(BirthRequest("2026-12-19", "Noé", "male"), ApiJson.decodeFromString(sent!!))
        assertEquals(1, refreshed)
    }

    @Test
    fun une_naissance_deja_enregistree_par_l_autre_parent_convient() = runTest {
        refusal = "ALREADY_BORN"
        model.save(form, "Noé")
        await { model.done != null }
        assertNull(model.problem)
    }

    @Test
    fun un_refus_garde_la_feuille_ouverte() = runTest {
        refusal = "VALIDATION_FAILED"
        model.save(form, "Noé")
        await { model.problem != null }
        assertEquals(ErrorCode.VALIDATION_FAILED, model.refusal)
        assertNull(model.done)
    }
}
