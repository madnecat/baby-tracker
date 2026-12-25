package fr.candelaresi.serelina.ui.platform

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.theme.ThemeMode

/**
 * L'image que le système montre pendant qu'il rouvre l'app. Sur iPhone, c'est l'écran tel qu'on l'a quitté : après une
 * longue absence, il passerait juste avant la fleur. L'app le remplace donc, une fois quittée, par la fleur immobile.
 */
@Stable
internal class ReopeningImage {
    /** Les couleurs de la fleur, si on rouvrait l'app maintenant. `null` : garder l'écran tel quel. */
    var theme: () -> ThemeMode? = { null }

    /** La fleur immobile est posée sur l'app : la vraie apparaît dessous sans fondu, et attend pour tourner. */
    var shown by mutableStateOf(false)
}
