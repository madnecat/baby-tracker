package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SwitchRow
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.cards_24h_detail
import fr.candelaresi.serelina.ui.resources.cards_always
import fr.candelaresi.serelina.ui.resources.cards_auto
import fr.candelaresi.serelina.ui.resources.cards_fixed
import fr.candelaresi.serelina.ui.resources.cards_last_times_detail
import fr.candelaresi.serelina.ui.resources.cards_move
import fr.candelaresi.serelina.ui.resources.cards_move_down
import fr.candelaresi.serelina.ui.resources.cards_move_up
import fr.candelaresi.serelina.ui.resources.cards_night_detail
import fr.candelaresi.serelina.ui.resources.cards_order
import fr.candelaresi.serelina.ui.resources.cards_order_hint
import fr.candelaresi.serelina.ui.resources.cards_title
import fr.candelaresi.serelina.ui.resources.cards_upcoming_detail
import fr.candelaresi.serelina.ui.resources.estimate
import fr.candelaresi.serelina.ui.resources.ic_grip_vertical
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.last_24h
import fr.candelaresi.serelina.ui.resources.last_times
import fr.candelaresi.serelina.ui.resources.next_sleep
import fr.candelaresi.serelina.ui.resources.night_summary
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.resources.upcoming
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.today.cards.CardLabel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val ListWidth = 560.dp

/** Les cartes qu'on range et qu'on masque. Les autres ne viennent que quand elles servent : elles ne se règlent pas. */
internal enum class EditableCard(val code: String, val label: StringResource, val detail: StringResource) {
    NightSummary("nightSummary", Res.string.night_summary, Res.string.cards_night_detail),
    NextSleep("nextSleep", Res.string.next_sleep, Res.string.estimate),
    Last24h("last24h", Res.string.last_24h, Res.string.cards_24h_detail),
    LastTimes("lastTimes", Res.string.last_times, Res.string.cards_last_times_detail),
    Upcoming("upcoming", Res.string.upcoming, Res.string.cards_upcoming_detail),
    ;

    companion object {
        /** L'ordre choisi, puis celles qui n'y sont pas (une carte plus récente que ce réglage). */
        fun ordered(codes: List<String>): List<EditableCard> =
            (codes.mapNotNull { code -> entries.find { it.code == code } } + entries).distinct()
    }
}

private const val AUTO = "auto"
private const val FIXED = "fixed"

/**
 * « Modifier les cartes » (planche H1.10). Chaque geste s'applique tout de suite. Déplacer une carte passe en ordre fixe :
 * sinon, le geste n'aurait aucun effet. [cards] : `null` tant qu'elles ne sont pas lues.
 */
@Composable
internal fun EditCardsScreen(
    cards: TodayCardsPreferences?,
    problem: ApiProblem?,
    onChange: (TodayCardsPreferences) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) =
    AppScreen(stringResource(Res.string.cards_title), back = BackLink(stringResource(Res.string.tab_today), onBack)) {
        ScrollingColumn {
            if (cards == null) return@ScrollingColumn NothingYet(problem, onRetry)
            Column(Modifier.widthIn(max = ListWidth), Arrangement.spacedBy(Space.m)) {
                if (problem != null) InfoNote(problemText(problem), icon = Res.drawable.ic_info)
                Card(Modifier.fillMaxWidth()) {
                    CardLabel(stringResource(Res.string.cards_order))
                    SegmentedControl(
                        listOf(stringResource(Res.string.cards_auto), stringResource(Res.string.cards_fixed)),
                        if (cards.mode == FIXED) 1 else 0,
                        { onChange(cards.copy(mode = if (it == 1) FIXED else AUTO)) },
                        Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(Res.string.cards_order_hint), color = Serelina.colors.text2, style = Serelina.type.label)
                }
                ListCard {
                    ReorderableColumn(
                        EditableCard.ordered(cards.order),
                        onReorder = { order -> onChange(cards.copy(mode = FIXED, order = order.map { it.code })) },
                    ) { card, handle, last ->
                        EditableRow(card, card.code !in cards.hidden, handle, last) { shown ->
                            onChange(cards.copy(hidden = if (shown) cards.hidden - card.code else cards.hidden + card.code))
                        }
                    }
                }
                Text(stringResource(Res.string.cards_always), color = Serelina.colors.text2, style = Serelina.type.label)
            }
        }
    }

@Composable
private fun EditableRow(card: EditableCard, shown: Boolean, handle: MoveHandle, last: Boolean, onShown: (Boolean) -> Unit) = Column {
    val label = stringResource(card.label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Handle(label, handle)
        SwitchRow(label, shown, onShown, Modifier.weight(1f), detail = stringResource(card.detail))
    }
    if (!last) ListDivider()
}

/** La poignée : on la tire, ou le lecteur d'écran propose « Monter » et « Descendre ». */
@Composable
private fun Handle(label: String, handle: MoveHandle) {
    val description = stringResource(Res.string.cards_move, label)
    val actions = listOfNotNull(
        handle.onUp?.let { CustomAccessibilityAction(stringResource(Res.string.cards_move_up)) { it(); true } },
        handle.onDown?.let { CustomAccessibilityAction(stringResource(Res.string.cards_move_down)) { it(); true } },
    )
    Box(
        // La poignée est au bord de la carte : sa cible déborde dans la marge.
        Modifier.width(30.dp).offset(x = (-6).dp).requiredSize(Sizes.touch).then(handle.drag).semantics {
            contentDescription = description
            customActions = actions
        },
        Alignment.Center,
    ) { Icon(Res.drawable.ic_grip_vertical, label = null, size = 18.dp, color = Serelina.colors.text2) }
}
