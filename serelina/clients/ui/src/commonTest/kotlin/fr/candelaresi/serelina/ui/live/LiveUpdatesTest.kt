package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.api.me
import fr.candelaresi.serelina.ui.api.unauthenticated
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Une connexion jouée à la main : le test choisit ce qu'elle reçoit et quand elle tombe. */
private class FakeSocket : LiveSocket {
    class Connection(val householdId: String, val onNotice: suspend (LiveNotice) -> Unit) {
        val end = CompletableDeferred<Unit>()
    }

    val connections = Channel<Connection>(Channel.UNLIMITED)

    override suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit) {
        val connection = Connection(householdId, onNotice)
        connections.send(connection)
        connection.end.await()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LiveUpdatesTest {
    private val socket = FakeSocket()

    /** Le serveur joué répond hors du temps simulé du test : on attend l'état voulu plutôt que de laisser filer l'horloge. */
    private fun TestScope.start(server: FakeServer): AccountSession {
        val session = AccountSession(server.client)
        backgroundScope.launch { LiveUpdates(session, socket).run() }
        return session
    }

    @Test
    fun une_connexion_tombee_est_rouverte() = runTest {
        start(FakeServer(storedToken = "jeton") { me() })
        val first = socket.connections.receive()
        assertEquals("foyer-1", first.householdId)
        first.end.complete(Unit)
        assertEquals("foyer-1", socket.connections.receive().householdId)
    }

    @Test
    fun apres_une_deconnexion_a_distance_l_app_ne_se_reconnecte_pas() = runTest {
        val server = FakeServer(storedToken = "jeton") { me() }
        val session = start(server)
        val connection = socket.connections.receive()
        server.answer = { unauthenticated() }
        connection.end.complete(Unit)
        session.state.first { it == SessionState.SignedOut }
        testScheduler.advanceTimeBy(120.seconds)
        assertTrue(socket.connections.isEmpty)
    }

    @Test
    fun un_avis_foyer_recharge_le_compte_et_suit_le_nouveau_foyer() = runTest {
        val server = FakeServer(storedToken = "jeton") { me() }
        start(server)
        val connection = socket.connections.receive()
        server.answer = { me("foyer-2") }
        connection.onNotice(LiveNotice(LiveKind.HOUSEHOLD))
        assertEquals("foyer-2", socket.connections.receive().householdId)
    }

    @Test
    fun une_panne_a_l_ouverture_se_repare_toute_seule() = runTest {
        val server = FakeServer(storedToken = "jeton") { throw Error("hors ligne") }
        val session = start(server)
        session.state.first { it is SessionState.Unavailable }
        server.answer = { me() }
        assertEquals("foyer-1", socket.connections.receive().householdId)
    }

    @Test
    fun sans_temps_reel_les_ecrans_se_rechargent_quand_meme() = runTest {
        val session = AccountSession(FakeServer(storedToken = "jeton") { me() }.client)
        val updates = LiveUpdates(session, socket)
        val reload = async { updates.notices.first() }
        backgroundScope.launch { updates.run() }
        // Refusée avant son premier message.
        socket.connections.receive().end.complete(Unit)
        assertEquals(LiveKind.READY, reload.await().kind)
    }
}
