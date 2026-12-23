package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.EntryTile
import fr.candelaresi.serelina.ui.components.EntryTileGrid
import fr.candelaresi.serelina.ui.components.Fading
import fr.candelaresi.serelina.ui.components.PersonPicker
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.main.isExpected
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.main.shownPerson
import fr.candelaresi.serelina.ui.medication.DoseRule
import fr.candelaresi.serelina.ui.medication.shownName
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.event_running
import fr.candelaresi.serelina.ui.resources.ic_baby
import fr.candelaresi.serelina.ui.resources.ic_snowflake
import fr.candelaresi.serelina.ui.resources.log_before_birth
import fr.candelaresi.serelina.ui.resources.log_born
import fr.candelaresi.serelina.ui.resources.log_for_parent
import fr.candelaresi.serelina.ui.resources.log_freeze
import fr.candelaresi.serelina.ui.resources.log_freeze_detail
import fr.candelaresi.serelina.ui.resources.log_left_suggested
import fr.candelaresi.serelina.ui.resources.log_like_last
import fr.candelaresi.serelina.ui.resources.log_medication_due
import fr.candelaresi.serelina.ui.resources.log_medication_possible
import fr.candelaresi.serelina.ui.resources.log_medications_due
import fr.candelaresi.serelina.ui.resources.log_right_suggested
import fr.candelaresi.serelina.ui.resources.medications
import fr.candelaresi.serelina.ui.resources.nochild_add_child
import fr.candelaresi.serelina.ui.resources.nochild_caregiver_text
import fr.candelaresi.serelina.ui.resources.now_what_add_child_detail
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.today.cards.awakeFor
import fr.candelaresi.serelina.ui.units.volumeText
import io.ktor.client.call.body
import kotlin.time.Instant
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/** Où mènent les tuiles de « Noter ». [onBirth], [onAddChild], [onFreeze] : `null` pour qui n'y a pas droit. */
internal class LogDoors(
    val onPerson: (MePerson) -> Unit,
    val onEntry: (EventKind) -> Unit,
    val onMedications: () -> Unit,
    val onTimers: () -> Unit,
    val onFreeze: (() -> Unit)?,
    val onBirth: (() -> Unit)?,
    val onAddChild: (() -> Unit)?,
)

/** L'ordre des tuiles (planches H2.1 et H2.2) : pour un parent, seulement celles de la fin et les contractions. */
private val TileOrder = listOf(
    EventKind.Contraction,
    EventKind.Breastfeeding,
    EventKind.Bottle,
    EventKind.Diaper,
    EventKind.Sleep,
    EventKind.Medication,
    EventKind.Temperature,
    EventKind.Outing,
    EventKind.TummyTime,
)

/** « Noter » : pour qui, puis quoi. Seules les fonctions activées pour cette personne ont une tuile. */
@Composable
internal fun LogSheet(people: List<MePerson>, session: LogSession, doors: LogDoors) {
    if (people.size > 1) PersonPicker(people.map { shownPerson(it) }, people.indexOfFirst { it.id == session.person.id }, { doors.onPerson(people[it]) })
    if (people.none { it.isChild }) NoChildYet(session.person, doors.onAddChild)
    // Changer de personne : ses tuiles arrivent en fondu, le choix au-dessus ne bouge pas.
    Fading(session, key = { it.person.id }, Modifier.fillMaxWidth()) { shown ->
        Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
            val today = shown.today.today
            if (today == null) NothingYet(shown.today.problem, shown.onRetryToday) else Tiles(shown, today, doors)
        }
    }
}

@Composable
private fun Tiles(session: LogSession, today: TodayResponse, doors: LogDoors) {
    val types = today.quickEntry.types.mapNotNull(EventKind::of)
    if (session.person.isExpected) BeforeBirth(doors.onBirth)
    EntryTileGrid {
        TileOrder.filter { it in types }.forEach { kind ->
            val running = today.timers.orEmpty().any { it.kind == kind }
            EntryTile(
                kind.icon,
                stringResource(kind.label),
                onClick = {
                    when {
                        running -> doors.onTimers()
                        kind == EventKind.Medication -> doors.onMedications()
                        else -> doors.onEntry(kind)
                    }
                },
                detail = if (running) stringResource(Res.string.event_running) else probableValue(kind, session, today.quickEntry),
            )
        }
        doors.onFreeze?.let { EntryTile(Res.drawable.ic_snowflake, stringResource(Res.string.log_freeze), it, detail = stringResource(Res.string.log_freeze_detail)) }
    }
}

/** « gauche suggérée », « 120 ml, comme le dernier » : ce qu'on va sans doute noter. */
@Composable
private fun probableValue(kind: EventKind, session: LogSession, quick: QuickEntryResponse): String? = when (kind) {
    EventKind.Breastfeeding -> Side.of(quick.suggestedSide)?.let { stringResource(if (it == Side.Left) Res.string.log_left_suggested else Res.string.log_right_suggested) }
    EventKind.Bottle -> quick.lastBottleMl?.let { stringResource(Res.string.log_like_last, volumeText(it)) }
    EventKind.Sleep -> quick.lastWakeAt?.let { awakeFor(Instant.parse(it), currentMinute()) }
    EventKind.Medication -> medicationHint(session)
    else -> null
}

/** « Vitamine D à donner », ou « Paracétamol possible » quand il a servi dans la journée. */
@Composable
private fun medicationHint(session: LogSession): String? {
    val list by session.medications.list.collectAsState()
    val clock = LocalHouseholdClock.current
    val now = currentMinute()
    val possible = list.value.orEmpty().filter { DoseRule.of(it, clock).nextPossible()?.let { next -> next <= now } != false }
    val due = possible.filter { it.daily }
    val recent = possible.filter { !it.daily && it.state.recentDoseTimes.isNotEmpty() }
    return when {
        due.size > 1 -> stringResource(Res.string.log_medications_due, due.size)
        due.isNotEmpty() -> stringResource(Res.string.log_medication_due, due.first().shownName)
        recent.isNotEmpty() -> stringResource(Res.string.log_medication_possible, recent.first().shownName)
        else -> null
    }
}

/** Le foyer n'a pas encore d'enfant (planche H7.3 sexies) : c'est la première chose à faire. Le parent peut déjà noter pour lui. */
@Composable
private fun NoChildYet(person: MePerson, onAddChild: (() -> Unit)?) {
    if (onAddChild == null) {
        Text(stringResource(Res.string.nochild_caregiver_text), color = Serelina.colors.text2, style = Serelina.type.body)
        return
    }
    PrimaryButton(
        stringResource(Res.string.nochild_add_child),
        onAddChild,
        Modifier.fillMaxWidth(),
        icon = Res.drawable.ic_baby,
        detail = stringResource(Res.string.now_what_add_child_detail),
    )
    Text(stringResource(Res.string.log_for_parent, nameOf(person)), color = Serelina.colors.text2, style = Serelina.type.label)
}

/** Un enfant à venir : ses saisies commencent à la naissance. */
@Composable
private fun BeforeBirth(onBirth: (() -> Unit)?) {
    Text(stringResource(Res.string.log_before_birth), color = Serelina.colors.text2, style = Serelina.type.body)
    if (onBirth != null) PrimaryButton(stringResource(Res.string.log_born), onBirth, Modifier.fillMaxWidth(), icon = Res.drawable.ic_baby)
}
