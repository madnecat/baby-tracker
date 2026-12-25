package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.journal.lane.AxisHour
import fr.candelaresi.serelina.ui.journal.lane.HourAxis
import fr.candelaresi.serelina.ui.journal.lane.drawDiamond
import fr.candelaresi.serelina.ui.medication.doses
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.days_short
import fr.candelaresi.serelina.ui.resources.trend_now
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.spokenTime
import fr.candelaresi.serelina.ui.time.weekday
import fr.candelaresi.serelina.ui.trends.TrendData
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.Units
import fr.candelaresi.serelina.ui.units.fahrenheitTenths
import fr.candelaresi.serelina.ui.units.temperatureText
import kotlin.math.abs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

private val Period = 48.hours

/** Au moins cette étendue, en dixièmes de °C : sinon, 0,2 °C de plus ressemblerait à une forte fièvre. */
private val Usual = 365..390

/** Une température ([tenthsC]), ou une prise de médicament ([dose] : son nom). */
@Immutable
internal class TemperatureMark(val at: Instant, val tenthsC: Int?, val dose: String?)

/** Tout ce qu'a noté [data], dans l'ordre. */
internal fun temperatureMarks(data: TrendData): List<TemperatureMark> =
    (data.points.map { TemperatureMark(Instant.parse(it.at), it.value?.toInt(), null) } + data.doses.map { TemperatureMark(Instant.parse(it.at), null, it.label.orEmpty()) })
        .sortedBy { it.at }

/** Les 48 dernières heures : les températures reliées, et un losange en bas par prise de médicament. Aucun seuil : c'est au médecin de juger. */
@Composable
internal fun TemperatureChart(marks: List<TemperatureMark>, now: Instant, height: Dp, modifier: Modifier = Modifier, touch: ChartTouch? = null) {
    val metric = LocalUnits.current == Units.Metric
    fun shown(tenthsC: Int) = if (metric) tenthsC else fahrenheitTenths(tenthsC)
    val values = marks.mapNotNull { it.tenthsC }
    val step = if (metric) 10 else 20
    val lowest = shown(minOf(values.minOrNull() ?: Usual.first, Usual.first)).floorDiv(step) * step
    val highest = -(-shown(maxOf(values.maxOrNull() ?: Usual.last, Usual.last))).floorDiv(step) * step
    val from = now - Period
    fun place(at: Instant) = ((at - from) / Period).toFloat()
    val colors = Serelina.colors
    val background = Serelina.surface.background
    val texts = rememberPlotText()
    val left = TextSpace
    val plotTouch = if (touch == null) Modifier else Modifier.chartTouch(touch, marks) { at -> nearest(marks.map { place(it.at) }, at) }
    Column(modifier, Arrangement.spacedBy(Space.xs)) {
        val touched = touch?.shown?.let(marks::getOrNull)
        val column = touched?.let { mark -> place(mark.at).let { (it - POINT_REACH).coerceAtLeast(0f)..(it + POINT_REACH).coerceAtMost(1f) } }
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.fillMaxWidth().height(height)) {
                val plot = Plot(size, 0f..1f, lowest.toFloat()..highest.toFloat(), left.toPx(), right = 0f)
                for (level in lowest..highest step step) drawLevel(plot, level.toFloat(), "${level / 10}", texts, colors.line)
            }
            Box(Modifier.padding(start = left)) {
                WithBubble(touched?.let { bubbleOf(it) }, column) {
                    Canvas(Modifier.fillMaxWidth().height(height).then(plotTouch)) {
                        val plot = Plot(size, 0f..1f, lowest.toFloat()..highest.toFloat(), 0f, 0f)
                        val measured = marks.filter { it.tenthsC != null }
                        drawMeasures(measured.map { plot.at(place(it.at), shown(it.tenthsC!!).toFloat()) }, colors.data.other, background, measured.indexOf(touched).takeIf { it >= 0 })
                        marks.filter { it.dose != null }.forEach { drawDiamond(colors.data.other, Offset(plot.x(place(it.at)), size.height - 8.dp.toPx()), if (it == touched) 5.dp else 3.5.dp) }
                    }
                }
            }
        }
        HourAxis(hoursOf(from, now), Modifier.padding(start = left))
    }
}

/** La largeur d'un point, dans la période. */
private const val POINT_REACH = 0.03f
private val TextSpace = 28.dp

private fun nearest(places: List<Float>, at: Float): Int? = places.indices.minByOrNull { abs(places[it] - at) }

/** « 38,1 °C », et quand. */
@Composable
internal fun bubbleOf(mark: TemperatureMark): BubbleText {
    val time = LocalHouseholdClock.current.local(mark.at)
    return BubbleText(mark.tenthsC?.let { temperatureText(it) } ?: mark.dose.orEmpty(), weekday(time.date) + " " + listTime(time.time))
}

/** Minuit porte le nom du jour qui commence, midi son heure. */
@Composable
private fun hoursOf(from: Instant, now: Instant): List<AxisHour> {
    val clock = LocalHouseholdClock.current
    val days = stringArrayResource(Res.array.days_short)
    val first = clock.local(from).date
    val marks = List(3) { first.plus(it, DateTimeUnit.DAY) }.flatMap { day ->
        val midnight = day.atStartOfDayIn(clock.timeZone)
        val noon = midnight + 12.hours
        listOf(midnight to days.getOrElse(day.dayOfWeek.ordinal) { "" }.lowercase(), noon to spokenTime(clock.local(noon).time))
    }
    return marks.filter { it.first > from && it.first < now }.map { (at, text) -> AxisHour(text, ((at - from) / Period).toFloat()) } +
        AxisHour(stringResource(Res.string.trend_now), 1f, strong = true)
}
