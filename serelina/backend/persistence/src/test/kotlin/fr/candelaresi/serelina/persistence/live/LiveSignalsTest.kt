package fr.candelaresi.serelina.persistence.live

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les avis du temps réel par PostgreSQL (B-107) : envoyés au commit seulement, reçus par l'écoute d'un autre pod. */
class LiveSignalsTest {
    @Test
    fun `un avis s'encode et se relit`() {
        val notice = LiveSignal.Notice(HouseholdId(java.util.UUID.randomUUID()), "event", PersonId.random(), EventId.random(), parentsOnly = true)
        assertEquals(notice, LiveSignal.decode(LiveSignal.encode(notice)))
        val access = LiveSignal.Access(AccountId.random())
        assertEquals(access, LiveSignal.decode(LiveSignal.encode(access)))
        assertNull(LiveSignal.decode("pas du json"))
    }

    @Test
    fun `l'ecoute recoit les avis commites, pas ceux d'une transaction annulee`() {
        Database(TestPostgres.appSettings).use { db ->
            val received = LinkedBlockingQueue<LiveSignal>()
            val listening = CountDownLatch(1)
            val running = java.util.concurrent.atomic.AtomicBoolean(true)
            val listener = thread { LiveListener(db).listen({ running.get() }, { listening.countDown() }) { received.add(it) } }
            try {
                assertTrue(listening.await(10, TimeUnit.SECONDS))
                val household = HouseholdId(java.util.UUID.randomUUID())
                assertTrue(
                    runCatching {
                        db.central {
                            publishLive(LiveSignal.Notice(household, "household"))
                            error("annulée")
                        }
                    }.isFailure,
                )
                val kept = LiveSignal.Notice(household, "event", PersonId.random(), EventId.random())
                db.central { publishLive(kept) }
                assertEquals(kept, received.poll(10, TimeUnit.SECONDS))
                assertNull(received.poll(500, TimeUnit.MILLISECONDS))
            } finally {
                running.set(false)
                listener.join(5_000)
            }
        }
    }
}
