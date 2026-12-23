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

/** Ce qu'on note. [code] : la valeur de l'API (`EventResponse.type`). [timer] : le repère de son minuteur. */
internal enum class EventKind(val code: String, val label: StringResource, val icon: DrawableResource, val timer: TimerKind = TimerKind.Other) {
    // Dans l'ordre où passent deux minuteurs en même temps : celui qu'on arrête le plus tôt d'abord.
    Breastfeeding("breastfeeding", Res.string.event_breastfeeding, Res.drawable.ic_tetee, TimerKind.Feeding),
    Contraction("contraction", Res.string.event_contraction, Res.drawable.ic_activity),
    TummyTime("tummy_time", Res.string.event_tummy_time, Res.drawable.ic_tummy_time),
    Sleep("sleep", Res.string.event_sleep, Res.drawable.ic_moon, TimerKind.Sleep),
    Outing("outing", Res.string.event_outing, Res.drawable.ic_sortie, TimerKind.Outing),
    Bottle("bottle", Res.string.event_bottle, Res.drawable.ic_biberon),
    Diaper("diaper", Res.string.event_diaper, Res.drawable.ic_couche),
    Medication("medication", Res.string.event_medication, Res.drawable.ic_pill),
    Temperature("temperature", Res.string.event_temperature, Res.drawable.ic_thermometer),
    ;

    companion object {
        /** `null` : un type que cette version de l'app ne connaît pas. */
        fun of(code: String): EventKind? = entries.find { it.code == code }
    }
}
