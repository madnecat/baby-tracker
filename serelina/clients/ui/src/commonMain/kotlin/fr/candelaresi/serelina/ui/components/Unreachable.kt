package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.clearAndSetSemantics

/** Sous ce qui le cache, ni le lecteur d'écran ni la touche Tab ne doivent atteindre l'écran. */
internal fun Modifier.unreachable() =
    clearAndSetSemantics {}.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
