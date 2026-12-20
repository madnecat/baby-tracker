package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.live.LiveListener
import fr.candelaresi.serelina.persistence.live.LiveSignal
import kotlinx.coroutines.channels.Channel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Ce que la connexion WebSocket a à faire : envoyer un avis, ou revérifier ses droits. */
sealed interface LiveMessage {
    data class Notice(val notice: LiveNotice) : LiveMessage

    data object Recheck : LiveMessage
}

/**
 * Une app branchée au temps réel : son foyer, son compte, sa session et son rôle à l'ouverture. Les avis
 * attendent dans une petite file ; une app trop lente pour la vider est débranchée (elle se reconnecte et
 * recharge son écran, comme après une coupure).
 */
class LiveConnection(
    val householdId: HouseholdId,
    val accountId: AccountId,
    val tokenHash: String,
    val role: Role,
) {
    val queue = Channel<LiveMessage>(QUEUE_SIZE)

    /** Ajoute [message] à la file ; si elle est pleine, la ferme (l'app sera débranchée). */
    fun offer(message: LiveMessage) {
        if (!queue.trySend(message).isSuccess) queue.close()
    }

    override fun toString(): String = "LiveConnection(accountId=$accountId)"

    private companion object {
        const val QUEUE_SIZE = 64
    }
}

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
    private var worker: Thread? = null

    fun register(connection: LiveConnection) {
        connections.computeIfAbsent(connection.householdId) { ConcurrentHashMap.newKeySet() }.add(connection)
    }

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
                    if (!first) disconnectAll()
                    first = false
                    delay = RETRY_FIRST_MILLIS
                }, onSignal = ::dispatch)
            } catch (e: Exception) {
                if (!running.get()) break
                AppLog.error(LogEvent.LIVE_LISTENER_FAILED, e)
                Thread.sleep(delay)
                delay = (delay * 2).coerceAtMost(RETRY_MAX_MILLIS)
            }
        }
    }

    private companion object {
        const val RETRY_FIRST_MILLIS = 1_000L
        const val RETRY_MAX_MILLIS = 30_000L
        const val STOP_WAIT_MILLIS = 3_000L
    }
}
