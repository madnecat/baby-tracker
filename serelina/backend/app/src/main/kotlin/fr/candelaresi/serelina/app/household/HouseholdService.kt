package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.live.householdChanged
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.day.NightHours
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.updateHouseholdSettings
import java.time.Clock
import java.time.Instant
import java.time.LocalTime

/**
 * L'écran Foyer (H5.1) : `GET /households/{householdId}` (B-105), et ses réglages, le fuseau et la plage de
 * nuit (H6.4) : `PATCH /households/{householdId}` (B-113). Pour les parents.
 */
class HouseholdService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    fun view(accountId: AccountId, rawHouseholdId: String?): HouseholdResponse =
        access.inParentHousehold(accountId, rawHouseholdId) { id -> householdView(id, Instant.now(clock)) }

    /**
     * Seuls les champs envoyés changent. Le nouveau fuseau et la nouvelle plage valent pour toutes les données,
     * anciennes comprises (api.md, « Format ») : rien d'autre à recalculer, tout l'est à la lecture.
     */
    fun update(accountId: AccountId, rawHouseholdId: String?, request: UpdateHouseholdRequest): HouseholdResponse {
        val timezone = request.timezone?.let(::timezoneOf)
        val start = request.nightStart?.let { nightHourOf("nightStart", it) }
        val end = request.nightEnd?.let { nightHourOf("nightEnd", it) }
        val now = Instant.now(clock)
        return access.inParentHouseholdLocked(accountId, rawHouseholdId) { id ->
            val current = checkNotNull(findHousehold(id))
            val before = NightHours(current.nightStart, current.nightEnd)
            val night = before.changedTo(start, end)
                ?: invalid(if (end != null) "nightEnd" else "nightStart", "The night must not start and end at the same time")
            val newTimezone = timezone ?: current.timezone
            if (newTimezone != current.timezone || night != before) {
                updateHouseholdSettings(id, newTimezone, night, now)
                // L'aidant aussi : le fuseau et le mode nuit changent son écran Aujourd'hui.
                householdChanged(id)
            }
            householdView(id, now)
        }
    }

    private fun timezoneOf(raw: String): HouseholdTimezone =
        HouseholdTimezone.parse(raw) ?: invalid("timezone", "Timezone must be an IANA region, like Europe/Paris")

    private fun nightHourOf(field: String, raw: String): LocalTime =
        NightHours.parse(raw) ?: invalid(field, "Time must be HH:MM, on the hour or half hour")
}
