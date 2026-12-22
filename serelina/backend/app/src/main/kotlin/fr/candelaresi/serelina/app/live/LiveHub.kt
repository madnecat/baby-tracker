package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.live.LiveListener
import fr.candelaresi.serelina.persistence.live.LiveSignal
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Le temps réel d'un pod (B-107 ; api.md « Temps réel ») : les apps branchées sur ce pod, et l'écoute des
 * avis de PostgreSQL, qui viennent de tous les pods (`LISTEN` / `NOTIFY`). Un avis d'un foyer part vers ses
 * apps ; un aidant ne reçoit pas ceux d'une fiche adulte ni des écrans de parent.
 *
 * L'écoute tourne dans un fil à elle, et recommence si la connexion à la base tombe. Les avis perdus pendant
 * la coupure ne peuvent pas être rejoués : toutes les apps sont alors débranchées, et rechargent en se reconnectant.
 */
class LiveHub(private val listener: LiveListener) {
    private val connections = ConcurrentHashMap<HouseholdId, MutableSet<LiveConnection>>()
    private val running = AtomicBoolean(false)
    private val listening = AtomicBoolean(false)
    private var worker: Thread? = null

    /** L'écoute de PostgreSQL est en place : sinon, une app branchée manquerait des avis sans le savoir. */
    val isListening: Boolean get() = listening.get()

    /** Branche l'app. Faux si le compte a déjà toutes ses connexions : compter et ajouter se font ensemble. */
    @Synchronized
    fun register(connection: LiveConnection): Boolean {
        if (isFull(connection.accountId)) return false
        // L'ajout dans l'opération atomique : un ensemble vidé et retiré en même temps ne la perd pas.
        connections.compute(connection.householdId) { _, set -> (set ?: ConcurrentHashMap.newKeySet()).apply { add(connection) } }
        return true
    }

    /**
     * Ce compte a déjà [MAX_PER_ACCOUNT] connexions sur ce pod (B-114) : une app en boucle, ou un jeton volé, ne
     * remplit pas la mémoire. Large pour un usage normal (une par app ouverte, une par onglet du web). Par compte et
     * non par session : se reconnecter ne donne pas de place en plus.
     */
    fun isFull(accountId: AccountId): Boolean = all().count { it.accountId == accountId } >= MAX_PER_ACCOUNT

    fun unregister(connection: LiveConnection) {
        connections.computeIfPresent(connection.householdId) { _, set -> set.apply { remove(connection) }.ifEmpty { null } }
    }

    /** Un avis reçu de PostgreSQL. N'attend jamais : appelé par le fil de l'écoute. */
    fun dispatch(signal: LiveSignal) {
        when (signal) {
            is LiveSignal.Notice -> {
                val message = LiveMessage.Notice(LiveNotice(signal.kind, signal.personId?.toString(), signal.eventId?.toString()))
                connections[signal.householdId]?.forEach { connection ->
                    if (!signal.parentsOnly || connection.role.managesHousehold) connection.offer(message)
                }
            }
            is LiveSignal.Access -> all().filter { it.accountId == signal.accountId }.forEach { it.offer(LiveMessage.Recheck) }
        }
    }

    /** Débranche toutes les apps de ce pod (elles se reconnectent et rechargent). */
    private fun disconnectAll() = all().forEach { it.queue.close() }

    private fun all(): List<LiveConnection> = connections.values.flatten()

    /** Démarre l'écoute de PostgreSQL. */
    fun start() {
        if (!running.compareAndSet(false, true)) return
        worker = thread(name = "serelina-live", isDaemon = true) { listenLoop() }
    }

    fun stop() {
        running.set(false)
        worker?.join(STOP_WAIT_MILLIS)
        disconnectAll()
    }

    private fun listenLoop() {
        var delay = RETRY_FIRST_MILLIS
        var first = true
        while (running.get()) {
            try {
                listener.listen({ running.get() }, onListening = {
                    listening.set(true)
                    if (!first) disconnectAll()
                    first = false
                    delay = RETRY_FIRST_MILLIS
                }, onSignal = ::dispatch)
            } catch (e: Exception) {
                listening.set(false)
                disconnectAll()
                if (!running.get()) break
                AppLog.error(LogEvent.LIVE_LISTENER_FAILED, e)
                Thread.sleep(delay)
                delay = (delay * 2).coerceAtMost(RETRY_MAX_MILLIS)
            }
        }
    }

    companion object {
        const val MAX_PER_ACCOUNT = 20
        private const val RETRY_FIRST_MILLIS = 1_000L
        private const val RETRY_MAX_MILLIS = 30_000L
        private const val STOP_WAIT_MILLIS = 3_000L
    }
}
