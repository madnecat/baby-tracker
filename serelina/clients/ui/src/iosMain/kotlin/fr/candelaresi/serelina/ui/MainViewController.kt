package fr.candelaresi.serelina.ui

import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import fr.candelaresi.serelina.ui.opening.IosReopening
import fr.candelaresi.serelina.ui.platform.iosPlatform
import platform.UIKit.UIViewController

/**
 * L'écran que le projet Xcode affiche. Vu depuis Swift : `MainViewControllerKt.MainViewController(onLightTopIcons:)`.
 *
 * [onLightTopIcons] : vrai quand l'heure et la batterie doivent être claires.
 */
@Suppress("FunctionName") // Une majuscule, comme un constructeur : l'usage pour ce point d'entrée.
fun MainViewController(onLightTopIcons: (Boolean) -> Unit): UIViewController {
    val platform = iosPlatform()
    // `DoNothing` : nos écrans évitent eux-mêmes le clavier ; iOS les pousserait une seconde fois.
    val screen = ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) { SerelinaApp(platform, onSystemBars = { onLightTopIcons(it.lightTopIcons) }) }
    platform.reopening?.let { IosReopening(it, screen).follow() }
    return screen
}
