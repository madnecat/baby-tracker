package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes

/**
 * Un champ d'une ligne, son libellé au-dessus et, s'il y a lieu, son erreur dessous.
 *
 * [state] contient le texte et le curseur (`rememberTextFieldState()`), comme un modèle lié par `@bind` dans Blazor.
 * [error] : seulement pour une erreur qui bloque la saisie (design-system.md, § 1).
 * [password] : cache le texte et prend le clavier des mots de passe, qui ne suggère ni ne retient rien. Pour
 * « Afficher », passer [revealed] à vrai : le champ garde le focus et le clavier reste ouvert.
 * [content] : ce que contient le champ (`ContentType.EmailAddress`…), pour que le téléphone propose de le remplir.
 * [trailing] : au bout du champ, par exemple « Afficher ».
 *
 * La touche de validation du clavier le ferme toujours, puis appelle [onKeyboardAction] : même si l'envoi n'est pas encore
 * possible, on voit ce qu'il reste à remplir. « Suivant » passe au champ d'après.
 */
@Composable
internal fun TextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    password: Boolean = false,
    revealed: Boolean = false,
    content: ContentType? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Serelina.colors
    val interactions = remember { MutableInteractionSource() }
    val field = Modifier.fillMaxWidth().semantics {
        if (fieldNamedByDescription) contentDescription = label
        if (error != null) error(error)
        if (content != null) contentType = content
    }
    val focus = LocalFocusManager.current
    val validate = KeyboardActionHandler { default ->
        if (keyboardOptions.imeAction != ImeAction.Next) focus.clearFocus()
        if (onKeyboardAction != null) onKeyboardAction.onKeyboardAction(default) else default()
    }
    val style = Serelina.type.body.copy(color = if (enabled) colors.text else colors.text3)
    val cursor = SolidColor(colors.text)
    val frame = TextFieldDecorator { input ->
        // Le libellé est dans le champ : le lecteur d'écran lit les deux ensemble, et le toucher ouvre le clavier.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(label)
            FieldFrame(interactions, error != null, placeholder.takeIf { state.text.isEmpty() }, trailing, input)
        }
    }

    Column(modifier.typingField(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (password) {
            BasicSecureTextField(
                state,
                field,
                enabled = enabled,
                textStyle = style,
                keyboardOptions = keyboardOptions.copy(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                textObfuscationMode = if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.System,
                onKeyboardAction = validate,
                interactionSource = interactions,
                cursorBrush = cursor,
                decorator = frame,
            )
        } else {
            BasicTextField(
                state,
                field,
                enabled = enabled,
                textStyle = style,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = validate,
                lineLimits = TextFieldLineLimits.SingleLine,
                interactionSource = interactions,
                cursorBrush = cursor,
                decorator = frame,
            )
        }
        // Garde le texte pendant que l'erreur s'en va.
        var lastError by remember { mutableStateOf("") }
        if (error != null) lastError = error
        AnimatedVisibility(error != null, enter = Appear, exit = Disappear) { FieldError(lastError) }
    }
}

@Composable
private fun FieldLabel(label: String) = Text(
    label,
    // Déjà porté par le champ : ne pas le dire deux fois.
    if (fieldNamedByDescription) Modifier.clearAndSetSemantics {} else Modifier,
    color = Serelina.colors.text2,
    style = Serelina.type.label,
)

/** Le cadre autour de la saisie : fond, contour selon l'état, texte d'exemple. */
@Composable
private fun FieldFrame(
    interactions: InteractionSource,
    hasError: Boolean,
    placeholder: String?,
    trailing: (@Composable () -> Unit)?,
    input: @Composable () -> Unit,
) {
    val colors = Serelina.colors
    val focused by interactions.collectIsFocusedAsState()
    val lineColor = when {
        hasError -> colors.alert
        focused -> colors.text
        else -> colors.line
    }
    // Un contour se dessine sans prendre de place : le texte ne bouge pas quand il s'épaissit.
    val lineWidth = if (hasError || focused) Sizes.focusLine else Sizes.hairline
    Row(
        Modifier
            .heightIn(min = Sizes.touch)
            .clip(Shapes.field)
            .background(Serelina.surface.inset)
            .border(lineWidth, lineColor, Shapes.field)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (placeholder != null) Text(placeholder, color = colors.text3, style = Serelina.type.body, maxLines = 1)
            input()
        }
        trailing?.invoke()
    }
}

@Composable
private fun FieldError(message: String) = Row(
    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(Res.drawable.ic_circle_alert, label = null, size = Sizes.iconSmall, color = Serelina.colors.alert)
    Text(message, color = Serelina.colors.alertText, style = Serelina.type.label)
}
