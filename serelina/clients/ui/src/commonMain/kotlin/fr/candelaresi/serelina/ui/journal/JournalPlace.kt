package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.journal_day
import fr.candelaresi.serelina.ui.resources.journal_month
import fr.candelaresi.serelina.ui.resources.journal_week
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

internal enum class JournalZoom(val label: StringResource, val unit: DateTimeUnit.DateBased) {
    Day(Res.string.journal_day, DateTimeUnit.DAY),
    Week(Res.string.journal_week, DateTimeUnit.WEEK),
    Month(Res.string.journal_month, DateTimeUnit.MONTH),
}

/**
 * Où en est le Journal : son zoom, sa date et ses filtres. Un seul jour choisi pour les trois zooms : passer du mois au
 * jour ouvre ce jour-là.
 *
 * [date] : `null` pour aujourd'hui, qui avance tout seul à minuit.
 */
@Serializable
@Immutable
internal data class JournalPlace(
    val zoom: JournalZoom = JournalZoom.Day,
    val date: LocalDate? = null,
    val filter: JournalGroup? = null,
    /** Les types de la semaine : toujours au moins un. */
    val weekGroups: Set<JournalGroup> = setOf(JournalGroup.Sleep, JournalGroup.Feeds),
    val measure: JournalGroup = JournalGroup.Sleep,
    /** Les séries de contractions plutôt que les jours. `null` : pas choisi, les séries d'abord pour qui les suit. */
    val series: Boolean? = null,
) {
    fun dateOr(today: LocalDate) = date ?: today

    fun at(date: LocalDate, today: LocalDate) = copy(date = date.takeIf { it < today })

    /** Un jour, une semaine ou un mois plus loin, sans dépasser aujourd'hui. */
    fun moved(steps: Int, today: LocalDate) = at(dateOr(today).plus(steps, zoom.unit), today)

    /** Rien après aujourd'hui. */
    fun hasNext(today: LocalDate) = periodOf(dateOr(today)) != periodOf(today)

    private fun periodOf(day: LocalDate) = when (zoom) {
        JournalZoom.Day -> day
        JournalZoom.Week -> day.monday
        JournalZoom.Month -> day.monthStart
    }

    fun toggled(group: JournalGroup): JournalPlace {
        val groups = if (group in weekGroups) weekGroups - group else weekGroups + group
        return if (groups.isEmpty()) this else copy(weekGroups = groups)
    }

    /** Les filtres d'une fonction éteinte entre-temps ne comptent plus : le serveur les refuserait. */
    fun within(groups: List<JournalGroup>): JournalPlace {
        val measures = JournalGroup.Measures.filter { it in groups }
        return copy(
            zoom = if (measures.isEmpty()) JournalZoom.Day else zoom,
            filter = filter?.takeIf { it in groups },
            weekGroups = weekGroups.intersect(groups.toSet()).ifEmpty { setOfNotNull(groups.firstOrNull()) },
            measure = measure.takeIf { it in measures } ?: measures.firstOrNull() ?: measure,
        )
    }
}

internal val LocalDate.monday: LocalDate get() = minus(dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
internal val LocalDate.monthStart: LocalDate get() = LocalDate(year, month, 1)
