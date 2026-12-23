package fr.candelaresi.serelina.ui.invitation

import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import io.ktor.http.HttpStatusCode
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield

@OptIn(ExperimentalCoroutinesApi::class)
class InvitationTest {
    @BeforeTest
    fun avant() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun apres() = Dispatchers.resetMain()

    @Test
    fun de_s_elide_devant_une_voyelle_ou_un_h() {
        assertEquals("de Léa", frenchOf("Léa"))
        assertEquals("d’Emma", frenchOf("Emma"))
        assertEquals("d’Élise", frenchOf("Élise"))
        assertEquals("d’Hugo", frenchOf("Hugo"))
        assertEquals("d’Yves", frenchOf("Yves"))
        assertEquals("de Yann", frenchOf("Yann"))
    }

    @Test
    fun les_jours_restants_comptent_le_jour_entame_et_au_moins_un() {
        val now = Instant.parse("2026-12-23T12:00:00Z")
        assertEquals(7, daysLeft("2026-12-30T11:59:00Z", now))
        assertEquals(5, daysLeft("2026-12-27T13:00:00Z", now))
        assertEquals(1, daysLeft("2026-12-23T11:00:00Z", now))
        assertNull(daysLeft("demain", now))
    }

    @Test
    fun une_invitation_refusee_a_l_ouverture_est_expiree() = runTest {
        val server = FakeServer { error(HttpStatusCode.Gone, "INVITATION_INVALID") }
        val model = InvitationModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        while (model.invitation == null) yield()
        assertTrue(model.expired)
    }

    @Test
    fun accepter_une_invitation_annulee_entre_temps_la_dit_expiree() = runTest {
        val server = FakeServer { json("""{"childrenNames":[],"role":"parent","expiresAt":"2026-12-30T12:00:00Z"}""") }
        val model = InvitationModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        while (model.invitation == null) yield()
        assertFalse(model.expired)

        server.answer = { error(HttpStatusCode.Gone, "INVITATION_INVALID") }
        model.accept()
        while (model.sending) yield()
        assertTrue(model.expired)
    }
}
