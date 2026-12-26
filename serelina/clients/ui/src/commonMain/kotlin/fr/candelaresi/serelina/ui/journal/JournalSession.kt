package fr.candelaresi.serelina.ui.journal

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.event.EventKind

/** Le Journal d'une personne : ce qu'il lit, et ce qu'il change. Vient du serveur, ou de la page de démonstration. */
internal class JournalSession(
    val person: MePerson,
    val reader: JournalReader,
    /** Corriger et ajouter. */
    val changes: JournalForm,
    /** Effacer : à part, la question se pose par-dessus l'écran qui corrige. */
    val removal: JournalForm,
) {
    val groups = JournalGroup.shownWith(person.features)

    /** Ce qui s'ajoute après coup : ce qui a une durée (planche H2.12). Sans les contractions : le créneau se règle à 5 min près, plus que leur durée. */
    val addable: List<EventKind> = listOf(EventKind.Sleep, EventKind.Breastfeeding, EventKind.Outing, EventKind.TummyTime).filter { it.feature in person.features }
}
