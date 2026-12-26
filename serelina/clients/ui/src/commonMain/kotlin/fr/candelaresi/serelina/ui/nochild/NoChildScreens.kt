package fr.candelaresi.serelina.ui.nochild

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.EmptyMessage
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_baby
import fr.candelaresi.serelina.ui.resources.ic_calendar
import fr.candelaresi.serelina.ui.resources.ic_chart_line
import fr.candelaresi.serelina.ui.resources.nochild_caregiver_text
import fr.candelaresi.serelina.ui.resources.nochild_invite_text
import fr.candelaresi.serelina.ui.resources.nochild_journal_text
import fr.candelaresi.serelina.ui.resources.nochild_journal_title
import fr.candelaresi.serelina.ui.resources.nochild_title
import fr.candelaresi.serelina.ui.resources.nochild_today_text
import fr.candelaresi.serelina.ui.resources.nochild_trends_text
import fr.candelaresi.serelina.ui.resources.nochild_trends_title
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.resources.tab_trends
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.longDate
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/**
 * Ce que proposent les onglets d'un foyer sans enfant. [canManage] : faux pour un aidant, qui ne peut ni ajouter ni inviter.
 * [onLostSeen] : ce foyer vide en a remplacé un autre, à expliquer ; ferme l'explication pour de bon. `null` : rien à dire.
 */
internal class NoChildActions(
    val canManage: Boolean,
    val onAddChild: () -> Unit,
    val onJoin: () -> Unit,
    val onInvite: () -> Unit,
    val onLostSeen: (() -> Unit)? = null,
)

/** Au-delà, les deux cartes d'Aujourd'hui tiennent côte à côte (planche H10.14). */
private val SideBySide = 600.dp

/** « Aujourd'hui » sans enfant (planche H7.3 bis) : ce qui manque, et les deux façons d'y remédier. */
@Composable
internal fun NoChildToday(date: LocalDate, actions: NoChildActions) = AppScreen(
    stringResource(Res.string.tab_today),
    overline = longDate(date),
) {
    FullHeight { visible ->
        if (!actions.canManage) {
            Column(Modifier.fillMaxWidth().heightIn(min = visible.height), Arrangement.Center, Alignment.CenterHorizontally) {
                EmptyMessage(
                    Res.drawable.ic_baby,
                    stringResource(Res.string.nochild_title),
                    stringResource(Res.string.nochild_caregiver_text),
                )
            }
        } else if (visible.width > SideBySide) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xl)) {
                LostHouseholdCard(actions.onLostSeen, Modifier.widthIn(max = CardMaxWidth * 2 + Space.xl))
                NoChildCards(actions)
            }
        } else {
            // Le vide en tête centre le message dans la place que laisse la carte.
            Column(
                Modifier.fillMaxWidth().heightIn(min = visible.height),
                Arrangement.SpaceBetween,
                Alignment.CenterHorizontally,
            ) {
                Box { LostHouseholdCard(actions.onLostSeen) }
                EmptyMessage(
                    Res.drawable.ic_baby,
                    stringResource(Res.string.nochild_title),
                    stringResource(Res.string.nochild_today_text),
                ) {
                    AddOrJoin(actions)
                }
                HouseholdCard(stringResource(Res.string.nochild_invite_text), actions.onInvite, Modifier.padding(top = Space.m))
            }
        }
    }
}

/** « Journal » sans enfant (planche H7.3 ter). */
@Composable
internal fun NoChildJournal(actions: NoChildActions) = EmptyTab(
    stringResource(Res.string.tab_journal),
    Res.drawable.ic_calendar,
    stringResource(Res.string.nochild_journal_title),
    stringResource(Res.string.nochild_journal_text),
    actions,
)

/** « Tendances » sans enfant (planche H7.3 quater). */
@Composable
internal fun NoChildTrends(actions: NoChildActions) = EmptyTab(
    stringResource(Res.string.tab_trends),
    Res.drawable.ic_chart_line,
    stringResource(Res.string.nochild_trends_title),
    stringResource(Res.string.nochild_trends_text),
    actions,
)

@Composable
private fun EmptyTab(title: String, icon: DrawableResource, heading: String, text: String, actions: NoChildActions) = AppScreen(title) {
    FullHeight { visible ->
        Column(
            Modifier.fillMaxWidth().heightIn(min = visible.height),
            Arrangement.Center,
            Alignment.CenterHorizontally,
        ) { EmptyMessage(icon, heading, text) { AddChildButton(actions) } }
    }
}
