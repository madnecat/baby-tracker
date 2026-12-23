package fr.candelaresi.serelina.ui.api

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Exécute [action] ; une panne passe par [onFailure]. Seule notre propre annulation (écran fermé) remonte. */
internal suspend fun <T> catchingFailures(action: suspend () -> T, onFailure: (Throwable) -> T): T = try {
    action()
} catch (e: CancellationException) {
    // L'équivalent d'`OperationCanceledException` en .NET. Mais Ktor annule aussi l'appel quand le réseau tombe :
    // alors, nous ne sommes pas annulés, et c'est une panne.
    currentCoroutineContext().ensureActive()
    onFailure(e)
} catch (e: Throwable) {
    // `Throwable` et pas `Exception` : sur le web, une panne de réseau arrive sous forme de `Error`.
    onFailure(e)
}
