package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.count_diapers
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.figure_left
import fr.candelaresi.serelina.ui.resources.journal_bottles
import fr.candelaresi.serelina.ui.resources.journal_breastfeeds
import fr.candelaresi.serelina.ui.resources.journal_sleeps
import fr.candelaresi.serelina.ui.resources.trend_average
import fr.candelaresi.serelina.ui.resources.trend_bottles_average
import fr.candelaresi.serelina.ui.resources.trend_day_left
import fr.candelaresi.serelina.ui.resources.trend_day_naps
import fr.candelaresi.serelina.ui.resources.trend_day_night
import fr.candelaresi.serelina.ui.resources.trend_day_nothing
import fr.candelaresi.serelina.ui.resources.trend_day_right
import fr.candelaresi.serelina.ui.resources.trend_day_wake
import fr.candelaresi.serelina.ui.resources.trend_feeds_average
import fr.candelaresi.serelina.ui.resources.trend_night_average
import fr.candelaresi.serelina.ui.resources.trend_no_average
import fr.candelaresi.serelina.ui.resources.trend_no_temperature
import fr.candelaresi.serelina.ui.resources.trend_nothing
import fr.candelaresi.serelina.ui.resources.trend_per_day_average
import fr.candelaresi.serelina.ui.resources.trend_percent
import fr.candelaresi.serelina.ui.resources.trend_sessions
import fr.candelaresi.serelina.ui.resources.trend_sleeps_per_day
import fr.candelaresi.serelina.ui.resources.trend_temperature_latest
import fr.candelaresi.serelina.ui.resources.trend_wake_average
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.units.temperatureText
import fr.candelaresi.serelina.ui.units.tenthsText
import fr.candelaresi.serelina.ui.units.volumeText
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Un chiffre et ce qu'il dit : « 13 h 20 », « en moyenne · 6 sommeils par jour ». Sans chiffre : [text] explique pourquoi. */
@Immutable
internal class Headline(val value: String?, val text: String)

/** « 13 h 20 ». */
@Composable
internal fun minutesText(value: Double) = durationText(value.roundToInt().minutes)

/** « 8 », « 7,5 ». */
@Composable
internal fun countText(value: Double) = tenthsText((value * 10).roundToInt(), stringResource(Res.string.decimal_separator), trimZero = true)

/** « 54 % ». */
@Composable
internal fun percentText(value: Double) = stringResource(Res.string.trend_percent, "${value.roundToInt()}")

/** Le chiffre d'un graphique, dans la liste. */
@Composable
internal fun headlineOf(data: TrendData): Headline {
    if (data.isEmpty) return Headline(null, stringResource(if (data.kind == TrendKind.Temperature) Res.string.trend_no_temperature else Res.string.trend_nothing))
    return averageOf(data) ?: Headline(null, stringResource(Res.string.trend_no_average))
}

@Composable
private fun averageOf(data: TrendData): Headline? = when (data.kind) {
    TrendKind.Sleep -> data.figure("averageMinutes")?.let { minutes ->
        val count = data.figure("averageCount") ?: 0.0
        Headline(minutesText(minutes), stringResource(Res.string.trend_average) + " " + pluralStringResource(Res.plurals.trend_sleeps_per_day, pluralOf(count), countText(count)))
    }
    TrendKind.NightAndNaps -> data.figure("averageNightMinutes")?.let {
        Headline(minutesText(it), stringResource(Res.string.trend_night_average, minutesText(data.figure("averageNapMinutes") ?: 0.0)))
    }
    TrendKind.Feeds -> data.figure("averagePerDay")?.let { Headline(countText(it), stringResource(Res.string.trend_feeds_average)) }
    TrendKind.Diapers -> data.figure("averagePerDay")?.let { Headline(countText(it), stringResource(Res.string.trend_average)) }
    TrendKind.BottleVolumes -> data.figure("averageMlPerDay")?.let { ml ->
        val perBottle = data.figure("averageMlPerBottle")
        Headline(
            volumeText(ml.roundToInt()),
            if (perBottle == null) stringResource(Res.string.trend_per_day_average) else stringResource(Res.string.trend_bottles_average, volumeText(perBottle.roundToInt())),
        )
    }
    TrendKind.WakeWindows -> data.figure("averageMinutes")?.let { Headline(minutesText(it), stringResource(Res.string.trend_wake_average)) }
    TrendKind.TummyTime -> data.figure("averageMinutes")?.let { Headline(minutesText(it), stringResource(Res.string.trend_per_day_average)) }
    TrendKind.BreastSides -> data.figure("leftPercent")?.let { Headline(percentText(it), stringResource(Res.string.figure_left)) }
    TrendKind.Temperature -> data.points.lastOrNull()?.let { last ->
        Headline(last.value?.let { temperatureText(it.toInt()) }, stringResource(Res.string.trend_temperature_latest, agoText(Instant.parse(last.at), currentMinute())))
    }
    TrendKind.Growth -> null
}

/** « 1,5 sommeil », « 2 sommeils ». */
private fun pluralOf(count: Double) = if (count < 2) 1 else 2

/** Les valeurs d'un jour, dans la bulle : « 13 h 50 · 5 sommeils ». */
@Composable
internal fun dayTextOf(data: TrendData, day: Int): String {
    fun value(key: String) = data.values(key)[day]?.toInt()

    @Composable
    fun count(key: String, label: PluralStringResource) = value(key)?.let { "$it\u00A0" + pluralStringResource(label, it) }

    @Composable
    fun minutes(key: String) = value(key)?.let { durationText(it.minutes) }
    val parts = when (data.kind) {
        TrendKind.Sleep -> listOf(minutes("minutes"), count("count", Res.plurals.journal_sleeps))
        TrendKind.NightAndNaps -> listOf(
            minutes("night")?.let { stringResource(Res.string.trend_day_night, it) },
            minutes("naps")?.let { stringResource(Res.string.trend_day_naps, it) },
        )
        TrendKind.Feeds -> listOf(count("breastfeeding", Res.plurals.journal_breastfeeds), count("bottle", Res.plurals.journal_bottles))
        TrendKind.Diapers -> listOf(count("count", Res.plurals.count_diapers))
        TrendKind.BottleVolumes -> listOf(value("ml")?.let { volumeText(it) }, count("count", Res.plurals.journal_bottles))
        TrendKind.WakeWindows -> listOf(minutes("averageMinutes")?.let { stringResource(Res.string.trend_day_wake, it) })
        TrendKind.TummyTime -> listOf(minutes("minutes"), count("count", Res.plurals.trend_sessions))
        TrendKind.BreastSides -> listOf(
            minutes("leftMinutes")?.let { stringResource(Res.string.trend_day_left, it) },
            minutes("rightMinutes")?.let { stringResource(Res.string.trend_day_right, it) },
        )
        TrendKind.Temperature, TrendKind.Growth -> emptyList()
    }
    return parts.filterNotNull().joinToString(SEPARATOR).ifEmpty { stringResource(Res.string.trend_day_nothing) }
}
