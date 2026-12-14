package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import io.ktor.server.application.Application
import io.ktor.server.engine.connector
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

const val API_PORT = 8080
const val HEALTH_PORT = 8081
const val WEB_ORIGIN = "https://serelina.candelaresi.fr"

/** Une heure fixe, fictive : le résultat d'un test ne dépend jamais de l'heure où il tourne. */
val FIXED_CLOCK: Clock = Clock.fixed(Instant.parse("2026-03-29T01:30:00Z"), ZoneOffset.UTC)

fun testDeps(
    readiness: ReadinessCheck = ReadinessCheck { true },
    shutdown: ShutdownState = ShutdownState(),
    mailbox: InMemoryEmailSender = InMemoryEmailSender(),
) = AppDependencies(
    version = "9.9.9-test",
    httpPort = API_PORT,
    healthPort = HEALTH_PORT,
    webOrigin = WEB_ORIGIN,
    readiness = readiness,
    emails = TransactionalEmails(mailbox, WEB_ORIGIN),
    shutdown = shutdown,
    clock = FIXED_CLOCK,
)

/** L'app en mémoire, avec ses vrais plugins et ses deux ports (API et santé). */
fun serelinaTest(
    deps: AppDependencies = testDeps(),
    extra: Application.() -> Unit = {},
    block: suspend ApplicationTestBuilder.() -> Unit,
) = testApplication {
    engine {
        connector { host = "localhost"; port = API_PORT }
        connector { host = "localhost"; port = HEALTH_PORT }
    }
    application {
        serelina(deps)
        extra()
    }
    block()
}

/** Client qui parle au port de l'API. */
fun ApplicationTestBuilder.api(): HttpClient = createClient {
    defaultRequest { url("http://localhost:$API_PORT") }
}

/** Client qui parle au port des sondes. */
fun ApplicationTestBuilder.health(): HttpClient = createClient {
    defaultRequest { url("http://localhost:$HEALTH_PORT") }
}
