package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.temperature_first
import fr.candelaresi.serelina.ui.resources.temperature_from_last
import fr.candelaresi.serelina.ui.resources.temperature_from_last_at
import fr.candelaresi.serelina.ui.resources.temperature_measure
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.Units
import fr.candelaresi.serelina.ui.units.fahrenheitTenths
import fr.candelaresi.serelina.ui.units.temperatureText
import fr.candelaresi.serelina.ui.units.tenthsText
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Ce que le serveur accepte, en dixièmes de °C. */
private val Temperatures = (300..450).toList()

/** Sans mesure notée : le milieu du thermomètre, et non une valeur à croire. */
private const val START_TENTHS = 370

/** « Température » (planche H2.18). [lastTenthsC] : la dernière mesure, [lastAt] : son heure, si Aujourd'hui la connaît. */
@Composable
internal fun TemperatureSheet(lastTenthsC: Int?, lastAt: Instant?, entries: EntryForm, close: () -> Unit) {
    val id = rememberEntryId()
    var tenths by rememberSaveable { mutableIntStateOf((lastTenthsC ?: START_TENTHS).coerceIn(Temperatures.first(), Temperatures.last())) }
    var moment by rememberMoment()
    OwnsSending(entries)
    ClosesOnSaved(entries, id, close)

    val metric = LocalUnits.current == Units.Metric
    val separator = stringResource(Res.string.decimal_separator)
    val labels = remember(metric, separator) { Temperatures.map { tenthsText(if (metric) it else fahrenheitTenths(it), separator) } }
    GroupName(stringResource(Res.string.temperature_measure))
    Wheel(
        labels,
        tenths - Temperatures.first(),
        { tenths = Temperatures[it] },
        stringResource(Res.string.temperature_measure),
        unit = if (metric) "°C" else "°F",
        large = true,
    )
    InfoNote(
        when {
            lastTenthsC == null -> stringResource(Res.string.temperature_first, temperatureText(START_TENTHS))
            lastAt != null -> stringResource(Res.string.temperature_from_last_at, temperatureText(lastTenthsC), agoText(lastAt, currentMinute()))
            else -> stringResource(Res.string.temperature_from_last, temperatureText(lastTenthsC))
        },
    )
    MomentPicker(moment, { moment = it })
    SaveButton(entries, { entries.save(EntryDraft.temperature(id, moment, tenths)) })
}
