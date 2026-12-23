package fr.candelaresi.serelina.ui.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.navigation.BackLine
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.navigation.overflowVertically
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_back
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.client.request.header
import org.jetbrains.compose.resources.stringResource

/** La colonne d'un formulaire sur une fenêtre large (planche H10.21). */
internal val FormWidth = 420.dp

/** L'action en haut à droite d'une étape : « Passer ». */
internal class FlowAction(val label: String, val onClick: () -> Unit)

/**
 * Le gabarit des écrans d'avant les onglets : compte, mot de passe oublié, invitation, premiers pas. `AppScreen` est
 * celui des onglets.
 *
 * Sur téléphone, le titre reste en haut et [footer] (les boutons) se pose en bas ; quand la place manque (clavier, grand
 * texte), il suit [content] dans le défilement. Plus large, tout est dans une colonne au milieu, et la marque prend la
 * gauche d'une grande fenêtre.
 *
 * [step] : l'étape des premiers pas, dont l'avancement s'affiche sur une fenêtre moyenne ou grande.
 */
@Composable
internal fun FlowScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    action: FlowAction? = null,
    step: FlowStep? = null,
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(Serelina.surface.background)) {
    when (WindowClass.of(maxWidth)) {
        WindowClass.Compact -> CompactFlow({ FlowHeader(title, onBack, action) }, footer, content)
        WindowClass.Medium -> CenteredFlow(onBack, Modifier.safeDrawingPadding()) {
            if (step != null) StepProgress(step)
            FlowHeader(title, onBack = null, action)
            content()
            FlowButtons(footer)
        }
        WindowClass.Large -> Row {
            BrandPanel(Modifier.weight(BRAND_SHARE).fillMaxHeight()) { if (step != null) StepList(step) }
            CenteredFlow(onBack, Modifier.weight(1 - BRAND_SHARE).windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)))) {
                FlowHeader(title, onBack = null, action)
                content()
                FlowButtons(footer)
            }
        }
    }
}

@Composable
private fun CompactFlow(
    header: @Composable () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 10.dp)) {
    Box(Modifier.padding(horizontal = Space.l).padding(bottom = Space.m)) { header() }
    BoxWithConstraints(Modifier.weight(1f)) {
        val visible = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = visible)
                .padding(horizontal = Space.l).padding(bottom = Space.m),
            Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = Space.xl), Arrangement.spacedBy(Space.m), content = content)
            FlowButtons(footer)
        }
    }
}

/** Une colonne au milieu de la place disponible, qui défile si elle est trop haute. Le retour reste dans le coin. */
@Composable
private fun CenteredFlow(onBack: (() -> Unit)?, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) =
    BoxWithConstraints(modifier.fillMaxSize()) {
        val visible = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = visible)
                // En haut, la place du retour : la colonne ne passe jamais dessous sans défiler.
                .padding(horizontal = Space.xl, vertical = Sizes.touch + Space.l),
            Arrangement.Center,
            Alignment.CenterHorizontally,
        ) { Column(Modifier.widthIn(max = FormWidth).fillMaxWidth(), Arrangement.spacedBy(Space.m), content = content) }
        if (onBack != null) {
            Box(Modifier.padding(start = Space.xl, top = Space.xl)) { BackLine(BackLink(stringResource(Res.string.flow_back), onBack)) }
        }
    }

/** Les boutons d'un écran, l'un sous l'autre. */
@Composable
private fun FlowButtons(footer: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(Space.m),
    Alignment.CenterHorizontally,
    content = footer,
)

/** Une ligne de titre. L'action à côté déborde : elle ne doit pas la décaler. */
private val TitleHeight = 40.dp

@Composable
private fun FlowHeader(title: String, onBack: (() -> Unit)?, action: FlowAction?) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    if (onBack != null) BackLine(BackLink(stringResource(Res.string.flow_back), onBack))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = Serelina.type.screenTitle)
        if (action != null) {
            // Décalée de sa marge : le mot s'aligne sur le bord, la cible garde ses 48.
            TextAction(action.label, action.onClick, Modifier.overflowVertically(TitleHeight).offset(x = Space.s, y = 2.dp))
        }
    }
}
