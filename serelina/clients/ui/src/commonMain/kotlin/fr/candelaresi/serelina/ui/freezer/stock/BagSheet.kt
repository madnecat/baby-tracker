package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.VolumeStepper
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.rememberLast
import fr.candelaresi.serelina.ui.freezer.BagDraft
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.bag_discard
import fr.candelaresi.serelina.ui.resources.bag_expired
import fr.candelaresi.serelina.ui.resources.bag_gone
import fr.candelaresi.serelina.ui.resources.bag_quantity
import fr.candelaresi.serelina.ui.resources.bag_take_next
import fr.candelaresi.serelina.ui.resources.bag_taken
import fr.candelaresi.serelina.ui.resources.bag_thaw
import fr.candelaresi.serelina.ui.resources.bag_until_day
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.log_save
import fr.candelaresi.serelina.ui.resources.stock_frozen_on
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.dayText
import fr.candelaresi.serelina.ui.units.volumeText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Une poche (planche H5.10) : la décongeler, la corriger, la jeter. Un aidant ne fait que la décongeler (planche H5.22). */
@Composable
internal fun BagSheet(bagId: String, session: FreezerSession, canManage: Boolean, onThawed: (List<FreezerBagResponse>) -> Unit, onDiscard: () -> Unit, close: () -> Unit) {
    val answer by session.reader.freezer.collectAsStateWithLifecycle()
    val freezer = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    OwnsSending(session.thawing, session.changes)
    var finished by remember { mutableStateOf(false) }
    OnDone(session.thawing) {
        finished = true
        onThawed(it)
    }
    OnDone(session.changes) {
        finished = true
        close()
    }
    val found = freezer.bags.find { it.id == bagId }
    // Celle qu'on vient de sortir reste à l'écran, le temps que la feuille laisse la place à la suite.
    val bag = rememberLast(bagId, found)
    val ours = finished || session.thawing.sending || session.thawing.done != null
    if (bag == null || found == null && !ours) return BagGone(close)
    if (canManage) BagEditor(bag, freezer, session, onDiscard, close) else {
        Text(bagSummary(bag, freezer), style = Serelina.type.body)
        bag.notes?.let { InfoNote(it, icon = Res.drawable.ic_info) }
        StockProblemNote(session.thawing.problem)
        PrimaryButton(stringResource(Res.string.bag_thaw), { session.thawing.thaw(listOf(bag.id), Panel.Bag(bag.id)) }, Modifier.fillMaxWidth(), busy = session.thawing.sending)
    }
}

/** « 120 ml · congelée le 6 août · à donner jusqu'au 6 déc. » */
@Composable
private fun bagSummary(bag: FreezerBagResponse, freezer: FreezerResponse): String {
    val today = LocalDate.parse(freezer.today)
    return listOf(
        volumeText(bag.quantityMl),
        stringResource(Res.string.stock_frozen_on, dayText(LocalDate.parse(bag.frozenOn), today)),
        stringResource(Res.string.bag_until_day, dayText(bag.expiry, today)),
    ).joinToString(SEPARATOR)
}

/** Décongelée ou jetée sur un autre téléphone. */
@Composable
internal fun BagGone(close: () -> Unit) {
    Text(stringResource(Res.string.bag_gone), style = Serelina.type.body)
    PrimaryButton(stringResource(Res.string.action_close), close, Modifier.fillMaxWidth())
}

@Composable
private fun BagEditor(bag: FreezerBagResponse, freezer: FreezerResponse, session: FreezerSession, onDiscard: () -> Unit, close: () -> Unit) {
    val today = LocalDate.parse(freezer.today)
    val form = session.changes
    // La poche à l'ouverture : ce que l'autre parent change entre-temps ne passe pas pour un changement d'ici.
    val before by rememberSerializable(stateSerializer = FreezerBagResponse.serializer()) { mutableStateOf(bag) }
    var draft by rememberSerializable(stateSerializer = BagDraft.serializer()) { mutableStateOf(BagDraft.of(bag)) }
    val note = rememberTextFieldState(bag.notes.orEmpty())
    var typed by remember { mutableStateOf(true) }
    val request = draft.toChanges(before, note.text.toString())
    val changed = request != UpdateFreezerBagRequest()
    val expired = draft.expired(today)
    val thaw = stringResource(Res.string.bag_thaw)
    val onThaw = { session.thawing.thaw(listOf(bag.id), Panel.Bag(bag.id)) }
    // Un seul bouton plein : « Enregistrer » dès qu'un champ change.
    if (changed) SecondaryButton(thaw, onThaw, Modifier.fillMaxWidth(), busy = session.thawing.sending)
    else PrimaryButton(thaw, onThaw, Modifier.fillMaxWidth(), busy = session.thawing.sending)
    StockProblemNote(session.thawing.problem)
    val quantity = stringResource(Res.string.bag_quantity)
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        GroupName(quantity)
        VolumeStepper(draft.quantityMl, BagDraft.Quantities, quantity, { typed = it }) { draft = draft.copy(quantityMl = it) }
    }
    BagRows(draft, before.reference, freezer.nextReference, today, note, { typed = it }) { draft = it }
    if (form.problem.refusal == ErrorCode.FREEZER_REFERENCE_TAKEN) ReferenceTaken(form.reference, draft.reference ?: before.reference, freezer.nextReference) { draft = draft.copy(reference = it) }
    else StockProblemNote(form.problem)
    if (expired) InfoNote(stringResource(Res.string.bag_expired), icon = Res.drawable.ic_circle_alert)
    val save = stringResource(Res.string.log_save)
    if (changed) PrimaryButton(save, { form.save(bag.id, request) }, Modifier.fillMaxWidth(), enabled = !expired && typed, busy = form.sending)
    else SecondaryButton(save, close, Modifier.fillMaxWidth())
    TextAction(stringResource(Res.string.bag_discard), onDiscard, Modifier.fillMaxWidth())
}

/** « Le n°4 est déjà pris… Prendre le 13 » (planche H5.24). Disparaît quand on en choisit un autre que [refused]. */
@Composable
private fun ReferenceTaken(refused: Int?, chosen: Int, next: Int, onTake: (Int) -> Unit) {
    if (refused == null || chosen != refused) return
    InfoNote(stringResource(Res.string.bag_taken, refused, next), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_circle_alert)
    SecondaryButton(stringResource(Res.string.bag_take_next, next), { onTake(next) }, Modifier.fillMaxWidth())
}
