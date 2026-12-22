package fr.candelaresi.serelina.ui

import androidx.compose.ui.window.ComposeUIViewController
import kotlin.experimental.ExperimentalNativeApi
import platform.UIKit.UIViewController

/**
 * L'écran que le projet Xcode affiche. Vu depuis Swift : `MainViewControllerKt.MainViewController(onLightTopIcons:)`.
 *
 * [onLightTopIcons] : vrai quand l'heure et la batterie doivent être claires.
 */
@OptIn(ExperimentalNativeApi::class)
@Suppress("FunctionName") // Une majuscule, comme un constructeur : l'usage pour ce point d'entrée.
fun MainViewController(onLightTopIcons: (Boolean) -> Unit): UIViewController = ComposeUIViewController {
    SerelinaApp(
        // Vrai quand Xcode compile en Debug.
        testBuild = Platform.isDebugBinary,
        onSystemBars = { onLightTopIcons(it.lightTopIcons) },
    )
}
