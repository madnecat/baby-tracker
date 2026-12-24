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

/** Ce que le Journal montre ensemble : une frise, une pastille. [code] : la valeur de l'API. */
internal enum class JournalGroup(val code: String, val label: StringResource, val kinds: Set<EventKind>) {
    // Dans l'ordre des pastilles.
    Sleep("sleep", Res.string.group_sleep, setOf(EventKind.Sleep)),
    Feeds("feeds", Res.string.group_feeds, setOf(EventKind.Breastfeeding, EventKind.Bottle)),
    Diapers("diapers", Res.string.group_diapers, setOf(EventKind.Diaper)),
    Medication("medication", Res.string.group_medication, setOf(EventKind.Medication, EventKind.Temperature)),
    TummyTime("tummy_time", Res.string.group_tummy_time, setOf(EventKind.TummyTime)),
    Outings("outings", Res.string.group_outings, setOf(EventKind.Outing)),
    Contractions("contractions", Res.string.group_contractions, setOf(EventKind.Contraction)),
    ;

    companion object {
        /** Ce que le mois sait mesurer. */
        val Measures = listOf(Sleep, Feeds, Diapers)

        fun of(kind: EventKind): JournalGroup = entries.first { kind in it.kinds }

        fun of(code: String): JournalGroup? = entries.find { it.code == code }

        /** Ceux d'une personne : une seule fonction activée suffit. */
        fun shownWith(features: Collection<String>): List<JournalGroup> = entries.filter { group -> group.kinds.any { it.feature in features } }
    }
}
