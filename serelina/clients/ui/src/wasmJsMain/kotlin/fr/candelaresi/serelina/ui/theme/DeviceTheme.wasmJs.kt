package fr.candelaresi.serelina.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

@Composable
internal actual fun deviceInDarkTheme(): Boolean = isSystemInDarkTheme()
