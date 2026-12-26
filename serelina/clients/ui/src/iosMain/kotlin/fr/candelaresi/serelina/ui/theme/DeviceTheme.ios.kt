package fr.candelaresi.serelina.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import platform.UIKit.UIScreen
import platform.UIKit.UIUserInterfaceStyle

/**
 * Lu sur l'écran du téléphone, et pas par `isSystemInDarkTheme` : la fenêtre de l'app a son propre thème, imposé par
 * `SerelinaApp.swift` pour colorer l'heure et la batterie. L'écran ne prévient pas quand il change : relu au retour dans
 * l'app (après le centre de contrôle ou les Réglages), et chaque minute pour l'iPhone qui passe seul en sombre le soir.
 */
@Composable
internal actual fun deviceInDarkTheme(): Boolean {
    var dark by remember { mutableStateOf(isScreenDark()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                dark = isScreenDark()
                delay(1.minutes)
            }
        }
    }
    return dark
}

private fun isScreenDark() = UIScreen.mainScreen.traitCollection.userInterfaceStyle == UIUserInterfaceStyle.UIUserInterfaceStyleDark
