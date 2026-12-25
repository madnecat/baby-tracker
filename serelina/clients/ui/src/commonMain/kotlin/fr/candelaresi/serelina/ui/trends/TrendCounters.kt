package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.journal.period.NOTHING
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.figure_average
import fr.candelaresi.serelina.ui.resources.figure_bottles
import fr.candelaresi.serelina.ui.resources.figure_breastfeeds
import fr.candelaresi.serelina.ui.resources.figure_diapers
import fr.candelaresi.serelina.ui.resources.figure_dirty
import fr.candelaresi.serelina.ui.resources.figure_feeds
import fr.candelaresi.serelina.ui.resources.figure_highest
import fr.candelaresi.serelina.ui.resources.figure_latest
import fr.candelaresi.serelina.ui.resources.figure_left
import fr.candelaresi.serelina.ui.resources.figure_longest_night
import fr.candelaresi.serelina.ui.resources.figure_longest_session
import fr.candelaresi.serelina.ui.resources.figure_naps
import fr.candelaresi.serelina.ui.resources.figure_night
import fr.candelaresi.serelina.ui.resources.figure_per_bottle
import fr.candelaresi.serelina.ui.resources.figure_per_feed
import fr.candelaresi.serelina.ui.resources.figure_right
import fr.candelaresi.serelina.ui.resources.figure_sessions
import fr.candelaresi.serelina.ui.resources.figure_sleeps
import fr.candelaresi.serelina.ui.resources.figure_wake_average
import fr.candelaresi.serelina.ui.resources.figure_wake_longest
import fr.candelaresi.serelina.ui.resources.figure_wake_shortest
import fr.candelaresi.serelina.ui.resources.figure_wet
import fr.candelaresi.serelina.ui.resources.trend_measurements
import fr.candelaresi.serelina.ui.units.temperatureText
import fr.candelaresi.serelina.ui.units.volumeText
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Les trois chiffres d'un graphique en grand (planche H4.4). « — » : rien à compter encore. */
@Composable
internal fun countersOf(data: TrendData): List<Counter> {
    @Composable
    fun counter(key: String, label: String, text: @Composable (Double) -> String) = Counter(data.figure(key)?.let { text(it) } ?: NOTHING, label)

    @Composable
    fun counter(key: String, label: StringResource, text: @Composable (Double) -> String) = counter(key, stringResource(label), text)
    return when (data.kind) {
        TrendKind.Sleep -> listOf(
            counter("averageMinutes", Res.string.figure_average) { minutesText(it) },
            counter("averageCount", Res.string.figure_sleeps) { countText(it) },
            counter("longestNightSleepMinutes", Res.string.figure_longest_night) { minutesText(it) },
        )
        TrendKind.NightAndNaps -> listOf(
            counter("averageNightMinutes", Res.string.figure_night) { minutesText(it) },
            counter("averageNapMinutes", Res.string.figure_naps) { minutesText(it) },
            counter("longestNightSleepMinutes", Res.string.figure_longest_night) { minutesText(it) },
        )
        TrendKind.Feeds -> listOf(
            counter("averagePerDay", Res.string.figure_feeds) { countText(it) },
            counter("averageBreastfeeding", Res.string.figure_breastfeeds) { countText(it) },
            counter("averageBottle", Res.string.figure_bottles) { countText(it) },
        )
        TrendKind.Diapers -> listOf(
            counter("averagePerDay", Res.string.figure_diapers) { countText(it) },
            counter("averageWet", Res.string.figure_wet) { countText(it) },
            counter("averageDirty", Res.string.figure_dirty) { countText(it) },
        )
        TrendKind.BottleVolumes -> listOf(
            counter("averageMlPerDay", Res.string.figure_average) { volumeText(it.roundToInt()) },
            counter("averageMlPerBottle", Res.string.figure_per_bottle) { volumeText(it.roundToInt()) },
            counter("averageCount", Res.string.figure_bottles) { countText(it) },
        )
        TrendKind.WakeWindows -> listOf(
            counter("averageMinutes", Res.string.figure_wake_average) { minutesText(it) },
            counter("shortestMinutes", Res.string.figure_wake_shortest) { minutesText(it) },
            counter("longestMinutes", Res.string.figure_wake_longest) { minutesText(it) },
        )
        TrendKind.BreastSides -> listOf(
            counter("leftPercent", Res.string.figure_left) { percentText(it) },
            counter("rightPercent", Res.string.figure_right) { percentText(it) },
            counter("averageFeedMinutes", Res.string.figure_per_feed) { minutesText(it) },
        )
        TrendKind.TummyTime -> listOf(
            counter("averageMinutes", Res.string.figure_average) { minutesText(it) },
            counter("averageCount", Res.string.figure_sessions) { countText(it) },
            counter("longestMinutes", Res.string.figure_longest_session) { minutesText(it) },
        )
        TrendKind.Temperature -> {
            val count = data.figure("count")?.roundToInt() ?: 0
            listOf(
                counter("lastTenthsC", Res.string.figure_latest) { temperatureText(it.roundToInt()) },
                counter("highestTenthsC", Res.string.figure_highest) { temperatureText(it.roundToInt()) },
                Counter("$count", pluralStringResource(Res.plurals.trend_measurements, count)),
            )
        }
        TrendKind.Growth -> emptyList()
    }
}
