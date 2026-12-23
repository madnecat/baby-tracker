package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

/** Le clavier des chiffres, avec de quoi le fermer. iOS : un « OK » au-dessus, car ce clavier n'a pas de touche pour valider. */
@Composable
internal expect fun numberKeyboard(onDone: () -> Unit): KeyboardOptions

/** Android et le web : leur clavier a déjà la touche. */
internal val PlainNumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
