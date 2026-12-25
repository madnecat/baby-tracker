package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.cards_move
import fr.candelaresi.serelina.ui.resources.cards_move_down
import fr.candelaresi.serelina.ui.resources.cards_move_up
import fr.candelaresi.serelina.ui.resources.ic_grip_vertical
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import org.jetbrains.compose.resources.stringResource

/** La poignée : on la tire, ou le lecteur d'écran propose « Monter » et « Descendre ». */
@Composable
internal fun DragHandle(label: String, handle: MoveHandle) {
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
