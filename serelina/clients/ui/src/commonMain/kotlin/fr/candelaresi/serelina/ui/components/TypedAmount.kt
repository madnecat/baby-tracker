package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import io.ktor.client.call.body
import kotlinx.coroutines.flow.drop

/** Les chiffres et une seule virgule : 9 caractères suffisent à toutes les quantités. */
private const val MAX_LENGTH = 9

/**
 * Ce que devient une frappe, pour que le nombre affiché soit toujours celui qui s'enregistre. [fits] : faux si c'est trop
 * grand, et la touche est refusée. [read] : prend la valeur ; faux si le nombre n'est pas fini (vide, « 0, »).
 * [onComplete] : le dit à la feuille, qui attend un nombre complet pour enregistrer.
 */
internal class Typing(val fits: (String) -> Boolean, val onComplete: (Boolean) -> Unit, val read: (String) -> Boolean)

/** Un nombre qu'on peut aussi taper, et son unité. Le trait en pointillés dit qu'il se touche. */
@Composable
internal fun TypedAmount(value: String, unit: String, label: String, typing: Typing, modifier: Modifier = Modifier) {
    val field = rememberTextFieldState(value)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val currentTyping by rememberUpdatedState(typing)
    // Les boutons ont changé la valeur : le champ la suit, sauf pendant qu'on y tape.
    LaunchedEffect(value, focused) {
        if (focused) return@LaunchedEffect
        if (field.text.toString() != value) field.setTextAndPlaceCursorAtEnd(value)
        currentTyping.onComplete(true)
    }
    // Fermée pendant la frappe (la feuille replie ce champ) : la valeur d'avant reste.
    DisposableEffect(Unit) { onDispose { currentTyping.onComplete(true) } }
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        // Le premier chiffre tapé remplace l'ancienne valeur, ou le tiret d'une quantité vide.
        if (field.text.none { it.isDigit() }) field.clearText() else field.edit { selectAll() }
        snapshotFlow { field.text.toString() }.drop(1).collect { currentTyping.onComplete(currentTyping.read(it)) }
    }
    val focus = LocalFocusManager.current
    val colors = Serelina.colors
    val line = if (focused) colors.text else colors.text2
    Row(modifier, Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            field,
            Modifier.alignByBaseline().width(IntrinsicSize.Min).widthIn(min = 28.dp).semantics { contentDescription = "$label, $unit" }.drawBehind {
                val y = size.height - 1.dp.toPx()
                val dots = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())).takeIf { !focused }
                drawLine(line, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dots)
            },
            inputTransformation = remember { Digits { currentTyping.fits(it) } },
            textStyle = Serelina.type.wheelValue.copy(color = colors.text, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            onKeyboardAction = { focus.clearFocus() },
            lineLimits = TextFieldLineLimits.SingleLine,
            interactionSource = interactions,
            cursorBrush = SolidColor(colors.text),
        )
        Text(unit, Modifier.alignByBaseline(), color = colors.text2, style = Serelina.type.title.copy(fontWeight = Serelina.type.body.fontWeight))
    }
}

/** Refuse toute autre touche, collée ou tapée : le clavier des chiffres en propose parfois d'autres. [fits] : voir [Typing]. */
private class Digits(private val fits: (String) -> Boolean) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence()
        if (text.length > MAX_LENGTH || text.count { it == ',' || it == '.' } > 1 || text.any { it !in "0123456789,." } || text.any { it.isDigit() } && !fits("$text")) revertAllChanges()
    }
}
