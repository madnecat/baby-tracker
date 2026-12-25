package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.temperature_measure
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.Units
import fr.candelaresi.serelina.ui.units.fahrenheitTenths
import fr.candelaresi.serelina.ui.units.tenthsText
import org.jetbrains.compose.resources.stringResource

/** Ce que le serveur accepte, en dixièmes de °C. */
internal val Temperatures = (300..450).toList()

/** La roue d'un thermomètre, dans l'unité du compte. [tenths] : toujours en dixièmes de °C, comme au serveur. */
@Composable
internal fun TemperatureWheel(tenths: Int, onChange: (Int) -> Unit) {
    val metric = LocalUnits.current == Units.Metric
    val separator = stringResource(Res.string.decimal_separator)
    val labels = remember(metric, separator) { Temperatures.map { tenthsText(if (metric) it else fahrenheitTenths(it), separator) } }
    Wheel(
        labels,
        tenths - Temperatures.first(),
        { onChange(Temperatures[it]) },
        stringResource(Res.string.temperature_measure),
        unit = if (metric) "°C" else "°F",
        large = true,
    )
}
