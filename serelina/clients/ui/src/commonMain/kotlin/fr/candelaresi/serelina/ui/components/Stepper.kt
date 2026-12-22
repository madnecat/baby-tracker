package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_decrease
import fr.candelaresi.serelina.ui.resources.action_increase
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Une quantité à régler sans clavier : « −10 · 120 ml · +10 ».
 *
 * Le composant n'écrit que ce qu'on lui donne : [value] et [step] arrivent déjà mis en forme selon la langue. Le pas
 * est écrit sur les boutons, comme sur toutes les feuilles. [label] nomme la quantité pour le lecteur d'écran.
 */
@Composable
internal fun Stepper(
    value: String,
    unit: String,
    step: String,
    label: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    canDecrease: Boolean = true,
    canIncrease: Boolean = true,
) {
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        StepButton("−$step", Res.string.action_decrease, label, onDecrease, canDecrease)
        ValueWithUnit(
            value,
            unit,
            Serelina.type.wheelValue,
            Serelina.type.title,
            // Annonce la nouvelle valeur après un appui : sans ça, le lecteur d'écran ne dirait rien.
            Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite },
        )
        StepButton("+$step", Res.string.action_increase, label, onIncrease, canIncrease)
    }
}

@Composable
private fun StepButton(text: String, action: StringResource, label: String, onClick: () -> Unit, enabled: Boolean) {
    // « Augmenter, Volume, +10 » : « +10 » seul ne dirait pas de quoi il s'agit.
    val spoken = "${stringResource(action)}, $label, $text"
    SecondaryButton(
        text,
        onClick,
        Modifier.widthIn(min = 64.dp).semantics { contentDescription = spoken },
        ButtonSize.Step,
        enabled,
    )
}

/** Un nombre et son unité, sur la même ligne d'écriture. */
@Composable
internal fun ValueWithUnit(
    value: String,
    unit: String?,
    valueStyle: TextStyle,
    unitStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    Row(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
        Text(value, Modifier.alignByBaseline(), style = valueStyle)
        if (unit != null) {
            Text(
                unit,
                Modifier.alignByBaseline(),
                color = Serelina.colors.text2,
                style = unitStyle.copy(fontWeight = Serelina.type.body.fontWeight),
            )
        }
    }
}
