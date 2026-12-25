package fr.candelaresi.serelina.ui.opening

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

// Le dessin des fichiers SVG du symbole, dans leur carré de 100. À part : l'iPhone le redessine sans Compose, pour l'image
// qu'il montre en rouvrant l'app.

internal val SymbolSize = 132.dp

/** Un ovale posé en haut du carré, puis tourné de [degrees] autour du centre. */
internal class Oval(val bounds: Rect, val degrees: Float, val alpha: Float = 1f)

private const val DOTS = 12
private const val PETALS = 5

/** Du plus petit au plus gros, du plus pâle au plus vif. */
internal val Dots = List(DOTS) {
    val growth = it / (DOTS - 1f)
    Oval(Rect(center = Offset(50f, 15f), radius = 2.2f + 5f * growth), degrees = it * 360f / DOTS, alpha = 0.3f + 0.7f * growth)
}

internal val Petals = List(PETALS) { Oval(Rect(Offset(42.6f, 30.5f), Size(14.8f, 19f)), degrees = it * 360f / PETALS) }
