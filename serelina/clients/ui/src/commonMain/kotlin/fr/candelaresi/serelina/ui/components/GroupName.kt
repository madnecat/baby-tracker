package fr.candelaresi.serelina.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.theme.Serelina

/** Le nom d'un groupe de pastilles : « Naissance », « Sexe ». */
@Composable
internal fun GroupName(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, color = Serelina.colors.text2, style = Serelina.type.labelStrong)
