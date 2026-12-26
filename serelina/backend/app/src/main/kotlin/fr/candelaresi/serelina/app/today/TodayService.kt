package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.freezer.FreezerSnapshot
import fr.candelaresi.serelina.app.history.ENTRY_AHEAD
import fr.candelaresi.serelina.app.history.SLEEP_HISTORY
import fr.candelaresi.serelina.app.history.ofEnabled
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.medication.medicationViews
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.contraction.ContractionSeries
import fr.candelaresi.serelina.domain.day.NightRange
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.domain.today.Last24h
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.activeMedications
import fr.candelaresi.serelina.persistence.household.contractions
import fr.candelaresi.serelina.persistence.household.displayPreferences
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.findMedication
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.firstEventStart
import fr.candelaresi.serelina.persistence.household.freezerBags
import fr.candelaresi.serelina.persistence.household.latestEvents
import fr.candelaresi.serelina.persistence.household.listPersons
import fr.candelaresi.serelina.persistence.household.personEvents
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * L'écran Aujourd'hui (B-112 ; api.md « Aujourd'hui », H1.1 à H1.14) : lire en une transaction, puis mettre en cartes
 * (`TodayCards`, sans base). Parents et aidant ; l'aidant ne voit que les enfants (fiche adulte : `404`) et les
 * cartes de son mode (H1.11). Lecture seule : rien n'est enregistré, tout est recalculé à chaque appel.
 */
class TodayService(private val access: HouseholdAccess, private val clock: Clock) {
    fun read(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?): TodayResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        val data = access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val household = member.householdId
            val person = findPerson(household, personId) ?: throw notFound()
            val parent = member.role.managesHousehold
            if (member.role.seesChildrenOnly && person.kind != PersonKind.CHILD) throw notFound()
            val row = checkNotNull(findHousehold(household))
            val history = personEvents(household, personId, now.minus(SLEEP_HISTORY), now.plus(ENTRY_AHEAD)).ofEnabled(person.features)
            val latest = latestEvents(household, personId, LATEST_TYPES).ofEnabled(person.features)
            TodayData(
                now = now,
                viewer = accountId,
                person = person,
                parent = parent,
                nightRange = NightRange(row.nightStart, row.nightEnd, ZoneId.of(row.timezone.value)),
                history = history,
                latest = latest,
                hasEverEntered = firstEventStart(household, personId) != null,
                householdHasChild = listPersons(household, childrenOnly = true).isNotEmpty(),
                medications = if (Feature.MEDICATION_TEMPERATURE in person.features) {
                    medicationViews(household, activeMedications(household, personId), now)
                } else {
                    emptyList()
                },
                dosed = dosedMedications(household, history, latest, now),
                contractions = if (Feature.CONTRACTIONS in person.features) ContractionSeries.group(contractions(household, personId)) else emptyList(),
                // Aujourd'hui ne montre que des poches encore au congélateur : rien à annuler.
                freezer = FreezerSnapshot(freezerBags(household), row.timezone, now) { false },
                preferences = displayPreferences(household, accountId),
            )
        }
        return TodayCards(data).response()
    }

    /** Les médicaments donnés dans ce que l'écran montre, même retirés depuis : leur nom est sur la frise et la température. */
    private fun JdbcTransaction.dosedMedications(
        household: HouseholdId,
        history: List<EventRow>,
        latest: Map<EventType, EventRow>,
        now: Instant,
    ): List<Medication> = (history.filter { it.event.startedAt >= now.minus(Last24h.LENGTH) } + listOfNotNull(latest[EventType.MEDICATION]))
        .mapNotNull { it.event.medicationId }.distinct().mapNotNull { findMedication(household, it)?.medication }

    private companion object {
        val LATEST_TYPES = listOf(
            EventType.BREASTFEEDING, EventType.BOTTLE, EventType.DIAPER, EventType.SLEEP, EventType.MEDICATION, EventType.TEMPERATURE,
        )
    }
}
