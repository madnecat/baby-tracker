package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.household.forbiddenRole
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.findEventPerson
import fr.candelaresi.serelina.persistence.household.lockEvent
import fr.candelaresi.serelina.persistence.household.lockPersonForEvents
import fr.candelaresi.serelina.persistence.live.LiveKind
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

// Les règles d'accès communes aux routes des saisies (B-107 ; api.md « Rôles et accès ») et l'ordre des
// verrous : toujours la personne d'abord, puis la saisie, pour que deux requêtes ne s'attendent jamais en croix.

/**
 * La personne [personId], verrouillée pour ses saisies, et sa sorte. `404` si elle n'existe pas, ou si un
 * aidant vise une fiche adulte (il n'accède qu'aux enfants : on ne confirme pas qu'elle existe).
 */
internal fun JdbcTransaction.lockPersonFor(member: MembershipRow, personId: PersonId): PersonKind {
    val kind = lockPersonForEvents(member.householdId, personId) ?: throw notFound()
    if (member.role.seesChildrenOnly && kind != PersonKind.CHILD) throw notFound()
    return kind
}

/** Une saisie existante, verrouillée, avec la sorte de sa personne. */
internal class LockedEntry(val row: EventRow, val personKind: PersonKind)

/** La saisie [eventId], verrouillée après sa personne. `404` si elle n'existe pas ou si l'aidant ne peut pas la voir. */
internal fun JdbcTransaction.lockEntry(member: MembershipRow, eventId: EventId): LockedEntry {
    val personId = findEventPerson(member.householdId, eventId) ?: throw notFound()
    val kind = lockPersonFor(member, personId)
    // Relue sous le verrou : supprimée entre-temps, ou (cas d'école) déplacée vers une autre personne.
    val row = lockEvent(member.householdId, eventId)?.takeIf { it.event.personId == personId } ?: throw notFound()
    return LockedEntry(row, kind)
}

/** Un aidant change une saisie d'un enfant seulement s'il l'a faite ou si c'est un minuteur (`Event.caregiverMayChange`). */
internal fun LockedEntry.checkMayChange(member: MembershipRow, accountId: AccountId) {
    if (member.role.seesChildrenOnly && !row.event.caregiverMayChange(accountId)) throw forbiddenRole()
}

/** Avis du temps réel : cette saisie a changé. Une fiche adulte ne regarde que les parents. */
internal fun JdbcTransaction.eventChanged(householdId: HouseholdId, personId: PersonId, eventId: EventId, kind: PersonKind) =
    publishLive(LiveSignal.Notice(householdId, LiveKind.EVENT, personId, eventId, parentsOnly = kind == PersonKind.ADULT))
