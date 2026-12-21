package fr.candelaresi.serelina.app.display

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.display.DisplayPreferences
import fr.candelaresi.serelina.domain.display.RawDisplayPreferences
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.displayPreferences
import fr.candelaresi.serelina.persistence.household.findPerson
import fr.candelaresi.serelina.persistence.household.saveDisplayPreferences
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

    /** `PUT` : le formulaire complet remplace l'ancien. La personne affichée doit être du foyer (un enfant pour l'aidant). */
    fun replace(accountId: AccountId, rawHouseholdId: String?, body: DisplayPreferencesBody): DisplayPreferencesBody {
        val raw = RawDisplayPreferences(
            todayMode = body.todayCards.mode,
            todayOrder = body.todayCards.order,
            todayHidden = body.todayCards.hidden,
            trendCharts = body.trendCharts,
            dismissedSuggestions = body.dismissedSuggestions,
        )
        DisplayPreferences.problemWith(raw)?.let { (field, message) -> invalid(field, message) }
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val displayed = body.displayedPersonId?.let { raw ->
                val id = parseUuid(raw)?.let(::PersonId) ?: invalid("displayedPersonId", "displayedPersonId must be a person id")
                val person = findPerson(member.householdId, id)
                if (person == null || (member.role.seesChildrenOnly && person.kind != PersonKind.CHILD)) {
                    invalid("displayedPersonId", "not a person of this household")
                }
                id
            }
            val prefs = DisplayPreferences.trusted(raw, displayed)
            saveDisplayPreferences(member.householdId, accountId, prefs, now)
            prefs.toBody()
        }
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
