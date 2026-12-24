package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.JournalColumnResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.lane.Mark
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Des saisies instantanées à la même place : une seule, ou plusieurs trop proches, réunies en une pastille. */
@Immutable
internal class Dot(val at: Instant, val kinds: List<EventKind>)

/** Un jour de la semaine, prêt à dessiner. */
@Immutable
internal class WeekColumn(val date: LocalDate, val marks: List<Mark>, val dots: List<Dot>)

/** Une mesure sur une semaine ou un mois : une valeur par jour, et leur moyenne. `null` : rien ce jour-là, ou pas encore. */
@Immutable
internal class Series(val group: JournalGroup, private val values: Map<LocalDate, Long>, val average: Double?) {
    val highest: Long = values.values.maxOrNull() ?: 0

    operator fun get(date: LocalDate): Long? = values[date]
}

/** Une semaine ou un mois du Journal. */
@Immutable
internal class JournalPeriod(
    val dates: List<LocalDate>,
    val columns: List<WeekColumn>,
    private val series: List<Series>,
    val previousAverage: Double?,
    val longestNight: LongestNight?,
) {
    fun of(group: JournalGroup): Series? = series.find { it.group == group }

    companion object {
        fun of(period: JournalPeriodResponse): JournalPeriod {
            val dates = period.dates.map(LocalDate::parse)
            return JournalPeriod(
                dates,
                period.columns.map(::columnOf),
                period.series.mapNotNull { series ->
                    val group = groupOf(series.key) ?: return@mapNotNull null
                    Series(group, dates.zip(series.values).mapNotNull { (date, value) -> value?.let { date to it } }.toMap(), series.average)
                },
                period.previousAverage,
                period.longestNight?.let { LongestNight(LocalDate.parse(it.date), it.minutes) },
            )
        }

        private fun columnOf(column: JournalColumnResponse) = WeekColumn(
            LocalDate.parse(column.date),
            column.segments.mapNotNull(Mark::of),
            column.dots.map { dot -> Dot(Instant.parse(dot.at), dot.types.mapNotNull(EventKind::of).distinct()) }.filter { it.kinds.isNotEmpty() },
        )

        private fun groupOf(key: String) = if (key == "sleepMinutes") JournalGroup.Sleep else JournalGroup.of(key)
    }
}

/** [date] : le jour où elle a fini. */
@Immutable
internal class LongestNight(val date: LocalDate, val minutes: Long)
