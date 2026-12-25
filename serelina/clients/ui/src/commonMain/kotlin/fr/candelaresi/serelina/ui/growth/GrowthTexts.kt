package fr.candelaresi.serelina.ui.growth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.growth_head_value
import fr.candelaresi.serelina.ui.resources.growth_latest
import fr.candelaresi.serelina.ui.resources.growth_none
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.shortDate
import fr.candelaresi.serelina.ui.trends.Headline
import fr.candelaresi.serelina.ui.units.lengthText
import fr.candelaresi.serelina.ui.units.weightText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** « 5,9 kg · 60 cm · tête 40 cm » : tout ce qui a été mesuré ce jour-là. */
@Composable
internal fun valuesText(measurement: GrowthMeasurementResponse): String = listOfNotNull(
    measurement.weightG?.let { weightText(it) },
    measurement.lengthMm?.let { lengthText(it) },
    measurement.headCircumferenceMm?.let { stringResource(Res.string.growth_head_value, lengthText(it)) },
).joinToString(SEPARATOR)

/** « 2 déc. », et l'année quand ce n'est pas celle-ci. */
@Composable
internal fun measureDay(date: LocalDate, today: LocalDate = LocalHouseholdClock.current.today()): String = if (date.year == today.year) dayAndMonth(date) else shortDate(date)

/** Le chiffre de la croissance dans la liste des Tendances. */
@Composable
internal fun growthHeadline(session: GrowthSession): Headline {
    val growth by session.reader.growth.collectAsState()
    val latest = growth.value?.measurements?.lastOrNull()
    if (latest == null) return Headline(null, if (growth.value == null) "" else stringResource(Res.string.growth_none))
    return Headline(valuesText(latest), stringResource(Res.string.growth_latest, measureDay(latest.date)))
}
