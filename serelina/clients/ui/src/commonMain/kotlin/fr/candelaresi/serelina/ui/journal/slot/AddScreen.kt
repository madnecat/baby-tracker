package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.log.rememberEntryId
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.journal_add
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.slot_add
import fr.candelaresi.serelina.ui.resources.slot_only_lasting
import fr.candelaresi.serelina.ui.resources.slot_side
import fr.candelaresi.serelina.ui.resources.slot_type
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.durationText
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.jetbrains.compose.resources.stringResource

/** Ajouter une saisie oubliée (planches H3.7 et H2.12). */
@Composable
internal fun AddScreen(screen: Screen.JournalAdd, navigator: Navigator, session: JournalSession, place: JournalPlace) {
    val now = currentMinute()
    var slot by rememberSerializable(stateSerializer = Slot.serializer()) { mutableStateOf(screen.slot) }
    // Un par type : le serveur ne change pas celui d'une saisie.
    val id = key(slot.kind) { rememberEntryId() }
    var side by rememberSaveable { mutableStateOf<Side?>(null) }
    val (others, loading) = session.neighbours(slot, now)
    val back = { navigator.back(screen) }
    // Une autre personne est affichée : ce créneau ne la concerne pas.
    val other = session.person.id != screen.personId
    LaunchedEffect(other) { if (other) back() }
    OwnsSending(session.changes)
    OnDone(session.changes) { if (it == id) back() }

    SlotLayout(
        stringResource(Res.string.journal_add),
        back,
        lane = { ZoomedLane(stringResource(slot.kind.label), slot, others, now, adding = true) { slot = it } },
    ) {
        Text(durationText(slot.shownEnd(now) - slot.start), style = Serelina.type.sheetTitle)
        SlotTimes(slot, place.dateOr(LocalHouseholdClock.current.local(now).date), now) { slot = it }
        GroupName(stringResource(Res.string.slot_type))
        SingleChoiceChips(session.addable.map { stringResource(it.label) }, session.addable.indexOf(slot.kind), { slot = slot.copy(kind = session.addable[it]) })
        if (slot.kind == EventKind.Breastfeeding) {
            GroupName(stringResource(Res.string.slot_side))
            SingleChoiceChips(Side.entries.map { stringResource(it.tile) }, side?.ordinal, { index -> side = Side.entries[index].takeIf { it != side } })
        }
        Text(stringResource(Res.string.slot_only_lasting), color = Serelina.colors.text2, style = Serelina.type.label)
        val overlaps = slot.overlapped(others, now).isNotEmpty()
        if (overlaps) OverlapNote(slot.kind)
        NotSavedNote(session.changes.problem)
        EqualRow(Modifier.fillMaxWidth()) {
            SecondaryButton(stringResource(Res.string.log_cancel), back)
            PrimaryButton(stringResource(Res.string.slot_add), { session.changes.add(id, slot, detailsOf(slot, side)) }, enabled = !overlaps && !loading && !other, busy = session.changes.sending)
        }
    }
}

/** Le côté d'une tétée, avec toute sa durée : on ne sait pas mieux. */
private fun detailsOf(slot: Slot, side: Side?): JsonObject = buildJsonObject {
    if (slot.kind != EventKind.Breastfeeding || side == null || slot.end == null) return@buildJsonObject
    put("firstSide", side.code)
    putJsonObject("sides") { Side.entries.forEach { put(it.code, if (it == side) (slot.end - slot.start).inWholeSeconds else 0) } }
}
