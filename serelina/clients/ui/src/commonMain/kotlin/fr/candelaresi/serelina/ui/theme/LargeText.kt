package fr.candelaresi.serelina.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

private const val LARGE_TEXT = 1.5f

/** Le téléphone affiche le texte en grand : ce qui était côte à côte passe l'un sous l'autre. */
internal val isLargeText: Boolean
    @Composable get() = LocalDensity.current.fontScale >= LARGE_TEXT
