package fr.candelaresi.serelina.app.display

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.display.DisplayPreferences
import fr.candelaresi.serelina.domain.display.RawDisplayPreferences
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.displayPreferences
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.lockDisplayPreferences
import fr.candelaresi.serelina.persistence.household.saveDisplayPreferences
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/**
 * Les préférences d'affichage d'un compte (B-112 ; api.md « Personnes et fonctions à la carte ») : la personne
 * affichée (H1.12), « Modifier les cartes » (H1.10), les graphiques choisis (H4.5) et les suggestions écartées (H1.6,
 * H4.3). Parents et aidant, chacun les siennes ; elles ne changent rien pour les autres membres.
 */
class DisplayPreferencesService(private val access: HouseholdAccess, private val clock: Clock) {
    fun read(accountId: AccountId, rawHouseholdId: String?): DisplayPreferencesBody =
        access.inMemberHousehold(accountId, rawHouseholdId) { member -> displayPreferences(member.householdId, accountId).toBody() }

    /**
     * `PATCH` : un champ absent ne change pas. La personne affichée doit être du foyer (un enfant pour l'aidant).
     *
     * Lire, fusionner, écrire : un compte à la fois ([lockDisplayPreferences]), pour que deux envois au même
     * moment (changer de personne et masquer une carte) ne s'effacent pas l'un l'autre.
     */
    fun change(accountId: AccountId, rawHouseholdId: String?, request: PatchDisplayPreferencesRequest): DisplayPreferencesBody {
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            lockDisplayPreferences(member.householdId, accountId)
            val current = displayPreferences(member.householdId, accountId)
            val raw = merged(current.toBody(), request)
            DisplayPreferences.problemWith(raw)?.let { (field, message) -> invalid(field, message) }
            val displayed = request.displayedPersonId?.let { displayablePerson(member, it) } ?: current.displayedPersonId
            val prefs = DisplayPreferences.trusted(raw, displayed)
            saveDisplayPreferences(member.householdId, accountId, prefs, now)
            prefs.toBody()
        }
    }

    private fun merged(kept: DisplayPreferencesBody, request: PatchDisplayPreferencesRequest): RawDisplayPreferences {
        val cards = request.todayCards ?: kept.todayCards
        return RawDisplayPreferences(
            todayMode = cards.mode,
            todayOrder = cards.order,
            todayHidden = cards.hidden,
            trendCharts = request.trendCharts ?: kept.trendCharts,
            dismissedSuggestions = request.dismissedSuggestions ?: kept.dismissedSuggestions,
        )
    }

    private fun JdbcTransaction.displayablePerson(member: MembershipRow, rawId: String): PersonId {
        val id = parseUuid(rawId)?.let(::PersonId) ?: invalid("displayedPersonId", "displayedPersonId must be a person id")
        val person = findPerson(member.householdId, id)
        if (person == null || (member.role.seesChildrenOnly && person.kind != PersonKind.CHILD)) {
            invalid("displayedPersonId", "not a person of this household")
        }
        return id
    }
}

private fun DisplayPreferences.toBody() = DisplayPreferencesBody(
    displayedPersonId = displayedPersonId?.toString(),
    todayCards = TodayCardsPreferences(
        mode = if (todayCards.fixed) "fixed" else "auto",
        order = todayCards.order.map { it.code },
        hidden = todayCards.hidden.map { it.code },
    ),
    trendCharts = trendCharts?.map { it.code },
    dismissedSuggestions = dismissedSuggestions.map { it.code },
)
