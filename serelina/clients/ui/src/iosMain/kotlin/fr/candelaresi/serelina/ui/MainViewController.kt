package fr.candelaresi.serelina.ui

import androidx.compose.ui.window.ComposeUIViewController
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
    return ComposeUIViewController { SerelinaApp(platform, onSystemBars = { onLightTopIcons(it.lightTopIcons) }) }
}
