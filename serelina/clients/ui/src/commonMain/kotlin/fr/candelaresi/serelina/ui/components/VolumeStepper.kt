package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.unit_ml
import fr.candelaresi.serelina.ui.resources.unit_oz
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.Units
import fr.candelaresi.serelina.ui.units.decimalOf
import fr.candelaresi.serelina.ui.units.mlOfOunceTenths
import fr.candelaresi.serelina.ui.units.ounceTenths
import fr.candelaresi.serelina.ui.units.tenthsText
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Le pas des boutons : 10 ml, ou une demi-once. */
private const val STEP_ML = 10
private const val STEP_OUNCE_TENTHS = 5

/** Un volume à régler, dans l'unité du compte. [ml] : toujours en ml, comme au serveur. [onComplete] : voir [Typing]. */
@Composable
internal fun VolumeStepper(ml: Int, range: IntRange, label: String, onComplete: (Boolean) -> Unit, onChange: (Int) -> Unit) {
    val separator = stringResource(Res.string.decimal_separator)
    val metric = LocalUnits.current == Units.Metric
    val step = if (metric) STEP_ML else STEP_OUNCE_TENTHS
    // Dans l'unité affichée, pour que « +0,5 » ajoute exactement ce qui est écrit.
    val shown = if (metric) ml else ounceTenths(ml)
    fun change(value: Int) = onChange((if (metric) value else mlOfOunceTenths(value)).coerceIn(range))
    fun mlOf(typed: String) = decimalOf(typed)?.let { if (metric) it.roundToInt() else mlOfOunceTenths((it * 10).roundToInt()) }
    Stepper(
        if (metric) "$ml" else tenthsText(shown, separator, trimZero = true),
        stringResource(if (metric) Res.string.unit_ml else Res.string.unit_oz),
        if (metric) "$step" else tenthsText(step, separator),
        label,
        { change(shown - step) },
        { change(shown + step) },
        canDecrease = shown > step,
        canIncrease = ml < range.last,
        typing = Typing(fits = { (mlOf(it) ?: 0) <= range.last }, onComplete) { typed ->
            val read = mlOf(typed)?.takeIf { it in range }
            read?.let(onChange)
            read != null
        },
    )
}
