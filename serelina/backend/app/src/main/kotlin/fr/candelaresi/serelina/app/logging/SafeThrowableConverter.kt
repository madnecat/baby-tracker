package fr.candelaresi.serelina.app.logging

import ch.qos.logback.classic.pattern.ThrowableHandlingConverter
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.IThrowableProxy

/**
 * Écrit une exception sans aucun message : seulement les classes et les lignes de code, pour
 * toute la chaîne des causes (logs.md). Un message peut contenir une donnée : PostgreSQL écrit
 * « Key (email)=(…) already exists », une erreur JSON recopie le corps reçu.
 */
class SafeThrowableConverter : ThrowableHandlingConverter() {
    override fun convert(event: ILoggingEvent): String {
        val sb = StringBuilder()
        var proxy: IThrowableProxy? = event.throwableProxy
        var depth = 0
        while (proxy != null && depth < MAX_CAUSES) {
            if (depth > 0) sb.append("Caused by: ")
            sb.append(proxy.className).append('\n')
            proxy.stackTraceElementProxyArray.take(MAX_FRAMES).forEach { frame ->
                val e = frame.stackTraceElement
                sb.append("\tat ").append(e.className).append('.').append(e.methodName)
                    .append(':').append(e.lineNumber).append('\n')
            }
            proxy = proxy.cause
            depth++
        }
        return sb.toString()
    }

    private companion object {
        const val MAX_CAUSES = 10
        const val MAX_FRAMES = 40
    }
}
