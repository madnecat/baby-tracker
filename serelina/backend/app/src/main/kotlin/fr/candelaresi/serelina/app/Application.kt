package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.auth.AccountService
import fr.candelaresi.serelina.app.auth.AttemptKeys
import fr.candelaresi.serelina.app.auth.AttemptLimiter
import fr.candelaresi.serelina.app.auth.ClientAddress
import fr.candelaresi.serelina.app.auth.PasswordHasher
import fr.candelaresi.serelina.app.auth.authRoutes
import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.app.health.healthRoutes
import fr.candelaresi.serelina.app.http.apiDocs
import fr.candelaresi.serelina.app.http.installErrorHandling
import fr.candelaresi.serelina.app.http.installRequestLogging
import fr.candelaresi.serelina.app.http.installRequestProtection
import fr.candelaresi.serelina.app.http.versionRoutes
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.persistence.Database
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.localPort
import io.ktor.server.routing.routing
import java.time.Clock
import java.util.UUID

/** Ce dont l'app a besoin, fourni de l'extérieur : en prod par main(), dans les tests par le test. */
class AppDependencies(
    val version: String,
    val httpPort: Int,
    val healthPort: Int,
    val webOrigin: String,
    val readiness: ReadinessCheck,
    /** Les e-mails de confirmation et de mot de passe oublié (B-115), utilisés par B-103 et B-104. */
    val emails: TransactionalEmails,
    /** La base, avec le compte applicatif (B-102). */
    val database: Database,
    /** La clé secrète des compteurs de tentatives (`attemptsKey` des options, B-103). */
    val attemptsKey: ByteArray,
    /** Les relais dont on croit `CF-Connecting-IP` (`trustedProxies` des options). */
    val trustedProxies: List<String> = emptyList(),
    /** Argon2id ; les tests le règlent plus léger. */
    val passwordHasher: PasswordHasher = PasswordHasher(),
    val shutdown: ShutdownState = ShutdownState(),
    val clock: Clock = Clock.systemUTC(),
)

/** Le module Ktor de Serelina : plugins puis routes. */
fun Application.serelina(deps: AppDependencies) {
    install(CallId) {
        // Toujours tiré au hasard : un X-Request-Id envoyé par le client est ignoré (logs.md).
        generate { UUID.randomUUID().toString() }
        replyToHeader(ApiHeaders.REQUEST_ID)
    }
    installRequestLogging(deps.version)
    installErrorHandling()
    installRequestProtection(deps.webOrigin)
    install(ContentNegotiation) {
        json(ApiJson)
    }

    val accounts = AccountService(
        database = deps.database,
        emails = deps.emails,
        hasher = deps.passwordHasher,
        limiter = AttemptLimiter(deps.database, AttemptKeys(deps.attemptsKey), deps.clock),
        clock = deps.clock,
    )

    routing {
        healthRoutes(deps.healthPort, deps.readiness, deps.shutdown)
        localPort(deps.httpPort) {
            versionRoutes(deps.version, deps.clock)
            authRoutes(accounts, ClientAddress(deps.trustedProxies))
            apiDocs(deps.version)
        }
    }
}
