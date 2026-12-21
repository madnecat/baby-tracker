package fr.candelaresi.serelina.app.history

import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.persistence.household.EventRow
import java.time.Duration

// Les fenêtres de lecture des saisies partagées par Aujourd'hui, les Tendances et le Journal (B-112).

/** L'estimation du sommeil rejoue 22 jours (phases) ; un jour de plus pour une nuit à cheval. */
internal val SLEEP_HISTORY: Duration = Duration.ofDays(23)

/** Une saisie peut être datée jusqu'à 5 minutes dans le futur (horloges décalées, api.md). */
internal val ENTRY_AHEAD: Duration = Duration.ofMinutes(5)

/**
 * Après la fin d'une période passée (Journal), on lit encore un jour de saisies : le nettoyage des sommeils (un
 * minuteur oublié coupé par le sommeil suivant, comme la 0.20) a besoin de la saisie qui suit.
 */
internal val PERIOD_TAIL: Duration = Duration.ofDays(1)

/** « Désactiver cache sans effacer » (api.md) : les saisies d'une fonction coupée ne s'affichent nulle part. */
internal fun List<EventRow>.ofEnabled(features: Collection<Feature>): List<EventRow> = filter { it.event.type.feature in features }

internal fun Map<fr.candelaresi.serelina.domain.event.EventType, EventRow>.ofEnabled(features: Collection<Feature>): Map<fr.candelaresi.serelina.domain.event.EventType, EventRow> =
    filterKeys { it.feature in features }
