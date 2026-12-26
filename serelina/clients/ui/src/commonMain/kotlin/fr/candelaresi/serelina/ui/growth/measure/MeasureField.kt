package fr.candelaresi.serelina.ui.growth.measure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Stepper
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.Typing
import fr.candelaresi.serelina.ui.growth.MeasureKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.growth_step_g
import fr.candelaresi.serelina.ui.resources.measure_remove_value
import fr.candelaresi.serelina.ui.resources.unit_cm
import fr.candelaresi.serelina.ui.resources.unit_in
import fr.candelaresi.serelina.ui.resources.unit_kg
import fr.candelaresi.serelina.ui.resources.unit_lb
import fr.candelaresi.serelina.ui.resources.unit_oz
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.POUND_OUNCE_TENTHS
import fr.candelaresi.serelina.ui.units.Units
import fr.candelaresi.serelina.ui.units.decimalOf
import fr.candelaresi.serelina.ui.units.gramsOfOunceTenths
import fr.candelaresi.serelina.ui.units.inchTenths
import fr.candelaresi.serelina.ui.units.kilogramsText
import fr.candelaresi.serelina.ui.units.mmOfInchTenths
import fr.candelaresi.serelina.ui.units.ounceTenthsOfGrams
import fr.candelaresi.serelina.ui.units.tenthsText
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Le pas des boutons : 10 g ou une once, un demi-centimètre ou deux dixièmes de pouce. */
private const val STEP_G = 10
private const val STEP_OUNCE_TENTHS = 10
private const val STEP_MM = 5
private const val STEP_INCH_TENTHS = 2

/**
 * Une valeur à régler ou à taper, dans l'unité du compte. [value] : `null` tant qu'on n'y touche pas, [start] s'affiche alors.
 * [onRemove] : ne plus la noter. [onComplete] : voir [Typing].
 */
@Composable
internal fun MeasureField(
    kind: MeasureKind,
    value: Int?,
    start: Int,
    onRemove: (() -> Unit)?,
    onComplete: (Boolean) -> Unit,
    onChange: (Int) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    val label = stringResource(kind.label)
    if (onRemove == null) GroupName(label) else Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        GroupName(label)
        val remove = stringResource(Res.string.measure_remove_value)
        TextAction(remove, onRemove, Modifier.semantics { contentDescription = "$remove, $label" })
    }
    val shown = value ?: start
    val metric = LocalUnits.current == Units.Metric
    val change = { it: Int -> onChange(it.coerceIn(kind.range)) }
    when {
        kind != MeasureKind.Weight -> LengthStepper(shown, kind.range, label, metric, onComplete, change)
        metric -> KilogramStepper(shown, kind.range, label, onComplete, change)
        else -> PoundSteppers(shown, kind.range, label, onComplete, change)
    }
}

@Composable
private fun KilogramStepper(g: Int, range: IntRange, label: String, onComplete: (Boolean) -> Unit, onChange: (Int) -> Unit) = Stepper(
    kilogramsText(g, stringResource(Res.string.decimal_separator)),
    stringResource(Res.string.unit_kg),
    stringResource(Res.string.growth_step_g, "$STEP_G"),
    label,
    { onChange(g - STEP_G) },
    { onChange(g + STEP_G) },
    canDecrease = g > range.first,
    canIncrease = g < range.last,
    typing = typingOf(range, onComplete, onChange) { (it * 1000).roundToInt() },
)

/** Les livres et les onces, chacune sur sa ligne : « 11 lb 7 oz » ne se tape pas d'un trait. */
@Composable
private fun PoundSteppers(g: Int, range: IntRange, label: String, onComplete: (Boolean) -> Unit, onChange: (Int) -> Unit) {
    val total = ounceTenthsOfGrams(g)
    val pounds = total / POUND_OUNCE_TENTHS
    val ounces = total % POUND_OUNCE_TENTHS
    fun set(tenths: Int) = onChange(gramsOfOunceTenths(tenths))
    Stepper(
        "$pounds",
        stringResource(Res.string.unit_lb),
        "1",
        label,
        { set(total - POUND_OUNCE_TENTHS) },
        { set(total + POUND_OUNCE_TENTHS) },
        canDecrease = pounds > 0,
        canIncrease = g < range.last,
        typing = typingOf(range, onComplete, onChange) { gramsOfOunceTenths(it.toInt() * POUND_OUNCE_TENTHS + ounces) },
    )
    Stepper(
        tenthsText(ounces, stringResource(Res.string.decimal_separator), trimZero = true),
        stringResource(Res.string.unit_oz),
        "1",
        label,
        { set(total - STEP_OUNCE_TENTHS) },
        { set(total + STEP_OUNCE_TENTHS) },
        canDecrease = g > range.first,
        canIncrease = g < range.last,
        // Seize onces font une livre : elle se tape au-dessus.
        typing = typingOf(range, onComplete, onChange, below = POUND_OUNCE_TENTHS / 10) { gramsOfOunceTenths(pounds * POUND_OUNCE_TENTHS + (it * 10).roundToInt()) },
    )
}

@Composable
private fun LengthStepper(mm: Int, range: IntRange, label: String, metric: Boolean, onComplete: (Boolean) -> Unit, onChange: (Int) -> Unit) {
    val separator = stringResource(Res.string.decimal_separator)
    // En dixièmes de l'unité affichée : un millimètre, ou un dixième de pouce.
    val shown = if (metric) mm else inchTenths(mm)
    val step = if (metric) STEP_MM else STEP_INCH_TENTHS
    fun mmOf(tenths: Int) = if (metric) tenths else mmOfInchTenths(tenths)
    Stepper(
        tenthsText(shown, separator, trimZero = true),
        stringResource(if (metric) Res.string.unit_cm else Res.string.unit_in),
        tenthsText(step, separator),
        label,
        { onChange(mmOf(shown - step)) },
        { onChange(mmOf(shown + step)) },
        canDecrease = mm > range.first,
        canIncrease = mm < range.last,
        typing = typingOf(range, onComplete, onChange) { mmOf((it * 10).roundToInt()) },
    )
}

/** [toBase] : le nombre tapé, en grammes ou en millimètres. [below] : il reste plus petit. */
private fun typingOf(range: IntRange, onComplete: (Boolean) -> Unit, onChange: (Int) -> Unit, below: Int = Int.MAX_VALUE, toBase: (Double) -> Int) = Typing(
    fits = { typed -> (decimalOf(typed) ?: 0.0).let { it < below && toBase(it) <= range.last } },
    onComplete,
) { typed ->
    val read = decimalOf(typed)?.let(toBase)?.takeIf { it in range }
    read?.let(onChange)
    read != null
}
