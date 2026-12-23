package fr.candelaresi.serelina.ui.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_title
import fr.candelaresi.serelina.ui.resources.features_title
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.invite_title
import fr.candelaresi.serelina.ui.resources.step_account
import fr.candelaresi.serelina.ui.resources.step_progress
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.BrandColors.Cream
import fr.candelaresi.serelina.ui.theme.BrandColors.Indigo
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.client.call.body
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Les étapes des premiers pas, dans l'ordre (planches H10.13 et H10.22). */
internal enum class FlowStep(val label: StringResource) {
    Account(Res.string.step_account),
    Child(Res.string.child_title),
    Features(Res.string.features_title),
    Invite(Res.string.invite_title),
}

/** Sur une fenêtre moyenne : une barre par étape, et « Étape 2 sur 4 · L'enfant ». */
@Composable
internal fun StepProgress(step: FlowStep) = Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        FlowStep.entries.forEach {
            val color = if (it <= step) Serelina.colors.primary else Serelina.colors.line
            Box(Modifier.weight(1f).height(5.dp).background(color, Shapes.pill))
        }
    }
    Text(
        stringResource(Res.string.step_progress, step.ordinal + 1, FlowStep.entries.size, stringResource(step.label)),
        color = Serelina.colors.text2,
        style = Serelina.type.label,
    )
}

/** Sur une grande fenêtre : la liste des étapes, sur le dégradé de marque. */
@Composable
internal fun StepList(current: FlowStep) = Column(Modifier.widthIn(max = 280.dp).fillMaxWidth(), Arrangement.spacedBy(Space.xl)) {
    FlowStep.entries.forEach { step ->
        Row(
            Modifier.semantics(mergeDescendants = true) { selected = step == current },
            Arrangement.spacedBy(Space.m),
            Alignment.CenterVertically,
        ) {
            StepMark(done = step < current, reached = step <= current)
            Text(
                stringResource(step.label),
                color = if (step <= current) BrandColors.Cream else BrandColors.Cream.copy(alpha = UPCOMING),
                style = if (step == current) Serelina.type.button else Serelina.type.body,
            )
        }
    }
}

private const val UPCOMING = 0.8f

@Composable
private fun StepMark(done: Boolean, reached: Boolean) = Box(
    Modifier.size(28.dp).then(
        if (done) Modifier.background(BrandColors.Cream, Shapes.pill)
        else Modifier.border(Sizes.buttonLine, BrandColors.Cream.copy(alpha = if (reached) 1f else UPCOMING), Shapes.pill),
    ),
    Alignment.Center,
) { if (done) Icon(Res.drawable.ic_check, label = null, size = Sizes.iconSmall, color = BrandColors.Indigo) }
