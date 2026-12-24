package fr.candelaresi.serelina.ui.journal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.IconAction
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.navigation.overflowVertically
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_left
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.resources.journal_back_to_today
import fr.candelaresi.serelina.ui.resources.journal_next
import fr.candelaresi.serelina.ui.resources.journal_previous
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Le zoom et la date : l'un sous l'autre, ou sur une ligne en large (planche H9.10). [zooms] : faux pour un parent, qui n'a que le jour. */
@Composable
internal fun JournalHeader(place: JournalPlace, today: LocalDate, zooms: Boolean, onPlace: (JournalPlace) -> Unit) {
    val selector = @Composable { modifier: Modifier ->
        SegmentedControl(
            JournalZoom.entries.map { stringResource(it.label) },
            place.zoom.ordinal,
            { onPlace(place.copy(zoom = JournalZoom.entries[it])) },
            modifier,
            fill = true,
            small = true,
        )
    }
    val spacing = Modifier.fillMaxWidth().padding(bottom = Space.m)
    if (zooms && LocalScreenContext.current.window == WindowClass.Large) {
        Row(spacing, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            selector(Modifier.width(300.dp))
            DateNav(place, today, onPlace, Modifier.width(340.dp))
        }
    } else {
        Column(spacing, Arrangement.spacedBy(Space.m)) {
            if (zooms) selector(Modifier.fillMaxWidth())
            DateNav(place, today, onPlace, Modifier.fillMaxWidth())
        }
    }
}

/** « ‹ Aujourd'hui · mardi 2 déc. › ». Toucher la date ramène à aujourd'hui. */
@Composable
private fun DateNav(place: JournalPlace, today: LocalDate, onPlace: (JournalPlace) -> Unit, modifier: Modifier) =
    Row(modifier.overflowVertically(36.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        // Le chevron a un vide autour de lui dans sa zone : décalé, il s'aligne sur la marge.
        IconAction(Res.drawable.ic_chevron_left, stringResource(Res.string.journal_previous), { onPlace(place.moved(-1, today)) }, Modifier.offset(x = (-12).dp), Serelina.colors.text2)
        val back = stringResource(Res.string.journal_back_to_today)
        Box(
            Modifier.weight(1f).clip(Shapes.field)
                .then(if (place.date == null) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = back) { onPlace(place.copy(date = null)) })
                .padding(vertical = Space.m),
            Alignment.Center,
        ) {
            Text(
                placeTitle(place, today),
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                style = Serelina.type.button,
                textAlign = TextAlign.Center,
            )
        }
        // À aujourd'hui, la flèche s'en va sans que la date bouge.
        Box(Modifier.size(Sizes.touch)) {
            if (place.hasNext(today)) {
                IconAction(Res.drawable.ic_chevron_right, stringResource(Res.string.journal_next), { onPlace(place.moved(1, today)) }, Modifier.offset(x = 12.dp), Serelina.colors.text2)
            }
        }
    }
