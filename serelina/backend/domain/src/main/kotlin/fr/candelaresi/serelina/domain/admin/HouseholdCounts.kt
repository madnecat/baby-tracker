package fr.candelaresi.serelina.domain.admin

import fr.candelaresi.serelina.domain.HouseholdId
import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/** Un foyer vu par l'administration (B-114, H10.17) : des nombres et des dates, jamais un prénom ni une saisie. */
data class HouseholdCounts(
    val id: HouseholdId,
    val createdAt: Instant,
    val members: Int,
    val caregivers: Int,
    val children: Int,
    val entries: Long,
    val lastActivityAt: Instant,
)

/** Les chiffres en tête de l'écran Foyers (H10.17). */
data class HouseholdsOverview(val households: Int, val newThisMonth: Int, val activeLast7Days: Int, val caregivers: Int) {
    companion object {
        private val ACTIVE_WINDOW: Duration = Duration.ofDays(7)

        /** « Ce mois » est le mois UTC : ces chiffres couvrent tous les foyers, donc plusieurs fuseaux. */
        fun of(households: List<HouseholdCounts>, now: Instant): HouseholdsOverview {
            val monthStart = YearMonth.from(now.atOffset(ZoneOffset.UTC)).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant()
            val activeSince = now.minus(ACTIVE_WINDOW)
            return HouseholdsOverview(
                households = households.size,
                newThisMonth = households.count { it.createdAt >= monthStart },
                activeLast7Days = households.count { it.lastActivityAt >= activeSince },
                caregivers = households.sumOf { it.caregivers },
            )
        }
    }
}
