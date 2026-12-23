package fr.candelaresi.serelina.ui.loading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.Waiting
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.stale_other
import fr.candelaresi.serelina.ui.resources.stale_unreachable
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

// Les états d'un écran qui se charge, communs à tous les onglets : rien encore, une réponse plus à jour, un refus.

/** Rien à montrer encore : le rond d'attente s'il tarde, ou l'échec et « Réessayer ». */
@Composable
internal fun NothingYet(problem: ApiProblem?, onRetry: () -> Unit) {
    if (problem == null) return Box(Modifier.fillMaxWidth().padding(top = Space.xxxl), Alignment.Center) { Waiting(busy = true) { Spacer(Modifier.size(20.dp)) } }
    Card(Modifier.fillMaxWidth()) {
        CardHint(problemText(problem))
        SecondaryButton(stringResource(Res.string.flow_retry), onRetry, size = ButtonSize.Card)
    }
}

/** « Pas de connexion · à jour à 14:05 » : l'écran est encore là, mais plus frais. [receivedAt] : l'heure de la dernière réponse. */
@Composable
internal fun StaleNote(receivedAt: Instant, problem: ApiProblem?, onRetry: () -> Unit) = Appearing(problem) {
    val text = if (it is ApiProblem.Unreachable) Res.string.stale_unreachable else Res.string.stale_other
    NoteWithRetry(onRetry) { modifier ->
        Text(stringResource(text, listTime(receivedAt)), modifier, color = Serelina.colors.text2, style = Serelina.type.label)
    }
}

/** Un bouton n'a rien pu changer : on le dit, sans rien effacer. Avec [onRetry], la note propose de recommencer. */
@Composable
internal fun RefusedNote(problem: ApiProblem?, onRetry: (() -> Unit)? = null) = Appearing(problem) { shown ->
    val note: @Composable (Modifier) -> Unit = {
        InfoNote(problemText(shown), it.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_circle_alert)
    }
    if (onRetry == null) note(Modifier) else NoteWithRetry(onRetry, note)
}

@Composable
private fun NoteWithRetry(onRetry: () -> Unit, note: @Composable (Modifier) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s), Alignment.CenterVertically) {
        note(Modifier.weight(1f))
        TextAction(stringResource(Res.string.flow_retry), onRetry)
    }
