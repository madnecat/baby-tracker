package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.thawed_take
import fr.candelaresi.serelina.ui.resources.thawed_take_one
import fr.candelaresi.serelina.ui.resources.thawed_text
import fr.candelaresi.serelina.ui.resources.thawed_text_one
import fr.candelaresi.serelina.ui.resources.thawed_undo
import fr.candelaresi.serelina.ui.resources.thawed_undo_hint
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/** « Décongelées » (planche H5.12) : ce qu'il faut sortir. Aucun biberon n'est noté, il le sera quand il sera donné. */
@Composable
internal fun ThawedSheet(bagIds: List<String>, references: List<Int>, session: FreezerSession, close: () -> Unit) {
    val undo = session.undo
    OwnsSending(undo)
    OnDone(undo) { close() }
    val freezer by session.reader.freezer.collectAsStateWithLifecycle()
    // Une poche a pu être remise depuis l'historique, à côté ou sur un autre téléphone : n'annuler que le reste.
    val out = freezer.value?.history.orEmpty().filter { it.id in bagIds && it.status == USED }.map { it.id }
    var read by remember { mutableStateOf(false) }
    if (out.size == bagIds.size) read = true
    val left = if (read) out else bagIds
    LaunchedEffect(left.isEmpty()) { if (left.isEmpty() && !undo.sending) close() }
    val one = references.size == 1
    Text(stringResource(if (one) Res.string.thawed_take_one else Res.string.thawed_take, referencesText(references)), style = Serelina.type.sheetTitle)
    Text(stringResource(if (one) Res.string.thawed_text_one else Res.string.thawed_text), style = Serelina.type.body)
    val tooLate = undo.problem.refusal == ErrorCode.FREEZER_UNDO_UNAVAILABLE
    if (!tooLate) InfoNote(stringResource(Res.string.thawed_undo_hint))
    StockProblemNote(undo.problem)
    PrimaryButton(stringResource(Res.string.action_close), close, Modifier.fillMaxWidth())
    if (!tooLate) SecondaryButton(stringResource(Res.string.thawed_undo), { undo.undo(left) }, Modifier.fillMaxWidth(), busy = undo.sending)
}
