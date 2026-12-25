package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.FilterChip
import fr.candelaresi.serelina.ui.components.FilterChips
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalQuery
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.lane.DaySpan
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.read
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.ListDetail
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.resources.journal_add
import fr.candelaresi.serelina.ui.resources.journal_all
import fr.candelaresi.serelina.ui.resources.journal_choose
import fr.candelaresi.serelina.ui.resources.journal_empty
import fr.candelaresi.serelina.ui.resources.journal_empty_filter
import fr.candelaresi.serelina.ui.resources.journal_empty_today
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Sous cette hauteur, les frises défilent avec la liste : fixes, elles ne lui laisseraient presque rien. */
private val FixedLanesMinHeight = 560.dp

/** Le jour : ses frises, puis la liste (planche H3.1). En moyen et en large, le détail est à côté d'elle (H9.9, H9.10). */
@Composable
internal fun DayZoom(navigator: Navigator, session: JournalSession, place: JournalPlace, now: Instant, onPlace: (JournalPlace) -> Unit) {
    val date = place.dateOr(LocalHouseholdClock.current.local(now).date)
    val answer = session.reader.read(JournalQuery.Day(date))
    val response = answer.value ?: return ScrollingColumn { NothingYet(answer.problem, session.reader::retry) }
    val day = remember(response) { JournalDay.of(response) }
    val selected = (navigator.current as? Screen.JournalEntry)?.eventId ?: session.changes.justChanged
    val open = { id: String -> navigator.open(Screen.JournalEntry(id)) }
    val lanes = @Composable {
        if (day.lanes.isNotEmpty()) {
            LaneCard(day, now, selected = selected, drawable = session.addable, actions = LaneActions(open) { navigator.open(Screen.JournalAdd(session.person.id, it)) })
        }
        Filters(session.groups, place, onPlace)
    }
    val stale = @Composable { StaleNote(Instant.parse(response.serverNow), answer.problem, session.reader::retry) }
    val list = @Composable { DayEntries(navigator, session, place, day, now, selected, open) }

    if (LocalScreenContext.current.window == WindowClass.Compact) {
        return ScrollingColumn {
            stale()
            lanes()
            list()
        }
    }
    BoxWithConstraints {
        val fixed = maxHeight >= FixedLanesMinHeight
        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Space.m)) {
            if (fixed) {
                stale()
                lanes()
            }
            ListDetail(Modifier.weight(1f), placeholder = { if (day.entries.isNotEmpty()) Card(Modifier.fillMaxWidth()) { CardHint(stringResource(Res.string.journal_choose)) } }) {
                ScrollingColumn {
                    if (!fixed) {
                        stale()
                        lanes()
                    }
                    list()
                }
            }
        }
    }
}

/** « Tout », puis un type à la fois. */
@Composable
private fun Filters(groups: List<JournalGroup>, place: JournalPlace, onPlace: (JournalPlace) -> Unit) = FilterChips {
    FilterChip(stringResource(Res.string.journal_all), place.filter == null) { onPlace(place.copy(filter = null)) }
    groups.forEach { FilterChip(stringResource(it.label), place.filter == it) { onPlace(place.copy(filter = it)) } }
}

@Composable
private fun DayEntries(navigator: Navigator, session: JournalSession, place: JournalPlace, day: JournalDay, now: Instant, selected: String?, onOpen: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    val authors by session.reader.authors.collectAsStateWithLifecycle()
    val filter = place.filter
    val entries = day.entries.filter { filter == null || it.event.kind in filter.kinds }
    if (filter != null && entries.isNotEmpty()) DayFigures(session.reader.read(JournalQuery.Day(day.date, filter)).value?.summary.orEmpty(), today = now in day.from..day.to)
    val list = @Composable { EntryList(day, entries, authors, now, nested = filter == null, selected, onOpen) }
    when {
        entries.isEmpty() -> Text(stringResource(emptyText(filter, now in day.from..day.to)), color = Serelina.colors.text2, style = Serelina.type.body)
        LocalScreenContext.current.window == WindowClass.Compact -> list()
        else -> ListCard { list() }
    }
    // Filtrée sur ce qui n'a pas de durée, la liste ne propose pas d'ajouter autre chose.
    val kind = session.addable.find { filter == null || it in filter.kinds }
    if (kind != null) {
        TextAction(stringResource(Res.string.journal_add), { navigator.open(Screen.JournalAdd(session.person.id, Slot.suggested(kind, day.marks(setOf(kind)), DaySpan(day.from, day.to), now))) }, Modifier.fillMaxWidth(), icon = Res.drawable.ic_plus)
    }
}

private fun emptyText(filter: JournalGroup?, today: Boolean) = when {
    filter != null -> Res.string.journal_empty_filter
    today -> Res.string.journal_empty_today
    else -> Res.string.journal_empty
}
