package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.SessionState

/**
 * La session, vue par l'affichage. [me] reste celui du dernier compte pendant qu'un écran s'en va après une
 * déconnexion : sinon il se viderait sous les yeux.
 */
@Stable
internal class KnownSession {
    /** Faux à l'ouverture, et tant que le serveur n'a pas dit qui est connecté. */
    var ready by mutableStateOf(false)
        private set
    var problem by mutableStateOf<ApiProblem?>(null)
        private set
    var me by mutableStateOf<MeResponse?>(null)
        private set

    /** Dans la même passe que [AreaStack.follow] : jamais un écran de compte sans compte, même une image. */
    fun update(session: SessionState, stack: AreaStack) {
        stack.follow(session)
        if (session is SessionState.SignedIn) me = session.me
        problem = (session as? SessionState.Unavailable)?.problem
        ready = session is SessionState.SignedIn || session == SessionState.SignedOut
    }
}

@Composable
internal fun rememberKnownSession(session: AccountSession, stack: AreaStack): KnownSession {
    // Tout de suite, et pas à la première image : une fenêtre recréée ne repasse pas par l'écran d'ouverture.
    val known = remember(session, stack) { KnownSession().apply { update(session.state.value, stack) } }
    LaunchedEffect(known) { session.state.collect { known.update(it, stack) } }
    return known
}
