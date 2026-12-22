package fr.candelaresi.serelina.android

import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.candelaresi.serelina.ui.SerelinaApp
import fr.candelaresi.serelina.ui.SystemBars

/** L'unique fenêtre de l'app Android. Tout ce qu'elle affiche est dans clients/ui. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Avant le premier affichage : les icônes de l'écran de bienvenue.
        drawUnderBars(SystemBars(lightTopIcons = true, lightBottomIcons = false))
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        setContent { SerelinaApp(testBuild = debuggable, onSystemBars = ::drawUnderBars) }
    }

    /** Dessine sous les barres du système, avec des icônes lisibles sur l'écran affiché. */
    private fun drawUnderBars(bars: SystemBars) = enableEdgeToEdge(
        statusBarStyle = barStyle(bars.lightTopIcons),
        navigationBarStyle = barStyle(bars.lightBottomIcons),
    )

    private fun barStyle(lightIcons: Boolean) =
        if (lightIcons) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
}
