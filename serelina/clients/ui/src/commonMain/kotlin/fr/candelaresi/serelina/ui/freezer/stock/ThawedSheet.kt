package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.bag_discard_confirm
import fr.candelaresi.serelina.ui.resources.bag_discard_text
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.thawed_take
import fr.candelaresi.serelina.ui.resources.thawed_take_one
import fr.candelaresi.serelina.ui.resources.thawed_text
import fr.candelaresi.serelina.ui.resources.thawed_text_one
import fr.candelaresi.serelina.ui.resources.thawed_undo
import fr.candelaresi.serelina.ui.resources.thawed_undo_hint
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.units.volumeText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** « Décongelées » (planche H5.12) : ce qu'il faut sortir. Aucun biberon n'est noté, il le sera quand il sera donné. */
@Composable
internal fun ThawedSheet(bagIds: List<String>, references: List<Int>, undo: ThawUndo, close: () -> Unit) {
    OwnsSending(undo)
    OnDone(undo) { close() }
    val one = references.size == 1
    Text(stringResource(if (one) Res.string.thawed_take_one else Res.string.thawed_take, referencesText(references)), style = Serelina.type.sheetTitle)
    Text(stringResource(if (one) Res.string.thawed_text_one else Res.string.thawed_text), style = Serelina.type.body)
    val tooLate = undo.problem.refusal == ErrorCode.FREEZER_UNDO_UNAVAILABLE
    if (!tooLate) InfoNote(stringResource(Res.string.thawed_undo_hint))
    StockProblemNote(undo.problem)
    PrimaryButton(stringResource(Res.string.action_close), close, Modifier.fillMaxWidth())
    if (!tooLate) SecondaryButton(stringResource(Res.string.thawed_undo), { undo.undo(bagIds) }, Modifier.fillMaxWidth(), busy = undo.sending)
}

/** « Jeter la poche n°5 ? » (planche H5.23), en couleur normale : c'est un geste de tous les jours. */
@Composable
internal fun DiscardBagSheet(bagId: String, session: FreezerSession, close: () -> Unit) {
    val answer by session.reader.freezer.collectAsStateWithLifecycle()
    val freezer = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    val form = session.discard
    OwnsSending(form)
    OnDone(form) { close() }
    val found = freezer.bags.find { it.id == bagId }
    val bag = remember { found }
    // Partie pendant que la question était ouverte : elle se ferme, comme après notre propre réponse.
    LaunchedEffect(found == null) { if (bag != null && found == null && !form.sending) close() }
    if (bag == null) return BagGone(close)
    Text(
        stringResource(Res.string.bag_discard_text, volumeText(bag.quantityMl), measureDay(LocalDate.parse(bag.frozenOn), LocalDate.parse(freezer.today))),
        style = Serelina.type.body,
    )
    StockProblemNote(form.problem)
    PrimaryButton(stringResource(Res.string.bag_discard_confirm), { form.discard(bagId) }, Modifier.fillMaxWidth(), busy = form.sending)
    SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
