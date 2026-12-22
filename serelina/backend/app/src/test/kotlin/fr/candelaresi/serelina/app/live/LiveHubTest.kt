package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.TEST_DATABASE
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.live.LiveListener
import fr.candelaresi.serelina.persistence.live.LiveSignal
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** L'aiguillage des avis d'un pod, sans réseau (reporté de B-107, fait en B-114). */
class LiveHubTest {
    private val hub = LiveHub(LiveListener(TEST_DATABASE))

    private fun connection(household: HouseholdId, token: String = "jeton") = LiveConnection(household, AccountId.random(), token, Role.PARENT)

    @Test
    fun `une app trop lente est debranchee quand sa file est pleine, les autres non`() = runBlocking {
        val home = HouseholdId.random()
        val slow = connection(home).also(hub::register)
        val fast = connection(home).also(hub::register)
        var received = 0
        repeat(65) {
            hub.dispatch(LiveSignal.Notice(home, "event"))
            if (fast.queue.tryReceive().isSuccess) received++
        }
        assertEquals(65, received)
        // Les 64 avis déjà en file sortent, puis la file est fermée : la connexion se ferme en 1013.
        repeat(64) { assertTrue(slow.queue.receiveCatching().isSuccess) }
        assertTrue(slow.queue.receiveCatching().isClosed)
    }

    @Test
    fun `un avis ne va qu'aux connexions de son foyer`() {
        val here = connection(HouseholdId.random()).also(hub::register)
        val elsewhere = connection(HouseholdId.random()).also(hub::register)
        hub.dispatch(LiveSignal.Notice(here.householdId, "event"))
        assertTrue(here.queue.tryReceive().isSuccess)
        assertTrue(elsewhere.queue.tryReceive().isFailure)
    }

    @Test
    fun `le plafond compte par session, et une connexion fermee libere sa place`() {
        val open = List(LiveHub.MAX_PER_SESSION) { connection(HouseholdId.random(), "a").also(hub::register) }
        assertTrue(hub.isFull("a"))
        assertFalse(hub.isFull("b"))
        hub.unregister(open.first())
        assertFalse(hub.isFull("a"))
    }
}
