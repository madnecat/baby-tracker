package fr.candelaresi.serelina.ui

import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.platform.iosPlatform
import platform.UIKit.UIViewController

/**
 * L'écran que le projet Xcode affiche. Vu depuis Swift : `MainViewControllerKt.MainViewController(links:onLightTopIcons:)`.
 *
 * [links] : où l'app Swift dépose les liens que lui donne iOS.
 * [onLightTopIcons] : vrai quand l'heure et la batterie doivent être claires.
 */
@Suppress("FunctionName") // Une majuscule, comme un constructeur : l'usage pour ce point d'entrée.
fun MainViewController(links: ReceivedLinks, onLightTopIcons: (Boolean) -> Unit): UIViewController {
    val platform = iosPlatform(links)
    // `DoNothing` : nos écrans évitent eux-mêmes le clavier ; iOS les pousserait une seconde fois.
    return ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) { SerelinaApp(platform, onSystemBars = { onLightTopIcons(it.lightTopIcons) }) }
}
