package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.contract.LiveKind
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

/**
 * Avis : cette saisie a changé. Une fiche adulte ne regarde que les parents. Une prise de médicament change
 * aussi l'état de sa fiche (prochaine dose) : avis `medication` en plus (B-108).
 */
internal fun JdbcTransaction.eventChanged(householdId: HouseholdId, event: Event, kind: PersonKind) {
    publishLive(LiveSignal.Notice(householdId, LiveKind.EVENT, event.personId, event.id, parentsOnly = kind == PersonKind.ADULT))
    if (event.type == EventType.MEDICATION) medicationChanged(householdId, event.personId, kind)
}

/** Avis : les fiches de médicament de cette personne ou leur état ont changé (fiche, prise). Une fiche adulte ne regarde que les parents. */
internal fun JdbcTransaction.medicationChanged(householdId: HouseholdId, personId: PersonId, kind: PersonKind) =
    publishLive(LiveSignal.Notice(householdId, LiveKind.MEDICATION, personId, parentsOnly = kind == PersonKind.ADULT))

/** Avis : les mesures de croissance de cet enfant ont changé (B-109). Écran de parent : l'aidant ne le reçoit pas. */
internal fun JdbcTransaction.growthChanged(householdId: HouseholdId, personId: PersonId) =
    publishLive(LiveSignal.Notice(householdId, LiveKind.GROWTH, personId, parentsOnly = true))

/** Avis : le congélateur du foyer a changé (poches, interrupteur, B-110). Parents et aidant le voient. */
internal fun JdbcTransaction.freezerChanged(householdId: HouseholdId) =
    publishLive(LiveSignal.Notice(householdId, LiveKind.FREEZER))
