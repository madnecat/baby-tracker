package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.TrendFigureResponse
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.count_diapers
import fr.candelaresi.serelina.ui.resources.count_feeds
import fr.candelaresi.serelina.ui.resources.count_medications
import fr.candelaresi.serelina.ui.resources.journal_bottles
import fr.candelaresi.serelina.ui.resources.journal_breastfeeds
import fr.candelaresi.serelina.ui.resources.journal_count
import fr.candelaresi.serelina.ui.resources.journal_dirty
import fr.candelaresi.serelina.ui.resources.journal_sleep_that_day
import fr.candelaresi.serelina.ui.resources.journal_sleep_today
import fr.candelaresi.serelina.ui.resources.journal_sleeps
import fr.candelaresi.serelina.ui.resources.journal_temperatures
import fr.candelaresi.serelina.ui.resources.journal_wet
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.durationText
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Le résumé d'un filtre (planche H3.2) : « 8 h 15 de sommeil aujourd'hui », « 4 sommeils ». Sa place est gardée en attendant. */
@Composable
internal fun DayFigures(summary: List<TrendFigureResponse>, today: Boolean) = FlowRow(Modifier.heightIn(min = 38.dp), Arrangement.spacedBy(20.dp), Arrangement.spacedBy(Space.s)) {
    summary.mapNotNull { figure -> figure.value?.let { counterOf(figure.key, it.roundToInt(), today) } }.forEach {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(it.value, style = Serelina.type.figureSmall)
            Text(it.label, color = Serelina.colors.text2, style = Serelina.type.caption)
        }
    }
}

@Composable
private fun counterOf(key: String, value: Int, today: Boolean): Counter? {
    if (key == "sleepMinutes") return Counter(durationText(value.minutes), stringResource(if (today) Res.string.journal_sleep_today else Res.string.journal_sleep_that_day))
    val label = when (key) {
        "sleepCount" -> Res.plurals.journal_sleeps
        "feeds" -> Res.plurals.count_feeds
        "breastfeeding" -> Res.plurals.journal_breastfeeds
        "bottle" -> Res.plurals.journal_bottles
        "diapers" -> Res.plurals.count_diapers
        "wet" -> Res.plurals.journal_wet
        "dirty" -> Res.plurals.journal_dirty
        "medications" -> Res.plurals.count_medications
        "temperatures" -> Res.plurals.journal_temperatures
        "count" -> Res.plurals.journal_count
        // Un chiffre ajouté depuis par le serveur : cette version ne sait pas le nommer.
        else -> return null
    }
    return Counter("$value", pluralStringResource(label, value))
}
