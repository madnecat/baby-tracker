package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager

/**
 * L'endroit où l'on tape : l'app, ou une feuille par-dessus. Il sait si un champ a le clavier, pour le fermer : sur
 * iPhone, le clavier des chiffres n'a pas de touche pour ça.
 */
@Stable
internal class TypingZone {
    private var field: Any? = null
    private var focus: FocusManager? = null
    private var touched = false

    /**
     * Un doigt est posé. Compose fait aussi défiler le contenu tout seul, pour garder sous les yeux le champ où l'on
     * tape : ce défilement-là ne ferme pas le clavier.
     */
    var fingerDown = false

    fun entered(field: Any, focus: FocusManager) {
        this.field = field
        this.focus = focus
    }

    fun left(field: Any) {
        if (this.field === field) this.field = null
    }

    /** Un doigt s'est posé sur un champ : ce n'est pas « ailleurs ». */
    fun fieldTouched() {
        touched = true
    }

    /** Vrai une seule fois par doigt posé sur un champ. */
    fun takeTouch(): Boolean = touched.also { touched = false }

    /** Le contenu descend : ferme le clavier si c'est un doigt qui le tire. Faux si rien n'a été fermé. */
    fun pulledDown(): Boolean = fingerDown && end()

    /** Ferme le clavier. Faux si personne ne tapait. */
    fun end(): Boolean {
        if (field == null) return false
        focus?.clearFocus()
        return true
    }
}

internal val LocalTypingZone = staticCompositionLocalOf<TypingZone?> { null }

/** À poser sur chaque champ où l'on tape. */
@Composable
internal fun Modifier.typingField(): Modifier {
    val zone = LocalTypingZone.current ?: return this
    val focus = LocalFocusManager.current
    val field = remember { Any() }
    DisposableEffect(zone) { onDispose { zone.left(field) } }
    return onFocusChanged { if (it.hasFocus) zone.entered(field, focus) else zone.left(field) }
        .pointerInput(zone) {
            awaitPointerEventScope {
                // `Initial` : avant que [endsTyping] ne regarde, à la fin du même appui.
                while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) zone.fieldTouched()
            }
        }
}

/**
 * À poser autour de l'écran ou de la feuille : toucher hors d'un champ ferme le clavier, tirer le contenu vers le bas
 * aussi. Un bouton touché fait quand même son action.
 */
internal fun Modifier.endsTyping(zone: TypingZone): Modifier = nestedScroll(PullDown(zone)).pointerInput(zone) {
    awaitPointerEventScope {
        try {
            // `Initial` : avant que le contenu ne défile.
            while (true) zone.fingerDown = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
        } finally {
            zone.fingerDown = false
        }
    }
}.pointerInput(zone) {
    awaitEachGesture {
        // `Final` : après les boutons et les champs, qui ont déjà consommé leur appui.
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        val onField = zone.takeTouch()
        var tap = true
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
            if (event.changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }) tap = false
        } while (event.changes.any { it.pressed })
        if (tap && !onField) zone.end()
        // Un second doigt posé sur un champ pendant ce geste ne compte pas pour le suivant.
        zone.takeTouch()
    }
}

private data class PullDown(private val zone: TypingZone) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y > 0 && source == NestedScrollSource.UserInput) zone.pulledDown()
        return Offset.Zero
    }
}
