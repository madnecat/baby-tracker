package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.household.forbiddenRole
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.live.eventChanged
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventOutcome
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.findEventPerson
import fr.candelaresi.serelina.persistence.household.lockEvent
import fr.candelaresi.serelina.persistence.household.lockPersonForEvents
import fr.candelaresi.serelina.persistence.household.updateEvent
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

// Les règles d'accès communes aux routes des saisies (B-107 ; api.md « Rôles et accès ») et l'ordre des
// verrous : toujours la personne d'abord, puis la saisie, pour que deux requêtes ne s'attendent jamais en croix.
// Aussi la modification d'une saisie existante, commune au `PATCH` et aux actions de minuteur ([changeEntry]).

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
internal fun LockedEntry.checkMayChange(member: MembershipRow, accountId: AccountId, now: Instant) {
    if (member.role.seesChildrenOnly && !row.event.caregiverMayChange(accountId, now)) throw forbiddenRole()
}

/**
 * Change la saisie existante [eventId] (`PATCH`, action de minuteur) : verrou, droits de l'aidant, règle de
 * l'objet métier ([change]), puis enregistrement et avis du temps réel. Si la règle ne change rien (une pause
 * déjà faite par l'autre téléphone, un `PATCH` identique) : ni écriture ni avis. Répond la saisie telle qu'elle est.
 */
internal fun JdbcTransaction.changeEntry(
    member: MembershipRow,
    accountId: AccountId,
    eventId: EventId,
    now: Instant,
    change: (Event) -> EventOutcome<Event>,
): EventResponse {
    val entry = lockEntry(member, eventId)
    entry.checkMayChange(member, accountId, now)
    val before = entry.row.event
    val after = change(before).orThrow()
    if (after == before) return entry.row.toResponse()
    updateEvent(member.householdId, after, now)
    eventChanged(member.householdId, after.personId, after.id, entry.personKind)
    return entry.row.copy(event = after, updatedAt = now).toResponse()
}
