package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.request.get
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthTest {
    @Test
    fun `live repond tant que le processus tourne, meme si la base est tombee`() =
        serelinaTest(testDeps(readiness = { false })) {
            assertEquals(200, health().get("/health/live").status.value)
        }

    @Test
    fun `ready repond 200 quand la vraie base repond`() {
        Database(TestPostgres.appSettings).use { db ->
            serelinaTest(testDeps(readiness = { db.isReady() })) {
                assertEquals(200, health().get("/health/ready").status.value)
            }
        }
    }

    @Test
    fun `ready repond 503 quand la base repond mais n'a pas joue les migrations`() {
        // Un pod plus récent que la base ne reçoit pas de trafic (base-de-donnees.md, « Migrations », règle 4).
        val empty = TestPostgres.asApp(TestPostgres.freshDatabase("schema_en_retard"))
        Database(empty).use { db ->
            serelinaTest(testDeps(readiness = { db.isReady() })) {
                assertEquals(503, health().get("/health/ready").status.value)
            }
        }
    }

    @Test
    fun `ready repond 503 quand la base ne repond pas`() =
        serelinaTest(testDeps(readiness = { false })) {
            assertEquals(503, health().get("/health/ready").status.value)
        }

    @Test
    fun `ready repond 503 des que l'arret commence`() {
        val shutdown = ShutdownState()
        serelinaTest(testDeps(readiness = ReadinessCheck { true }, shutdown = shutdown)) {
            assertEquals(200, health().get("/health/ready").status.value)
            shutdown.markStopping()
            assertEquals(503, health().get("/health/ready").status.value)
        }
    }

    @Test
    fun `les sondes ne sont pas sur le port de l'API, et l'API pas sur celui des sondes`() = serelinaTest {
        assertEquals(404, api().get("/health/live").status.value)
        assertEquals(404, api().get("/health/ready").status.value)
        assertEquals(404, health().get("/v1/version").status.value)
    }
}
