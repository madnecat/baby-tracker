package fr.candelaresi.serelina.ui.flow

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.components.Appear
import fr.candelaresi.serelina.ui.components.Disappear
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.client.call.body
import org.jetbrains.compose.resources.DrawableResource

/** La phrase sous le titre d'un écran. */
@Composable
internal fun FlowIntro(text: String) = Text(text, color = Serelina.colors.text2, style = Serelina.type.body)

/**
 * Un message au milieu de l'écran : une icône dans un rond, la phrase importante, et une précision dessous
 * (planches H7.2 bis, H7.12, H7.14, H7.15).
 */
@Composable
internal fun FlowMessage(icon: DrawableResource, text: AnnotatedString, detail: String? = null) = Column(
    Modifier.fillMaxWidth().padding(top = 30.dp, bottom = Space.m),
    Arrangement.spacedBy(Space.m),
    Alignment.CenterHorizontally,
) {
    Box(Modifier.size(72.dp).border(Sizes.hairline, Serelina.colors.line, Shapes.pill), Alignment.Center) {
        Icon(icon, label = null, size = 32.dp)
    }
    Text(text, textAlign = TextAlign.Center, style = Serelina.type.body.copy(fontSize = 17.sp, lineHeight = 25.sp))
    if (detail != null) Text(detail, color = Serelina.colors.text2, textAlign = TextAlign.Center, style = Serelina.type.body)
}

/** [text] avec chaque valeur de [strong] en gras : une adresse, un prénom. */
internal fun emphasized(text: String, vararg strong: String): AnnotatedString = buildAnnotatedString {
    append(text)
    strong.filter { it.isNotEmpty() }.forEach { value ->
        val start = text.indexOf(value)
        if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + value.length)
    }
}

/** L'échec d'un envoi qui ne concerne pas un champ. Il pousse la suite en douceur, et le lecteur d'écran l'annonce. */
@Composable
internal fun ProblemNote(text: String, modifier: Modifier = Modifier) =
    AnimatedVisibility(remember { MutableTransitionState(false) }.apply { targetState = true }, modifier, Appear, Disappear) {
        InfoNote(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_circle_alert)
    }
