package fr.candelaresi.serelina.app

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import fr.candelaresi.serelina.app.config.InvalidOptionsException
import fr.candelaresi.serelina.app.config.Options
import fr.candelaresi.serelina.app.config.OptionsFile
import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.mail.SmtpEmailSender
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Migrations
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import java.time.Clock
import kotlin.system.exitProcess

/**
 * Point d'entrée. Sans argument : l'API. Avec `migrate` : joue les migrations puis s'arrête
 * (le Job de migration de k3s, ou le service `migrate` de docker compose), avec un fichier
 * d'options dont le compte est le propriétaire `serelina_owner` (base-de-donnees.md, « Migrations »).
 */
fun main(args: Array<String>) {
    when (args.toList()) {
        emptyList<String>() -> runApi()
        listOf("migrate") -> exitProcess(runMigrations())
        else -> {
            AppLog.error(LogEvent.APP_CONFIG_INVALID, null, LogField.REASON to "unknown command: expected no argument or 'migrate'")
            exitProcess(2)
        }
    }
}

private fun readOptions(): Options = try {
    OptionsFile.fromEnvironment()
} catch (e: InvalidOptionsException) {
    AppLog.error(LogEvent.APP_CONFIG_INVALID, null, LogField.REASON to e.message)
    exitProcess(2)
}

/** Joue les migrations qui manquent. Code de sortie 0 si tout est joué, 1 sinon (le déploiement s'arrête). */
private fun runMigrations(): Int {
    val options = readOptions()
    val started = System.nanoTime()
    AppLog.info(LogEvent.DB_MIGRATION_STARTED, LogField.VERSION to AppVersion.value)
    return try {
        val result = Migrations.migrate(options.database.toSettings())
        AppLog.info(
            LogEvent.DB_MIGRATION_SUCCEEDED,
            LogField.VERSION to AppVersion.value,
            LogField.SCHEMA_FROM to result.fromVersion,
            LogField.SCHEMA_TO to result.toVersion,
            LogField.MIGRATIONS_APPLIED to result.applied,
            LogField.DURATION_MS to (System.nanoTime() - started) / 1_000_000,
        )
        0
    } catch (e: Exception) {
        AppLog.error(LogEvent.DB_MIGRATION_FAILED, e, LogField.VERSION to AppVersion.value)
        1
    }
}

private fun runApi() {
    val options = readOptions()
    val mailOptions = options.mail ?: run {
        AppLog.error(LogEvent.APP_CONFIG_INVALID, null, LogField.REASON to "mail is missing: the API needs an SMTP server")
        exitProcess(2)
    }
    val attemptsKey = options.attemptsKeyBytes().takeIf { it.size >= 32 } ?: run {
        AppLog.error(LogEvent.APP_CONFIG_INVALID, null, LogField.REASON to "attemptsKey is missing: the API needs it to count login attempts")
        exitProcess(2)
    }
    (LoggerFactory.getLogger("serelina") as Logger).level = Level.toLevel(options.logLevel)

    val database = Database(options.database.toSettings())
    val shutdown = ShutdownState()
    val clock = Clock.systemUTC()
    val emails = TransactionalEmails(SmtpEmailSender(mailOptions, clock), options.webOrigin)
    val deps = AppDependencies(
        version = AppVersion.value,
        httpPort = options.httpPort,
        healthPort = options.healthPort,
        webOrigin = options.webOrigin,
        // Prêt : la base répond et a joué toutes les migrations que cette version connaît.
        readiness = ReadinessCheck { database.isReady() },
        emails = emails,
        database = database,
        attemptsKey = attemptsKey,
        trustedProxies = options.trustedProxies,
        apiDocs = options.apiDocs,
        shutdown = shutdown,
        clock = clock,
    )

    val server = embeddedServer(
        Netty,
        configure = {
            connector { port = options.httpPort }
            connector { port = options.healthPort }
            // Arrêt propre sur SIGTERM : on finit les requêtes en cours (logs.md, k3s).
            shutdownGracePeriod = 5_000
            shutdownTimeout = 20_000
        },
    ) {
        serelina(deps)
        monitor.subscribe(io.ktor.server.application.ApplicationStarted) {
            AppLog.info(LogEvent.APP_STARTED, LogField.VERSION to AppVersion.value, LogField.HTTP_PORT to options.httpPort, LogField.HEALTH_PORT to options.healthPort)
        }
        monitor.subscribe(io.ktor.server.application.ApplicationStopPreparing) {
            if (shutdown.markStopping()) AppLog.info(LogEvent.APP_STOPPING, LogField.VERSION to AppVersion.value)
        }
        monitor.subscribe(io.ktor.server.application.ApplicationStopped) {
            // Les e-mails en cours ont 5 s pour partir ; les autres sont loggés et abandonnés.
            runBlocking { emails.close() }
            database.close()
            AppLog.info(LogEvent.APP_STOPPED, LogField.VERSION to AppVersion.value)
        }
    }
    server.start(wait = true)
}
