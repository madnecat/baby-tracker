package fr.candelaresi.serelina.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.candelaresi.serelina.ui.SerelinaApp

/** L'unique fenêtre de l'app Android. Tout ce qu'elle affiche est dans clients/ui. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dessine sous les barres du système, avec des icônes claires : l'écran de bienvenue est toujours sombre.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { SerelinaApp() }
    }
}
