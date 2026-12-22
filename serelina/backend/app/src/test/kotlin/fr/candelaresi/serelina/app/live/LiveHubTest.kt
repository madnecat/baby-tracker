package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.TEST_DATABASE
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.live.LiveListener
import fr.candelaresi.serelina.persistence.live.LiveSignal
import kotlinx.coroutines.runBlocking
import java.util.UUID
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
        val slow = connection(home).also { hub.register(it) }
        val fast = connection(home).also { hub.register(it) }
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
        val here = connection(HouseholdId.random()).also { hub.register(it) }
        val elsewhere = connection(HouseholdId.random()).also { hub.register(it) }
        hub.dispatch(LiveSignal.Notice(here.householdId, "event"))
        assertTrue(here.queue.tryReceive().isSuccess)
        assertTrue(elsewhere.queue.tryReceive().isFailure)
    }

    @Test
    fun `le plafond compte par compte, meme en ouvrant tout en meme temps, et une connexion fermee libere sa place`() {
        val account = AccountId.random()
        fun attempt() = LiveConnection(HouseholdId.random(), account, UUID.randomUUID().toString(), Role.PARENT)
        val opened = List(100) { attempt() }.parallelStream().filter(hub::register).toList()
        assertEquals(LiveHub.MAX_PER_ACCOUNT, opened.size)
        assertTrue(hub.register(connection(HouseholdId.random())), "un autre compte n'est pas gêné")
        hub.unregister(opened.first())
        assertFalse(hub.isFull(account))
        assertTrue(hub.register(attempt()))
    }
}
