package fr.candelaresi.serelina.ui.onboarding

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString

class InviteModelTest : ModelTest() {
    private val sent = mutableListOf<String>()
    private var gate = CompletableDeferred(Unit)
    private var broken = false
    private var created = 0

    private val server = FakeServer { request ->
        if (request.method == HttpMethod.Delete) {
            sent += "annule ${request.url.encodedPath.substringAfterLast('/')}"
            return@FakeServer respond("", HttpStatusCode.NoContent)
        }
        val id = "inv-${++created}"
        sent += "crée $id"
        gate.await()
        if (broken) return@FakeServer error(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE")
        val answer = CreateInvitationResponse(id, "https://example.test/#token=$id", "parent", "2026-09-09T00:00:00Z")
        json(ApiJson.encodeToString(answer), HttpStatusCode.Created)
    }

    private fun model() = InviteModel(SerelinaApi(server.client), "foyer-1")

    @Test
    fun changer_de_role_annule_l_invitation_precedente() = runTest {
        val model = model()
        await { model.invitation != null }
        model.choose(InviteRole.Caregiver)
        await { model.invitation != null }
        assertEquals(listOf("crée inv-1", "annule inv-1", "crée inv-2"), sent)
    }

    @Test
    fun une_invitation_partagee_n_est_plus_annulee() = runTest {
        val model = model()
        await { model.invitation != null }
        model.keepShared()
        model.choose(InviteRole.Caregiver)
        await { model.invitation != null }
        assertEquals(listOf("crée inv-1", "crée inv-2"), sent)
    }

    @Test
    fun des_changements_rapides_ne_laissent_qu_une_invitation() = runTest {
        gate = CompletableDeferred()
        val model = model()
        await { sent.size == 1 }
        model.choose(InviteRole.Caregiver)
        model.choose(InviteRole.Parent)
        model.choose(InviteRole.Caregiver)
        gate.complete(Unit)
        await { model.invitation != null }
        assertEquals(listOf("crée inv-1", "annule inv-1", "crée inv-2"), sent)
        assertEquals("inv-2", model.invitation?.id)
    }

    @Test
    fun apres_un_echec_on_reessaie() = runTest {
        broken = true
        val model = model()
        await { model.problem != null }
        assertNull(model.invitation)
        broken = false
        model.renew()
        await { model.invitation != null }
        assertNull(model.problem)
        assertNotNull(model.invitation)
    }
}
