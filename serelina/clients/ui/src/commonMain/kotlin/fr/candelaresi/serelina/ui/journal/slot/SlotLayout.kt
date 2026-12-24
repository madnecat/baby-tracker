package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.slot_overlaps
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** L'écran qui règle un créneau : [lane] au-dessus de [form] ; à sa gauche en large (planche 38.4). */
@Composable
internal fun SlotLayout(title: String, back: () -> Unit, lane: @Composable () -> Unit, form: @Composable ColumnScope.() -> Unit) =
    AppScreen(title, back = BackLink(stringResource(Res.string.tab_journal), back)) {
        ScrollingColumn {
            if (LocalScreenContext.current.window == WindowClass.Large) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.l)) {
                    Card(Modifier.weight(1.4f)) { lane() }
                    Card(Modifier.weight(1f)) { Fields(form) }
                }
            } else {
                Card(Modifier.fillMaxWidth()) { lane() }
                Card(Modifier.fillMaxWidth()) { Fields(form) }
            }
        }
    }

@Composable
private fun Fields(form: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m), content = form)

/** « Sommeil déjà noté à ces heures-là » : le serveur l'accepterait, et compterait deux fois. */
@Composable
internal fun OverlapNote(kind: EventKind) =
    InfoNote(stringResource(Res.string.slot_overlaps, stringResource(kind.label)), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_info)
