package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.day.NightRange
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.sleep.SleepIntervals
import fr.candelaresi.serelina.domain.sleep.WakeWindow
import java.time.Instant

/**
 * Ce que les graphiques lisent : les saisies de la personne qui touchent la période ([events], de la plus
 * ancienne à la plus récente), ses sommeils nettoyés ([sleeps]) et ses éveils observés ([wakeWindows]), la plage de
 * nuit du foyer, et le nom des médicaments (courbe de température).
 */
data class TrendInput(
    val days: TrendDays,
    val now: Instant,
    val events: List<Event>,
    val sleeps: SleepIntervals,
    val wakeWindows: List<WakeWindow>,
    val nightRange: NightRange,
    val medicationNames: Map<MedicationId, String>,
) {
    /** La fin retenue d'un jour : sa fin, ou maintenant pour aujourd'hui. */
    fun end(day: CalendarDay): Instant = minOf(day.to, now)

    /** Les saisies commencées ce jour-là. */
    fun startedOn(day: CalendarDay): List<Event> = events.filter { it.startedAt >= day.from && it.startedAt < day.to }
}

/** Calcule un graphique de la période (une fonction par graphique, dans `SleepCharts` et `ActivityCharts`). */
object TrendCharts {
    fun compute(chart: TrendChart, input: TrendInput): TrendChartData = when (chart) {
        TrendChart.SLEEP -> SleepCharts.sleep(input)
        TrendChart.NIGHT_AND_NAPS -> SleepCharts.nightAndNaps(input)
        TrendChart.WAKE_WINDOWS -> SleepCharts.wakeWindows(input)
        TrendChart.FEEDS -> ActivityCharts.feeds(input)
        TrendChart.DIAPERS -> ActivityCharts.diapers(input)
        TrendChart.BOTTLE_VOLUMES -> ActivityCharts.bottleVolumes(input)
        TrendChart.BREAST_SIDES -> ActivityCharts.breastSides(input)
        TrendChart.TUMMY_TIME -> ActivityCharts.tummyTime(input)
        TrendChart.TEMPERATURE -> TemperatureChart.of(input)
        // Les mesures et les courbes OMS viennent de `…/growth` (B-109) : la carte garde seulement sa place.
        TrendChart.GROWTH -> TrendChartData(TrendChart.GROWTH, series = emptyList(), figures = emptyList())
    }
}

internal fun minutes(from: Instant, to: Instant): Long = Math.round(java.time.Duration.between(from, to).toMillis() / 60_000.0)
