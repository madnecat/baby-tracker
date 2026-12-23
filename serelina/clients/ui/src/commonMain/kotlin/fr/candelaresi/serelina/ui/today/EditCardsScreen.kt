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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.MoveHandle
import fr.candelaresi.serelina.ui.components.ReorderableColumn
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SwitchRow
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.cards_always
import fr.candelaresi.serelina.ui.resources.cards_auto
import fr.candelaresi.serelina.ui.resources.cards_fixed
import fr.candelaresi.serelina.ui.resources.cards_move
import fr.candelaresi.serelina.ui.resources.cards_move_down
import fr.candelaresi.serelina.ui.resources.cards_move_up
import fr.candelaresi.serelina.ui.resources.cards_order
import fr.candelaresi.serelina.ui.resources.cards_order_hint
import fr.candelaresi.serelina.ui.resources.cards_title
import fr.candelaresi.serelina.ui.resources.ic_grip_vertical
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

private val ListWidth = 560.dp

private const val AUTO = "auto"
private const val FIXED = "fixed"

/**
 * « Modifier les cartes » (planche H1.10). Chaque geste s'applique tout de suite. Déplacer une carte passe en ordre fixe :
 * sinon, le geste n'aurait aucun effet. [cards] : `null` tant qu'elles ne sont pas lues. [onRefresh] : à l'ouverture (un
 * autre appareil a pu les changer), et par « Réessayer ».
 */
@Composable
internal fun EditCardsScreen(
    cards: TodayCardsPreferences?,
    problem: ApiProblem?,
    onChange: (TodayCardsPreferences) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) =
    AppScreen(stringResource(Res.string.cards_title), back = BackLink(stringResource(Res.string.tab_today), onBack)) {
        LaunchedEffect(Unit) { onRefresh() }
        ScrollingColumn {
            if (cards == null) return@ScrollingColumn NothingYet(problem, onRefresh)
            Column(Modifier.widthIn(max = ListWidth), Arrangement.spacedBy(Space.m)) {
                RefusedNote(problem, onRefresh)
                Card(Modifier.fillMaxWidth()) {
                    CardLabel(stringResource(Res.string.cards_order))
                    SegmentedControl(
                        listOf(stringResource(Res.string.cards_auto), stringResource(Res.string.cards_fixed)),
                        if (cards.mode == FIXED) 1 else 0,
                        { onChange(cards.copy(mode = if (it == 1) FIXED else AUTO)) },
                        Modifier.fillMaxWidth(),
                        fill = true,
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
