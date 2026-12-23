package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.log_save
import fr.candelaresi.serelina.ui.resources.log_unreachable
import org.jetbrains.compose.resources.stringResource

// Les morceaux communs aux feuilles de saisie.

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

/** Oublie ce qui est arrivé à la feuille d'avant, à son ouverture. */
@Composable
internal fun StartsFresh(vararg sendings: Sending<*>) = LaunchedEffect(Unit) { sendings.forEach { it.forget() } }

/** Ferme la feuille quand la saisie [id] est enregistrée. Une autre, envoyée par une feuille déjà fermée, ne compte pas. */
@Composable
internal fun ClosesOnSaved(entries: EntryForm, id: String, close: () -> Unit) = OnDone(entries) { if (it.id == id) close() }
