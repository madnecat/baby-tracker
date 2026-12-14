package fr.candelaresi.serelina.app

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import fr.candelaresi.serelina.app.config.InvalidOptionsException
import fr.candelaresi.serelina.app.config.OptionsFile
import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.persistence.Database
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.slf4j.LoggerFactory
import kotlin.system.exitProcess

fun main() {
    val options = try {
        OptionsFile.fromEnvironment()
    } catch (e: InvalidOptionsException) {
        AppLog.error(LogEvent.APP_CONFIG_INVALID, null, LogField.REASON to e.message)
        exitProcess(2)
    }
    (LoggerFactory.getLogger("serelina") as Logger).level = Level.toLevel(options.logLevel)

    val database = Database(options.database.toSettings())
    val shutdown = ShutdownState()
    val deps = AppDependencies(
        version = AppVersion.value,
        httpPort = options.httpPort,
        healthPort = options.healthPort,
        webOrigin = options.webOrigin,
        readiness = ReadinessCheck { database.isReachable() },
        shutdown = shutdown,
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
            database.close()
            AppLog.info(LogEvent.APP_STOPPED, LogField.VERSION to AppVersion.value)
        }
    }
    server.start(wait = true)
}
