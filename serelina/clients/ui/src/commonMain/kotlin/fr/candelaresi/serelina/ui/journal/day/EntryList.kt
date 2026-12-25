package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.JournalEntryResponse
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.pressArea
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_by
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.isLargeText
import fr.candelaresi.serelina.ui.theme.tabular
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * Les saisies du jour, de la plus récente à la plus ancienne (planche H3.1). [nested] : celles d'une sortie passent sous
 * elle, en retrait ; filtrée, la liste le dit en mots (H3.2). [selected] : celle dont le détail est à côté.
 */
@Composable
internal fun EntryList(
    day: JournalDay,
    entries: List<JournalEntryResponse>,
    authors: Map<String, String>,
    now: Instant,
    nested: Boolean,
    selected: String?,
    onOpen: (eventId: String) -> Unit,
) = Column(Modifier.fillMaxWidth()) {
    val ordered = if (nested) entries.underTheirOuting() else entries
    ordered.forEachIndexed { index, entry ->
        key(entry.event.id) {
            EntryRow(day, entry, authors[entry.event.enteredBy], now, nested && entry.duringOuting != null, entry.event.id == selected) { onOpen(entry.event.id) }
            if (index < ordered.lastIndex) ListDivider()
        }
    }
}

/** Ce qui s'est passé pendant une sortie vient juste après elle. */
internal fun List<JournalEntryResponse>.underTheirOuting(): List<JournalEntryResponse> {
    val outings = map { it.event.id }.toSet()
    val during = filter { it.duringOuting in outings }.groupBy { it.duringOuting }
    return filter { it.duringOuting !in outings }.flatMap { listOf(it) + during[it.event.id].orEmpty() }
}

@Composable
private fun EntryRow(day: JournalDay, entry: JournalEntryResponse, author: String?, now: Instant, inOuting: Boolean, selected: Boolean, onClick: () -> Unit) {
    val event = entry.event
    val colors = Serelina.colors
    // Celle qu'on vient de corriger s'éteint en douceur.
    val background by animateColorAsState(if (selected) colors.selected else colors.selected.copy(alpha = 0f))
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.row).pressArea(
            Modifier.clickable(role = Role.Button, onClick = onClick)
                .background(background).then(if (selected) Modifier.semantics { this.selected = true } else Modifier),
        ).padding(vertical = 6.dp),
        Arrangement.spacedBy(13.dp),
        Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (inOuting) {
                Text("↳", Modifier.padding(horizontal = 5.dp), color = colors.text3, style = Serelina.type.label)
                Spacer(Modifier.width(3.dp))
            }
            Text(listTime(event.start), Modifier.widthIn(min = 40.dp), color = colors.text2, style = Serelina.type.label.tabular(), softWrap = false)
        }
        event.kind?.let { Icon(it.icon, label = null, size = 22.dp) }
        Column(Modifier.weight(1f)) {
            Text(entryName(event, day.medications, entry.duringOuting != null), style = Serelina.type.body)
            entryDetail(event, day.from, now, besideOuting = !inOuting && entry.duringOuting != null)?.let {
                // Une ligne, sauf en grand texte, où elle ne dirait plus rien.
                Text(it, color = colors.text2, style = Serelina.type.label, maxLines = if (isLargeText) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (author != null) {
            val by = stringResource(Res.string.entry_by, author)
            Avatar(author, Modifier.semantics { contentDescription = by }, AvatarSize.Author)
        }
    }
}
