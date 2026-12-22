// Compose déprécie `value`/`onValueChange` au profit de `TextFieldState`. Gardé ici pour que l'écran reste le seul
// détenteur du texte, comme un `@bind-Value` de Blazor ; à revoir avec les formulaires.
@file:Suppress("DEPRECATION")

package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes

/**
 * Un champ d'une ligne, son libellé au-dessus et, s'il y a lieu, son erreur dessous.
 *
 * [error] : seulement pour une erreur qui bloque la saisie (design-system.md, § 1).
 * [trailing] : au bout du champ, par exemple « voir le mot de passe ».
 */
@Composable
internal fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    password: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Serelina.colors
    val inset = Serelina.surface.inset
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val lineColor = when {
        error != null -> colors.alert
        focused -> colors.text
        else -> colors.line
    }
    // Un contour se dessine sans prendre de place : le texte ne bouge pas quand il s'épaissit.
    val lineWidth = if (error != null || focused) Sizes.focusLine else Sizes.hairline

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Le champ porte déjà ce libellé pour le lecteur d'écran.
        Text(label, Modifier.clearAndSetSemantics {}, color = colors.text2, style = Serelina.type.label)
        BasicTextField(
            value,
            onValueChange,
            Modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (error != null) error(error)
            },
            enabled = enabled,
            textStyle = Serelina.type.body.copy(color = if (enabled) colors.text else colors.text3),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = true,
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            interactionSource = interactions,
            cursorBrush = SolidColor(colors.text),
            decorationBox = { input ->
                Row(
                    Modifier
                        .heightIn(min = Sizes.touch)
                        .clip(Shapes.field)
                        .background(inset)
                        .border(lineWidth, lineColor, Shapes.field)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, color = colors.text3, style = Serelina.type.body, maxLines = 1)
                        }
                        input()
                    }
                    trailing?.invoke()
                }
            },
        )
        if (error != null) FieldError(error)
    }
}

@Composable
private fun FieldError(message: String) = Row(
    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(Res.drawable.ic_circle_alert, label = null, size = 16.dp, color = Serelina.colors.alert)
    Text(message, color = Serelina.colors.alertText, style = Serelina.type.label)
}
