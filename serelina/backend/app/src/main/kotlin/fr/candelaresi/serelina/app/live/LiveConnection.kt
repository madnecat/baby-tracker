package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.Role
import kotlinx.coroutines.channels.Channel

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
