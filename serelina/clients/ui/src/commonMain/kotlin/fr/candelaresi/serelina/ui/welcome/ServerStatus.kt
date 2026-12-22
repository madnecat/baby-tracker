package fr.candelaresi.serelina.ui.welcome

import kotlinx.coroutines.CancellationException

/** Ce que l'écran sait du serveur. `sealed` : la liste des cas est fermée, le compilateur vérifie qu'on les traite tous. */
internal sealed interface ServerStatus {
    data object Checking : ServerStatus
    data class Reachable(val version: String) : ServerStatus
    data object Unreachable : ServerStatus
}

/** Demande sa version au serveur. Une panne devient un état à afficher, jamais un plantage. */
internal suspend fun checkServer(loadServerVersion: suspend () -> String): ServerStatus =
    try {
        ServerStatus.Reachable(loadServerVersion())
    } catch (e: CancellationException) {
        // L'écran s'est fermé pendant l'appel (`OperationCanceledException` en .NET) : à laisser passer.
        throw e
    } catch (_: Throwable) {
        // `Throwable` et pas `Exception` : sur le web, une panne de réseau arrive sous forme de `Error`.
        ServerStatus.Unreachable
    }
