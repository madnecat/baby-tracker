package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.ui.medication.doses
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.weekday
import fr.candelaresi.serelina.ui.trends.TrendData
import fr.candelaresi.serelina.ui.units.temperatureText
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.plus

/** Ce que montre le graphique : les dernières 48 heures. */
internal val TemperaturePeriod = 48.hours

/** Une température ([tenthsC]), ou une prise de médicament ([dose] : son nom). */
@Immutable
internal class TemperatureMark(val at: Instant, val tenthsC: Int?, val dose: String?)

/** Tout ce qu'a noté [data], dans l'ordre. Ce qui est sorti de la période depuis la réponse n'y est plus. */
internal fun temperatureMarks(data: TrendData, now: Instant): List<TemperatureMark> {
    val temperatures = data.points.map { TemperatureMark(Instant.parse(it.at), it.value?.toInt(), null) }
    val doses = data.doses.map { TemperatureMark(Instant.parse(it.at), null, it.label.orEmpty()) }
    return (temperatures + doses).filter { it.at >= now - TemperaturePeriod }.sortedBy { it.at }
}

/** « 38,1 °C », et quand. */
@Composable
internal fun bubbleOf(mark: TemperatureMark): BubbleText {
    val time = LocalHouseholdClock.current.local(mark.at)
    return BubbleText(mark.tenthsC?.let { temperatureText(it) } ?: mark.dose.orEmpty(), weekday(time.date) + " " + listTime(time.time))
}
