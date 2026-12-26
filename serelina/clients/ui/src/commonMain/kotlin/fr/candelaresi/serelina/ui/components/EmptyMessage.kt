package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.FormWidth
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

/** Un onglet vide : une icône pâle, un titre, une phrase, et [buttons] dessous. */
@Composable
internal fun EmptyMessage(
    icon: DrawableResource,
    title: String,
    text: String,
    buttons: @Composable ColumnScope.() -> Unit = {},
) = Column(
    Modifier.widthIn(max = FormWidth).fillMaxWidth().padding(horizontal = Space.m),
    Arrangement.spacedBy(14.dp),
    Alignment.CenterHorizontally,
) {
    Icon(icon, label = null, size = 40.dp, color = Serelina.colors.text3)
    Text(title, Modifier.semantics { heading() }, textAlign = TextAlign.Center, style = Serelina.type.sheetTitle)
    Text(text, color = Serelina.colors.text2, textAlign = TextAlign.Center, style = Serelina.type.body)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(10.dp), content = buttons)
}
