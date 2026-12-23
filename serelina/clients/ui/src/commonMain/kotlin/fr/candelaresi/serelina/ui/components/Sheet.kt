package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** La marge des feuilles, un peu plus large que celle de l'écran (planches HF-Saisie). */
private val SheetMargin = 20.dp

/** Le temps de voir l'effet d'appui sur le bouton touché, avant que la feuille descende. */
private const val PRESS_VISIBLE_MILLIS = 100L

/**
 * Une feuille qui monte du bas : titre, personne concernée, croix, puis [content], qui défile s'il est plus haut que
 * l'écran. Sur téléphone seulement : plus large, c'est [SidePanel]. Un écran ouvre un `Panel` et n'a pas à choisir.
 *
 * Bâtie sur celle de Material, habillée, avec son propre geste ([SheetDrag]). Elle se ferme en la tirant, en touchant le
 * fond assombri, avec la croix ou avec le retour d'Android. [onDismiss] est appelé une fois la feuille descendue : c'est
 * là que l'écran la retire. Pendant qu'on tape, la tirer ou toucher le fond ferme seulement le clavier ([TypingZone]).
 *
 * [content] reçoit `close`, à appeler quand un de ses boutons ferme la feuille : l'appui se voit, puis elle descend.
 * Appeler [onDismiss] à la place la ferait disparaître d'un coup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sheet(
    title: String,
    onDismiss: () -> Unit,
    owner: Owner? = null,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val typing = remember { TypingZone() }
    val state = rememberBottomSheetState(
        SheetValue.Hidden,
        setOf(SheetValue.Hidden, SheetValue.Expanded),
        // Toucher le fond pendant qu'on tape ferme seulement le clavier.
        confirmValueChange = { it != SheetValue.Hidden || !typing.end() },
    )
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun hide(delayMillis: Long) {
        if (closing) return
        closing = true
        // La croix et les boutons ferment pour de bon, même pendant qu'on tape.
        typing.end()
        scope.launch {
            delay(delayMillis)
            state.hide()
        }.invokeOnCompletion {
            closing = false
            if (!state.isVisible) onDismiss()
        }
    }
    val close = { hide(PRESS_VISIBLE_MILLIS) }
    val drag = rememberSheetDrag(typing, onClose = { hide(delayMillis = 0) })
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        Modifier.movedBy(drag),
        sheetState = state,
        sheetGesturesEnabled = false,
        shape = Shapes.sheet,
        containerColor = Serelina.colors.card.background,
        contentColor = Serelina.colors.text,
        scrimColor = Serelina.colors.scrim,
        dragHandle = null,
    ) {
        CompositionLocalProvider(LocalTypingZone provides typing) {
            OnCard {
                Column(Modifier.endsTyping(typing)) {
                    Column(Modifier.ignoreTouches(closing).drags(drag), horizontalAlignment = Alignment.CenterHorizontally) {
                        Handle()
                        PaneHeader(title, owner, close, SheetMargin)
                    }
                    // Un autre contenu dans la même feuille repart du haut.
                    val scroll = key(title) { rememberScrollState() }
                    Column(
                        Modifier.ignoreTouches(closing).verticalScroll(scroll)
                            .padding(start = SheetMargin, end = SheetMargin, top = Space.s, bottom = Space.xl),
                        Arrangement.spacedBy(Space.l),
                    ) { content(close) }
                }
            }
        }
    }
}

@Composable
private fun Handle() {
    Box(Modifier.padding(top = Space.s).size(36.dp, 5.dp).background(Serelina.colors.text3, Shapes.pill))
}
