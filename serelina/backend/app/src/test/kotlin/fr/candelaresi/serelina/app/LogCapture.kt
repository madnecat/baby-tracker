package fr.candelaresi.serelina.app

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.OutputStreamAppender
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory

/**
 * Capture les lignes du logger « serelina » et les écrit avec l'encodeur JSON de la prod
 * (logback.xml), pour vérifier ce qui sortirait vraiment.
 */
class LogCapture : AutoCloseable {
    private val context = LoggerFactory.getILoggerFactory() as LoggerContext
    private val logger: Logger = context.getLogger("serelina")
    private val appender = ListAppender<ILoggingEvent>().apply {
        this.context = this@LogCapture.context
        start()
    }

    init {
        logger.addAppender(appender)
    }

    @Suppress("UNCHECKED_CAST")
    private val encoder = (context.getLogger(Logger.ROOT_LOGGER_NAME).getAppender("JSON") as OutputStreamAppender<ILoggingEvent>).encoder

    /** Les lignes JSON, telles qu'elles sortiraient sur la sortie standard. */
    fun lines(): List<String> = appender.list.toList().map { String(encoder.encode(it), Charsets.UTF_8).trim() }

    override fun close() {
        logger.detachAppender(appender)
    }
}
