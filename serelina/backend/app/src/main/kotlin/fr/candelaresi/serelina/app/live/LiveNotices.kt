package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.live.LiveKind
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

// Les avis du temps réel envoyés par les services (B-107 ; api.md « Temps réel ») : un changement dans un
// foyer, publié dans la transaction qui le fait (il ne part qu'au commit). Les apps rechargent ce qu'il touche.

/**
 * Avis : le foyer a changé (membres, invitations, enfants, fonctions à la carte) ; les apps rechargent `GET /me`.
 * [parentsOnly] : un écran de parent ou une fiche adulte, que l'aidant ne voit pas.
 */
internal fun JdbcTransaction.householdChanged(householdId: HouseholdId, parentsOnly: Boolean = false) =
    publishLive(LiveSignal.Notice(householdId, LiveKind.HOUSEHOLD, parentsOnly = parentsOnly))

/** Avis : cette saisie a changé. Une fiche adulte ne regarde que les parents. */
internal fun JdbcTransaction.eventChanged(householdId: HouseholdId, personId: PersonId, eventId: EventId, kind: PersonKind) =
    publishLive(LiveSignal.Notice(householdId, LiveKind.EVENT, personId, eventId, parentsOnly = kind == PersonKind.ADULT))
