package fr.candelaresi.serelina.ui

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** L'écran que le projet Xcode affiche. Vu depuis Swift : `MainViewControllerKt.MainViewController()`. */
@Suppress("FunctionName") // Une majuscule, comme un constructeur : l'usage pour ce point d'entrée.
fun MainViewController(): UIViewController = ComposeUIViewController { SerelinaApp() }
