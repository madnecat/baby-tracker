package fr.candelaresi.serelina.ui.event

import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.event_bottle
import fr.candelaresi.serelina.ui.resources.event_breastfeeding
import fr.candelaresi.serelina.ui.resources.event_contraction
import fr.candelaresi.serelina.ui.resources.event_diaper
import fr.candelaresi.serelina.ui.resources.event_medication
import fr.candelaresi.serelina.ui.resources.event_outing
import fr.candelaresi.serelina.ui.resources.event_sleep
import fr.candelaresi.serelina.ui.resources.event_temperature
import fr.candelaresi.serelina.ui.resources.event_tummy_time
import fr.candelaresi.serelina.ui.resources.ic_activity
import fr.candelaresi.serelina.ui.resources.ic_biberon
import fr.candelaresi.serelina.ui.resources.ic_couche
import fr.candelaresi.serelina.ui.resources.ic_moon
import fr.candelaresi.serelina.ui.resources.ic_pill
import fr.candelaresi.serelina.ui.resources.ic_sortie
import fr.candelaresi.serelina.ui.resources.ic_tetee
import fr.candelaresi.serelina.ui.resources.ic_thermometer
import fr.candelaresi.serelina.ui.resources.ic_tummy_time
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/**
 * Ce qu'on note. [code] : la valeur de l'API (`EventResponse.type`). [feature] : sa fonction dans les
 * réglages. [lasts] : elle a un début et une fin. [timer] : le repère de son minuteur.
 */
internal enum class EventKind(
    val code: String,
    val feature: String,
    val label: StringResource,
    val icon: DrawableResource,
    val lasts: Boolean = false,
    val timer: TimerKind = TimerKind.Other,
) {
    // Dans l'ordre où passent deux minuteurs en même temps : celui qu'on arrête le plus tôt d'abord.
    Breastfeeding("breastfeeding", "breastfeeding", Res.string.event_breastfeeding, Res.drawable.ic_tetee, lasts = true, timer = TimerKind.Feeding),
    Contraction("contraction", "contractions", Res.string.event_contraction, Res.drawable.ic_activity, lasts = true, timer = TimerKind.Contraction),
    TummyTime("tummy_time", "tummy_time", Res.string.event_tummy_time, Res.drawable.ic_tummy_time, lasts = true),
    Sleep("sleep", "sleep", Res.string.event_sleep, Res.drawable.ic_moon, lasts = true, timer = TimerKind.Sleep),
    Outing("outing", "outings", Res.string.event_outing, Res.drawable.ic_sortie, lasts = true, timer = TimerKind.Outing),
    Bottle("bottle", "bottle", Res.string.event_bottle, Res.drawable.ic_biberon),
    Diaper("diaper", "diapers", Res.string.event_diaper, Res.drawable.ic_couche),
    Medication("medication", "medication_temperature", Res.string.event_medication, Res.drawable.ic_pill),
    Temperature("temperature", "medication_temperature", Res.string.event_temperature, Res.drawable.ic_thermometer),
    ;

    companion object {
        /** `null` : un type que cette version de l'app ne connaît pas. */
        fun of(code: String): EventKind? = entries.find { it.code == code }
    }
}
