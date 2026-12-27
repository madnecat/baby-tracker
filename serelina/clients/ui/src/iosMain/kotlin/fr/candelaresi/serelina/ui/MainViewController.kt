package fr.candelaresi.serelina.ui

import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.lockscreen.LockScreen
import fr.candelaresi.serelina.ui.lockscreen.LockScreenPresses
import fr.candelaresi.serelina.ui.platform.iosPlatform
import platform.UIKit.UIViewController

/**
 * L'écran que le projet Xcode affiche. Vu depuis Swift : `MainViewControllerKt.MainViewController(links:lockScreen:onLightTopIcons:)`.
 *
 * [links] : où l'app Swift dépose les liens que lui donne iOS.
 * [lockScreen] : les minuteurs sur l'écran verrouillé ; `null` avant iOS 17.
 * [onLightTopIcons] : vrai quand l'heure et la batterie doivent être claires.
 */
@Suppress("FunctionName") // Une majuscule, comme un constructeur : l'usage pour ce point d'entrée.
fun MainViewController(links: ReceivedLinks, lockScreen: LockScreen?, onLightTopIcons: (Boolean) -> Unit): UIViewController {
    val platform = iosPlatform(lockScreen, links)
    // `DoNothing` : nos écrans évitent eux-mêmes le clavier ; iOS les pousserait une seconde fois.
    return ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) { SerelinaApp(platform, onSystemBars = { onLightTopIcons(it.lightTopIcons) }) }
}

/** Les boutons de l'écran verrouillé. iOS relance l'app sans écran pour un appui : ceci ne dépend donc pas de [MainViewController]. */
fun lockScreenPresses(lockScreen: LockScreen) = LockScreenPresses(iosPlatform(lockScreen))
