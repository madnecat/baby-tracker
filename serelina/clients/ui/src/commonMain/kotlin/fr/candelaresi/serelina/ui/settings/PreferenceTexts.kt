package fr.candelaresi.serelina.ui.settings

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.appearance_auto
import fr.candelaresi.serelina.ui.resources.appearance_dark
import fr.candelaresi.serelina.ui.resources.appearance_light
import fr.candelaresi.serelina.ui.resources.settings_choice_back
import fr.candelaresi.serelina.ui.resources.units_imperial
import fr.candelaresi.serelina.ui.resources.units_metric
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.units.Units
import org.jetbrains.compose.resources.stringResource

internal val Units.label
    get() = when (this) {
        Units.Metric -> Res.string.units_metric
        Units.Imperial -> Res.string.units_imperial
    }

internal val ThemeChoice.label
    get() = when (this) {
        ThemeChoice.Light -> Res.string.appearance_light
        ThemeChoice.Dark -> Res.string.appearance_dark
        ThemeChoice.Auto -> Res.string.appearance_auto
    }

/** Un choix qui n'est pas passé : il est déjà revenu en arrière. */
@Composable
internal fun PreferenceNote(problem: ApiProblem?) = Appearing(problem) {
    if (it == ApiProblem.Unreachable) ProblemNote(stringResource(Res.string.settings_choice_back)) else RefusedNote(it)
}
