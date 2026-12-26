package fr.candelaresi.serelina.ui.flow

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.log_save
import fr.candelaresi.serelina.ui.resources.log_unreachable
import fr.candelaresi.serelina.ui.resources.not_saved_again
import fr.candelaresi.serelina.ui.resources.not_saved_refused
import fr.candelaresi.serelina.ui.resources.not_saved_unsure
import fr.candelaresi.serelina.ui.theme.Serelina
import kotlin.uuid.Uuid
import org.jetbrains.compose.resources.stringResource

// Les morceaux communs aux feuilles qui envoient quelque chose.

/** Le bouton du bas, et au-dessus ce qui a empêché le dernier envoi. */
@Composable
internal fun SaveButton(sending: Sending<*>, onClick: () -> Unit, enabled: Boolean = true, text: String = stringResource(Res.string.log_save)) {
    NotSavedNote(sending.problem)
    PrimaryButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled, busy = sending.sending)
}

/** Pourquoi la saisie n'est pas partie. Elle reste à l'écran : « Enregistrer » la renvoie, sans jamais la doubler. */
@Composable
internal fun NotSavedNote(problem: ApiProblem?) = Appearing(problem) { shown ->
    InfoNote(
        if (shown == ApiProblem.Unreachable) stringResource(Res.string.log_unreachable) else problemText(shown),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        icon = Res.drawable.ic_circle_alert,
    )
}

/**
 * Cette feuille suit les envois de [sendings] : elle ne montre que les siens. Fermée avant la réponse, un échec se dit
 * ailleurs ([FormModel.unseen]).
 */
@Composable
internal fun OwnsSending(vararg sendings: Sending<*>) {
    val sheet = rememberSaveable { Uuid.random().toString() }
    DisposableEffect(Unit) {
        sendings.forEach { it.opened(sheet) }
        onDispose { sendings.forEach { it.closed(sheet) } }
    }
}

/** Un envoi a échoué après la fermeture de sa feuille : dire lequel, [form], et proposer de recommencer. [unsure] : il a pu passer. */
@Composable
internal fun NotSavedSheet(form: String, unsure: Boolean, onAgain: () -> Unit, close: () -> Unit) {
    Text(stringResource(if (unsure) Res.string.not_saved_unsure else Res.string.not_saved_refused, form), style = Serelina.type.body)
    PrimaryButton(stringResource(Res.string.not_saved_again), onAgain, Modifier.fillMaxWidth())
    TextAction(stringResource(Res.string.action_close), close, Modifier.fillMaxWidth())
}

/** La dernière valeur connue de [key] : ce qui vient de disparaître reste affiché le temps d'en sortir. */
@Composable
internal fun <T : Any> rememberLast(key: Any, value: T?): T? {
    val last = remember(key) { mutableStateOf(value) }
    if (value != null) last.value = value
    return last.value
}
