package fr.candelaresi.serelina.ui.invitation

import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class InvitationModelTest : ModelTest() {
    @Test
    fun une_invitation_refusee_a_l_ouverture_est_expiree() = runTest {
        val server = FakeServer { error(HttpStatusCode.Gone, "INVITATION_INVALID") }
        val model = InvitationModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        await { model.invitation != null }
        assertTrue(model.expired)
    }

    @Test
    fun accepter_une_invitation_annulee_entre_temps_la_dit_expiree() = runTest {
        val server = FakeServer { json("""{"childrenNames":[],"role":"parent","expiresAt":"2026-12-30T12:00:00Z"}""") }
        val model = InvitationModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        await { model.invitation != null }
        assertFalse(model.expired)

        server.answer = { error(HttpStatusCode.Gone, "INVITATION_INVALID") }
        model.accept()
        await { !model.sending }
        assertTrue(model.expired)
    }
}
