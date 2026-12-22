package fr.candelaresi.serelina.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Pendant la fermeture d'une feuille ou d'un panneau, un second appui n'enregistre pas une deuxième fois. */
internal fun Modifier.ignoreTouches(ignored: Boolean) = if (!ignored) this else pointerInput(Unit) {
    awaitPointerEventScope {
        // `Initial` : avant les boutons, qui n'en voient donc rien.
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}
