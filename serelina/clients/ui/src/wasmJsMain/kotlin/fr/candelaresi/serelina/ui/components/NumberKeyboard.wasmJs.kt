package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable

@Composable
internal actual fun numberKeyboard(onDone: () -> Unit): KeyboardOptions = PlainNumberKeyboard
