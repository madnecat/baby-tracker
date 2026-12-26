package fr.candelaresi.serelina.ui.contraction

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contraction_intensity
import fr.candelaresi.serelina.ui.resources.intensity_mild
import fr.candelaresi.serelina.ui.resources.intensity_moderate
import fr.candelaresi.serelina.ui.resources.intensity_strong
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Facultative, dite après coup (H8.3). [code] : la valeur de l'API. */
internal enum class Intensity(val code: String, val label: StringResource) {
    Mild("mild", Res.string.intensity_mild),
    Moderate("moderate", Res.string.intensity_moderate),
    Strong("strong", Res.string.intensity_strong),
    ;

    companion object {
        /** `null` : pas dite. */
        fun of(code: String?) = entries.find { it.code == code }
    }
}

/** Les pastilles d'intensité. Toucher celle déjà choisie la retire. */
@Composable
internal fun IntensityChips(selected: Intensity?, onSelect: (Intensity?) -> Unit) {
    GroupName(stringResource(Res.string.contraction_intensity))
    SingleChoiceChips(Intensity.entries.map { stringResource(it.label) }, selected?.ordinal, { index -> onSelect(Intensity.entries[index].takeIf { it != selected }) })
}
