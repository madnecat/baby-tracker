package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** La marge des feuilles, un peu plus large que celle de l'écran (planches HF-Saisie). */
private val SheetMargin = 20.dp

/** Le temps de voir l'effet d'appui sur le bouton touché, avant que la feuille descende. */
private const val PRESS_VISIBLE_MILLIS = 100L

/**
 * Une feuille qui monte du bas, sur téléphone : titre, personne concernée, croix, puis [content], qui défile s'il est
 * plus haut que l'écran.
 *
 * Bâtie sur celle de Material, habillée : elle se ferme en la tirant, en touchant le fond assombri, avec la croix ou
 * avec le retour d'Android. [onDismiss] est appelé une fois la feuille descendue : c'est là que l'écran la retire.
 *
 * [content] reçoit `close`, à appeler quand un de ses boutons ferme la feuille : l'appui se voit, puis elle descend.
 * Appeler [onDismiss] à la place la ferait disparaître d'un coup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sheet(
    title: String,
    onDismiss: () -> Unit,
    person: String? = null,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                delay(PRESS_VISIBLE_MILLIS)
                state.hide()
            }.invokeOnCompletion {
                // Rattrapée au vol par le doigt, la feuille reste ouverte.
                closing = false
                if (!state.isVisible) onDismiss()
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = Shapes.sheet,
        containerColor = Serelina.colors.card.background,
        contentColor = Serelina.colors.text,
        scrimColor = Serelina.colors.scrim,
        dragHandle = { Handle() },
    ) {
        OnCard {
            SheetHeader(title, person, close)
            Column(
                // Pendant la descente, un second appui n'enregistre pas une deuxième fois.
                Modifier.ignoreTouches(closing).verticalScroll(rememberScrollState())
                    .padding(start = SheetMargin, end = SheetMargin, top = Space.s, bottom = Space.xl),
                Arrangement.spacedBy(Space.l),
            ) { content(close) }
        }
    }
}

private fun Modifier.ignoreTouches(ignored: Boolean) = if (!ignored) this else pointerInput(Unit) {
    awaitPointerEventScope {
        // `Initial` : avant les boutons, qui n'en voient donc rien.
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

@Composable
private fun SheetHeader(title: String, person: String?, close: () -> Unit) {
    Row(
        // La croix a une zone de 48 autour d'une icône de 24 : 8 de marge suffisent pour l'aligner sur 20.
        Modifier.fillMaxWidth().padding(start = SheetMargin, end = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // En grand texte, la personne passe sous le titre : à côté, elle le couperait.
        val personBelow = isLargeText
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.xs)) {
            Text(title, Modifier.semantics { heading() }, style = Serelina.type.sheetTitle)
            if (person != null && personBelow) PersonTag(person)
        }
        if (person != null && !personBelow) PersonTag(person)
        IconAction(
            Res.drawable.ic_x,
            stringResource(Res.string.action_close),
            close,
            color = Serelina.colors.text2,
        )
    }
}

@Composable
private fun Handle() {
    Box(Modifier.padding(top = Space.s).size(36.dp, 5.dp).background(Serelina.colors.text3, Shapes.pill))
}
