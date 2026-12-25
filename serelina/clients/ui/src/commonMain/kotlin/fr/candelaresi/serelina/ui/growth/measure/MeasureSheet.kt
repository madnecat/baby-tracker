package fr.candelaresi.serelina.ui.growth.measure

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.growth.MeasureKind
import fr.candelaresi.serelina.ui.growth.ageInMonths
import fr.candelaresi.serelina.ui.growth.date
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.growth.measureText
import fr.candelaresi.serelina.ui.growth.valuesText
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.measure_add
import fr.candelaresi.serelina.ui.resources.measure_from_last
import fr.candelaresi.serelina.ui.resources.measure_from_nothing
import fr.candelaresi.serelina.ui.resources.measure_last
import fr.candelaresi.serelina.ui.resources.measure_missing
import fr.candelaresi.serelina.ui.resources.measure_note
import fr.candelaresi.serelina.ui.resources.measure_remove
import fr.candelaresi.serelina.ui.resources.measure_remove_confirm
import fr.candelaresi.serelina.ui.resources.measure_remove_text
import fr.candelaresi.serelina.ui.resources.measure_untouched
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import io.ktor.client.call.body
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** « Nouvelle mesure » (planche H4.8), ou « Mesure du 4 nov. » à corriger (planche H4.9). [onRemove] : ouvre la question. */
@Composable
internal fun MeasureSheet(id: String?, session: GrowthSession, onRemove: (String) -> Unit, close: () -> Unit) {
    val answer by session.reader.growth.collectAsState()
    val growth = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    val birth = growth.birthDate?.let(LocalDate::parse) ?: return
    OwnsSending(session.changes)
    OnDone(session.changes) { close() }
    val existing = id?.let { growth.find(it) }
    // Supprimée par l'autre parent pendant qu'on la corrigeait.
    val gone = id != null && existing == null
    LaunchedEffect(gone) { if (gone) close() }
    val today = LocalHouseholdClock.current.today()
    var draft by rememberSerializable(stateSerializer = MeasureDraft.serializer()) { mutableStateOf(existing?.let(MeasureDraft::of) ?: MeasureDraft(today)) }
    var typed by remember { mutableStateOf(true) }
    val opened = rememberSaveable { mutableStateOf(if (id == null) setOf(MeasureKind.Weight) else MeasureKind.entries.filter { draft[it] != null }.toSet()) }

    if (id == null) MeasuredOnChips(draft, birth, today) { draft = it }
    MeasureKind.entries.filter { it in opened.value }.forEach { kind ->
        MeasureField(kind, draft[kind], startOf(kind, growth, draft, birth), { typed = it }) { draft = draft.with(kind, it) }
        if (id == null) StartNote(kind, growth)
    }
    val missing = MeasureKind.entries.filter { it !in opened.value }
    if (missing.isNotEmpty() || id != null) ListCard {
        if (id != null) MeasuredOnRow(draft, birth, today, last = missing.isEmpty()) { draft = it }
        missing.forEach { kind -> MissingRow(kind, growth.takeIf { id == null }, last = kind == missing.last()) { opened.value += kind } }
    }
    existing?.notes?.let { InfoNote(stringResource(Res.string.measure_note, it), icon = Res.drawable.ic_info) }
    // Une valeur affichée mais pas touchée ne part pas : le dire dès qu'une autre l'est.
    val untouched = opened.value.filter { draft[it] == null }.takeIf { !draft.isEmpty }.orEmpty()
    untouched.sorted().forEach { InfoNote(stringResource(Res.string.measure_untouched, stringResource(it.label)), icon = Res.drawable.ic_info) }
    SaveButton(session.changes, { session.changes.save(id, draft.toRequest(existing?.notes)) }, enabled = !draft.isEmpty && typed)
    if (id != null) TextAction(stringResource(Res.string.measure_remove), { onRemove(id) }, Modifier.fillMaxWidth())
}

private fun GrowthResponse.find(id: String) = measurements.find { it.id == id }

/** D'où part un nombre pas encore touché : la dernière mesure, sinon le milieu des courbes. */
private fun startOf(kind: MeasureKind, growth: GrowthResponse, draft: MeasureDraft, birth: LocalDate): Int =
    kind.latest(growth)?.let { kind.of(it) } ?: kind.start(growth, ageInMonths(birth, draft.measuredOn))

@Composable
private fun StartNote(kind: MeasureKind, growth: GrowthResponse) {
    val latest = kind.latest(growth)
    InfoNote(
        if (latest == null) stringResource(Res.string.measure_from_nothing)
        else stringResource(Res.string.measure_from_last, measureText(kind, kind.of(latest)!!), measureDay(latest.date)),
    )
}

/** « Taille · 57 cm le 4 nov. · Ajouter ». [growth] : pour rappeler la dernière mesure ; `null` en corrigeant. */
@Composable
private fun MissingRow(kind: MeasureKind, growth: GrowthResponse?, last: Boolean, onAdd: () -> Unit) {
    val latest = growth?.let { kind.latest(it) }
    val detail = when {
        growth == null -> stringResource(Res.string.measure_missing)
        latest == null -> null
        else -> stringResource(Res.string.measure_last, measureText(kind, kind.of(latest)!!), measureDay(latest.date))
    }
    val name = stringResource(kind.label)
    val add = stringResource(Res.string.measure_add)
    Row(Modifier.fillMaxWidth().heightIn(min = Sizes.row).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = Serelina.type.body)
            if (detail != null) CardLabel(detail)
        }
        TextAction(add, onAdd, Modifier.semantics { contentDescription = "$add, $name" })
    }
    if (!last) ListDivider()
}

/** « Supprimer la mesure ? » (planche H4.10). Elle se renote : pas de rouge. */
@Composable
internal fun RemoveMeasureSheet(id: String, session: GrowthSession, close: () -> Unit) {
    val answer by session.reader.growth.collectAsState()
    val growth = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    OwnsSending(session.removal)
    OnDone(session.removal) { close() }
    // Supprimée, d'ici ou par l'autre parent : la question reste à l'écran le temps que la feuille se ferme.
    val gone = growth.find(id) == null
    LaunchedEffect(gone) { if (gone) close() }
    val measurement = remember { growth.find(id) } ?: return
    Text(stringResource(Res.string.measure_remove_text, measureDay(measurement.date), valuesText(measurement)), style = Serelina.type.body)
    SaveButton(session.removal, { session.removal.remove(id) }, text = stringResource(Res.string.measure_remove_confirm))
    SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
