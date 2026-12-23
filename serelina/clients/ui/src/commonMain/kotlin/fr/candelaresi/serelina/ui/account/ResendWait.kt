package fr.candelaresi.serelina.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_check
import fr.candelaresi.serelina.ui.resources.resend_wait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Le serveur n'envoie qu'un e-mail par minute à une même adresse. */
internal const val RESEND_WAIT_SECONDS = 60

/**
 * L'attente avant de pouvoir renvoyer un e-mail. Tenue par un `ViewModel` ([scope] est le sien), pour que le décompte
 * ne reparte pas quand la fenêtre est recréée.
 */
internal class ResendWait(private val scope: CoroutineScope) {
    var seconds by mutableIntStateOf(0)
        private set
    private var countdown: Job? = null

    fun start() {
        countdown?.cancel()
        seconds = RESEND_WAIT_SECONDS
        countdown = scope.launch {
            while (seconds > 0) {
                delay(1_000)
                seconds--
            }
        }
    }
}

/** « Renvoyer l'e-mail · dans 42 s » : inactif tant que [wait] court. */
@Composable
internal fun ResendButton(text: String, wait: ResendWait, onClick: () -> Unit) {
    val waiting = wait.seconds > 0
    SecondaryButton(
        if (waiting) stringResource(Res.string.resend_wait, text, wait.seconds) else text,
        onClick,
        Modifier.fillMaxWidth(),
        enabled = !waiting,
    )
}

/** La courte confirmation d'un renvoi, le temps de l'attente suivante. */
@Composable
internal fun ResentNote(visible: Boolean, text: String) = AnimatedVisibility(visible) {
    InfoNote(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_circle_check)
}
