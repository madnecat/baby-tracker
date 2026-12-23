package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.input.PlatformImeOptions
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIAction
import platform.UIKit.UIBarButtonItem
import platform.UIKit.UIToolbar

/** « OK » : le même mot dans les deux langues de l'app. */
private const val DONE = "OK"

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun numberKeyboard(onDone: () -> Unit): KeyboardOptions {
    val done by rememberUpdatedState(onDone)
    return remember {
        val bar = doneBar { done() }
        PlainNumberKeyboard.copy(platformImeOptions = PlatformImeOptions { inputAccessoryView(bar) })
    }
}

/** La barre d'iOS au-dessus du clavier, « OK » à droite. */
@OptIn(ExperimentalForeignApi::class)
private fun doneBar(onDone: () -> Unit): UIToolbar {
    // Une largeur de départ : à zéro, iOS se plaint de ses propres contraintes. Il l'étire ensuite au clavier.
    val bar = UIToolbar(CGRectMake(0.0, 0.0, 320.0, 44.0))
    val button = UIBarButtonItem(primaryAction = UIAction.actionWithTitle(DONE, image = null, identifier = null) { onDone() })
    bar.setItems(listOf(UIBarButtonItem.flexibleSpaceItem(), button))
    bar.sizeToFit()
    return bar
}
