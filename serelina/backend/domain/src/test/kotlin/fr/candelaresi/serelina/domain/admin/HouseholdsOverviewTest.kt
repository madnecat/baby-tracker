package fr.candelaresi.serelina.domain.admin

import fr.candelaresi.serelina.domain.HouseholdId
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class HouseholdsOverviewTest {
    private fun household(created: String, active: String, caregivers: Int = 0) = HouseholdCounts(
        HouseholdId.random(), Instant.parse(created), members = 1, caregivers = caregivers, children = 0, entries = 0, lastActivityAt = Instant.parse(active),
    )

    @Test
    fun `nouveaux depuis le 1er du mois UTC, actifs depuis 7 jours, bornes comprises`() {
        val now = Instant.parse("2026-03-10T12:00:00Z")
        val overview = HouseholdsOverview.of(
            listOf(
                household("2026-03-01T00:00:00Z", "2026-03-03T12:00:00Z", caregivers = 2),
                household("2026-02-28T23:59:59Z", "2026-03-03T11:59:59Z", caregivers = 1),
            ),
            now,
        )
        assertEquals(HouseholdsOverview(households = 2, newThisMonth = 1, activeLast7Days = 1, caregivers = 3), overview)
        assertEquals(HouseholdsOverview(0, 0, 0, 0), HouseholdsOverview.of(emptyList(), now))
    }
}
