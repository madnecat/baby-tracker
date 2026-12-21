package fr.candelaresi.serelina.persistence.live

import fr.candelaresi.serelina.persistence.Database
import org.postgresql.PGConnection

/**
 * L'écoute des avis du temps réel (`LISTEN serelina_live`, api.md « Temps réel ») : une connexion par pod,
 * à part du pool. Un changement fait sur un pod prévient ainsi les téléphones branchés sur l'autre, sans
 * nouveau service à installer.
 *
 * [listen] bloque son fil : l'app le lance dans un fil à elle, et recommence si la connexion tombe.
 */
class LiveListener(private val database: Database) {
    /**
     * Écoute tant que [keepGoing] est vrai. [onListening] est appelé une fois l'écoute en place (les avis
     * d'avant sont perdus : l'app demande alors aux clients de recharger). Lève une exception si la
     * connexion tombe ; la base est sondée régulièrement pour s'en apercevoir.
     */
    fun listen(keepGoing: () -> Boolean, onListening: () -> Unit, onSignal: (LiveSignal) -> Unit) {
        database.openDedicatedConnection("serelina-live").use { connection ->
            connection.createStatement().use { it.execute("LISTEN ${LiveSignal.CHANNEL}") }
            onListening()
            val pg = connection.unwrap(PGConnection::class.java)
            var lastProbe = System.nanoTime()
            while (keepGoing()) {
                pg.getNotifications(POLL_MILLIS)?.forEach { notice -> LiveSignal.decode(notice.parameter)?.let(onSignal) }
                if (System.nanoTime() - lastProbe > PROBE_NANOS) {
                    // Une connexion coupée sans prévenir (réseau, redémarrage de la base) lève ici.
                    connection.createStatement().use { it.execute("SELECT 1") }
                    lastProbe = System.nanoTime()
                }
            }
        }
    }

    private companion object {
        const val POLL_MILLIS = 1_000
        const val PROBE_NANOS = 30_000_000_000L
    }
}
