package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Stepper
import fr.candelaresi.serelina.ui.components.Typing
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.units.Dose
import fr.candelaresi.serelina.ui.units.DoseUnit
import fr.candelaresi.serelina.ui.units.unitText
import org.jetbrains.compose.resources.stringResource

private const val EMPTY = "—"

/**
 * Une dose à régler ou à taper. [optional] : peut rester vide (« — »). Une dose qui a une valeur sur la fiche ne se vide
 * pas : le serveur y remettrait celle de la fiche. [onComplete] : voir [Typing].
 */
@Composable
internal fun DoseStepper(dose: Dose?, unit: String?, label: String, optional: Boolean, onComplete: (Boolean) -> Unit, onChange: (Dose?) -> Unit) {
    val step = DoseUnit.stepOf(unit)
    val separator = stringResource(Res.string.decimal_separator)
    val current = dose?.thousandths ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        GroupName(label)
        Stepper(
            dose?.text(separator) ?: EMPTY,
            unitText(unit, dose),
            step.text(separator),
            label,
            { onChange(Dose(current - step.thousandths).takeIf { it.thousandths > 0 }) },
            { onChange(Dose(current + step.thousandths)) },
            canDecrease = if (optional) dose != null else current > step.thousandths,
            typing = Typing(fits = Dose::fits, onComplete) { typed ->
                val read = Dose.parse(typed)
                if (read != null || optional) onChange(read)
                read != null || optional && typed.isEmpty()
            },
        )
    }
}
