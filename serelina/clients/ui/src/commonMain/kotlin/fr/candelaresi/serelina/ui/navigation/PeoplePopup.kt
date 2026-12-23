package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.components.MenuInset
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

private val PopupWidth = 266.dp

/** Un peu plus large que la personne en bas de la barre latérale, et 8 au-dessus d'elle (planche H10.8). */
private object AbovePerson : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset(anchorBounds.left, (anchorBounds.top - popupContentSize.height).coerceAtLeast(0))
}

/** « Changer de personne » en large : un menu au-dessus de la personne affichée. Toucher ailleurs, ou Échap, le ferme. */
@Composable
internal fun PeoplePopup(open: Boolean, contents: PanelContents, onClose: () -> Unit) {
    val visible = remember { MutableTransitionState(false) }.apply { targetState = open }
    // Fermé, il reste le temps de s'effacer.
    if (visible.isIdle && !visible.currentState) return
    val title = contents.title(Panel.People)
    Popup(AbovePerson, onDismissRequest = onClose, properties = PopupProperties(focusable = open)) {
        AnimatedVisibility(
            visible,
            enter = fadeIn(tween(POPUP_MILLIS)) + slideInVertically(tween(POPUP_MILLIS)) { it / 12 },
            exit = fadeOut(tween(POPUP_MILLIS)) + slideOutVertically(tween(POPUP_MILLIS)) { it / 12 },
        ) {
            // La page, et non une carte : en sombre, la planche le montre en Indigo sur la barre Nuit.
            CompositionLocalProvider(LocalContentColor provides Serelina.colors.text) {
                Column(
                    Modifier.semantics { paneTitle = title }.padding(bottom = Space.s).width(PopupWidth)
                        .clip(Shapes.card).background(Serelina.colors.page.background)
                        .border(Sizes.hairline, Serelina.colors.line, Shapes.card)
                        .verticalScroll(rememberScrollState()).padding(MenuInset),
                ) { with(contents) { PeopleMenu(onClose) } }
            }
        }
    }
}

private const val POPUP_MILLIS = 150
