package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.auth.PasswordHasher
import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestPostgres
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

/** Une clé fictive des compteurs de tentatives, propre aux tests. */
val TEST_ATTEMPTS_KEY: ByteArray = "cle-des-tentatives-fictive-pour-les-tests".toByteArray()

/** La base des tests (compte applicatif), ouverte une fois pour toute la JVM de test. */
val TEST_DATABASE: Database by lazy { Database(TestPostgres.appSettings) }

/** Argon2id allégé : les tests restent rapides. Les réglages de la prod sont testés à part (PasswordHasherTest). */
val TEST_HASHER = PasswordHasher(memoryKib = 64, iterations = 1, parallelism = 1)

fun testDeps(
    readiness: ReadinessCheck = ReadinessCheck { true },
    shutdown: ShutdownState = ShutdownState(),
    mailbox: InMemoryEmailSender = InMemoryEmailSender(),
    clock: Clock = FIXED_CLOCK,
    trustedProxies: List<String> = emptyList(),
    httpPort: Int = API_PORT,
    apiDocs: Boolean = true,
) = AppDependencies(
    version = "9.9.9-test",
    httpPort = httpPort,
    healthPort = HEALTH_PORT,
    webOrigin = WEB_ORIGIN,
    readiness = readiness,
    emails = TransactionalEmails(mailbox, WEB_ORIGIN),
    database = TEST_DATABASE,
    attemptsKey = TEST_ATTEMPTS_KEY,
    trustedProxies = trustedProxies,
    apiDocs = apiDocs,
    passwordHasher = TEST_HASHER,
    shutdown = shutdown,
    clock = clock,
)

/** L'app en mémoire, avec ses vrais plugins et ses deux ports (API et santé). */
fun serelinaTest(
    deps: AppDependencies = testDeps(),
    extra: Application.() -> Unit = {},
    block: suspend ApplicationTestBuilder.() -> Unit,
) = testApplication {
    engine {
        connector { host = "localhost"; port = deps.httpPort }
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
