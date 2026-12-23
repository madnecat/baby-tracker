package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SessionState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Le temps réel : garde une connexion ouverte sur le foyer du compte, et diffuse ses avis aux écrans.
 *
 * Un avis dit seulement que quelque chose a changé ; l'écran recharge (`LiveResource`).
 */
internal class LiveUpdates(private val session: AccountSession, private val socket: LiveSocket) {
    private val received = MutableSharedFlow<LiveNotice>()
    val notices: Flow<LiveNotice> = received.asSharedFlow()

    /** Tourne tant que l'app est au premier plan : demande qui est connecté, puis suit son foyer. Ne finit que si on l'annule. */
    suspend fun run(): Unit = coroutineScope {
        launch {
            notices.filter { it.kind == LiveKind.HOUSEHOLD }.conflate().collect { session.refresh() }
        }
        session.refresh()
        // `collectLatest` abandonne le travail en cours dès que la valeur change : autre foyer, déconnexion.
        session.state.map(::taskFor).distinctUntilChanged().collectLatest { task ->
            when (task) {
                is Task.Follow -> follow(task)
                Task.FindSession -> findSession()
                Task.Nothing -> Unit
            }
        }
    }

    private suspend fun follow(task: Task.Follow) {
        var failures = 0
        while (currentTask() == task) {
            socket.listen(task.householdId) { notice ->
                if (notice.kind == LiveKind.READY) failures = 0
                received.emit(notice)
            }
            delay(retryDelay(failures++))
            // La connexion a pu être fermée parce que les droits ont changé (déconnexion, membre retiré) : la réponse
            // change alors l'état de la session, et la boucle s'arrête.
            session.refresh()
        }
    }

    private suspend fun findSession() {
        var failures = 0
        while (currentTask() == Task.FindSession) {
            delay(retryDelay(failures++))
            session.refresh()
        }
    }

    private fun currentTask() = taskFor(session.state.value)

    private sealed interface Task {
        data class Follow(val householdId: String) : Task
        data object FindSession : Task
        data object Nothing : Task
    }

    private fun taskFor(state: SessionState): Task = when (state) {
        is SessionState.SignedIn -> state.me.household?.let { Task.Follow(it.id) } ?: Task.Nothing
        is SessionState.Unavailable -> Task.FindSession
        SessionState.Starting, SessionState.SignedOut -> Task.Nothing
    }
}
