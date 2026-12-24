package fr.candelaresi.serelina.ui.journal

import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.group_contractions
import fr.candelaresi.serelina.ui.resources.group_diapers
import fr.candelaresi.serelina.ui.resources.group_feeds
import fr.candelaresi.serelina.ui.resources.group_medication
import fr.candelaresi.serelina.ui.resources.group_outings
import fr.candelaresi.serelina.ui.resources.group_sleep
import fr.candelaresi.serelina.ui.resources.group_tummy_time
import org.jetbrains.compose.resources.StringResource

/** Ce que le Journal montre ensemble : une frise, une pastille. [code] : la valeur de l'API. [features] : une seule activée suffit. */
internal enum class JournalGroup(val code: String, val label: StringResource, val kinds: Set<EventKind>, val features: Set<String>) {
    // Dans l'ordre des pastilles.
    Sleep("sleep", Res.string.group_sleep, setOf(EventKind.Sleep), setOf("sleep")),
    Feeds("feeds", Res.string.group_feeds, setOf(EventKind.Breastfeeding, EventKind.Bottle), setOf("breastfeeding", "bottle")),
    Diapers("diapers", Res.string.group_diapers, setOf(EventKind.Diaper), setOf("diapers")),
    Medication("medication", Res.string.group_medication, setOf(EventKind.Medication, EventKind.Temperature), setOf("medication_temperature")),
    TummyTime("tummy_time", Res.string.group_tummy_time, setOf(EventKind.TummyTime), setOf("tummy_time")),
    Outings("outings", Res.string.group_outings, setOf(EventKind.Outing), setOf("outings")),
    Contractions("contractions", Res.string.group_contractions, setOf(EventKind.Contraction), setOf("contractions")),
    ;

    companion object {
        /** Ce que le mois sait mesurer. */
        val Measures = listOf(Sleep, Feeds, Diapers)

        fun of(kind: EventKind): JournalGroup = entries.first { kind in it.kinds }

        fun of(code: String): JournalGroup? = entries.find { it.code == code }

        /** Ceux d'une personne, selon ses fonctions activées. */
        fun shownWith(features: Collection<String>): List<JournalGroup> = entries.filter { group -> group.features.any { it in features } }
    }
}
