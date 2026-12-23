package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_decrease
import fr.candelaresi.serelina.ui.resources.action_increase
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Une quantité à régler sans clavier : « −10 · 120 ml · +10 ».
 *
 * Le composant n'écrit que ce qu'on lui donne : [value] et [step] arrivent déjà mis en forme selon la langue. Le pas
 * est écrit sur les boutons, comme sur toutes les feuilles. [label] nomme la quantité pour le lecteur d'écran.
 *
 * [onType] : toucher le nombre ouvre le clavier des chiffres (souligné en pointillés). Reçoit ce qui est tapé, à chaque
 * touche ; sans lui, seuls les boutons changent la valeur.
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
    onType: ((String) -> Unit)? = null,
) {
    // Un appui sur − ou + termine la frappe, s'il y en avait une.
    val focus = LocalFocusManager.current
    fun ending(action: () -> Unit) = { focus.clearFocus(); action() }
    val decrease = @Composable { StepButton("−$step", Res.string.action_decrease, label, ending(onDecrease), canDecrease) }
    val increase = @Composable { StepButton("+$step", Res.string.action_increase, label, ending(onIncrease), canIncrease) }
    val amount = @Composable {
        if (onType != null) TypedAmount(value, unit, label, onType)
        else ValueWithUnit(
            value,
            unit,
            Serelina.type.wheelValue,
            Serelina.type.title,
            // Annonce la nouvelle valeur après un appui : sans ça, le lecteur d'écran ne dirait rien.
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (isLargeText) {
        // La valeur ne tiendrait plus entre les deux boutons.
        Column(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s), Alignment.CenterHorizontally) {
            amount()
            EqualRow {
                decrease()
                increase()
            }
        }
    } else {
        Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            decrease()
            amount()
            increase()
        }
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
