package fr.candelaresi.serelina.ui.trends

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trend_bottles
import fr.candelaresi.serelina.ui.resources.trend_diapers
import fr.candelaresi.serelina.ui.resources.trend_diapers_title
import fr.candelaresi.serelina.ui.resources.trend_feeds
import fr.candelaresi.serelina.ui.resources.trend_feeds_title
import fr.candelaresi.serelina.ui.resources.trend_growth
import fr.candelaresi.serelina.ui.resources.trend_growth_detail
import fr.candelaresi.serelina.ui.resources.trend_night
import fr.candelaresi.serelina.ui.resources.trend_night_detail
import fr.candelaresi.serelina.ui.resources.trend_sides
import fr.candelaresi.serelina.ui.resources.trend_sides_detail
import fr.candelaresi.serelina.ui.resources.trend_sleep
import fr.candelaresi.serelina.ui.resources.trend_sleep_title
import fr.candelaresi.serelina.ui.resources.trend_temperature
import fr.candelaresi.serelina.ui.resources.trend_temperature_detail
import fr.candelaresi.serelina.ui.resources.trend_tummy
import fr.candelaresi.serelina.ui.resources.trend_wake
import org.jetbrains.compose.resources.StringResource

/**
 * Les graphiques des Tendances. [code] : la valeur de l'API. [label] : dans la liste ; [title] : celui de son écran.
 * [features] : il existe dès que l'une d'elles est activée pour la personne, comme au serveur.
 */
internal enum class TrendKind(val code: String, val label: StringResource, val title: StringResource, vararg val features: String) {
    Sleep("sleep", Res.string.trend_sleep, Res.string.trend_sleep_title, "sleep"),
    NightAndNaps("night_and_naps", Res.string.trend_night, Res.string.trend_night, "night_and_naps"),
    Feeds("feeds", Res.string.trend_feeds, Res.string.trend_feeds_title, "breastfeeding", "bottle"),
    Diapers("diapers", Res.string.trend_diapers, Res.string.trend_diapers_title, "diapers"),
    BottleVolumes("bottle_volumes", Res.string.trend_bottles, Res.string.trend_bottles, "bottle"),
    WakeWindows("wake_windows", Res.string.trend_wake, Res.string.trend_wake, "sleep"),
    BreastSides("breast_sides", Res.string.trend_sides, Res.string.trend_sides, "breastfeeding"),
    Temperature("temperature", Res.string.trend_temperature, Res.string.trend_temperature, "medication_temperature"),
    TummyTime("tummy_time", Res.string.trend_tummy, Res.string.trend_tummy, "tummy_time"),
    Growth("growth", Res.string.trend_growth, Res.string.trend_growth, "growth"),
    ;

    /** Une précision dans le catalogue de « Personnaliser ». */
    val detail: StringResource?
        get() = when (this) {
            NightAndNaps -> Res.string.trend_night_detail
            BreastSides -> Res.string.trend_sides_detail
            Temperature -> Res.string.trend_temperature_detail
            Growth -> Res.string.trend_growth_detail
            else -> null
        }

    /** La température montre toujours 48 h, et la croissance tout depuis la naissance. */
    val hasPeriod get() = this != Temperature && this != Growth

    /** Les autres montrent plusieurs grandeurs : un seul trait ne dirait pas laquelle. */
    val hasAverageLine get() = this in setOf(Sleep, Diapers, BottleVolumes, WakeWindows, TummyTime)

    fun existsFor(person: MePerson) = features.any { it in person.features }

    companion object {
        /** `null` : un graphique que cette version de l'app ne connaît pas. */
        fun of(code: String) = entries.find { it.code == code }
    }
}
