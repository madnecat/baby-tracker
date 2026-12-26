package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagsResponse
import fr.candelaresi.serelina.contract.ThawPlanResponse
import io.ktor.client.call.body
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FreezerThawTest {
    @Test
    fun `suggerer, decongeler tout ou rien, annuler dans l'heure`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val aidant = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")
            val a = client.frozen(parent, 50)
            val b = client.frozen(parent, 60)
            client.frozen(parent, 30)

            val plan = client.thawPlan(aidant, "110").body<ThawPlanResponse>()
            assertEquals(true, plan.enough)
            assertEquals(listOf(1, 2), plan.options.first().bags.map { it.reference }.sorted())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.thawPlan(parent, "0").errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.thawPlan(parent, "beaucoup").errorCode())

            val thawed = client.thaw(aidant, a.id, b.id).body<FreezerBagsResponse>().bags
            assertEquals(listOf("used", "used"), thawed.map { it.status })
            assertEquals("2026-03-29T02:30:00Z", thawed.first().undoableUntil)
            // Tout ou rien : la poche 1 n'est plus au congélateur, la 3 ne bouge pas.
            val third = client.freezerOf(parent).bags.single()
            assertEquals(ErrorCode.FREEZER_BAG_NOT_FROZEN, client.thaw(parent, a.id, third.id).errorCode())
            assertEquals("frozen", client.freezerOf(parent).bags.single().status)
            assertEquals(ErrorCode.VALIDATION_FAILED, client.thaw(parent).errorCode())

            // L'aidant n'annule que sa propre décongélation (décision de Thomas du 21 déc.).
            client.thaw(parent, third.id)
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.unthaw(aidant, third.id).errorCode())
            // Sa vue ne propose donc « Annuler » que pour les siennes (H5.21).
            assertEquals(setOf(a.id, b.id), client.freezerOf(aidant).history.filter { it.undoableUntil != null }.map { it.id }.toSet())
            assertEquals(3, client.freezerOf(parent).history.count { it.undoableUntil != null })
            assertEquals(200, client.unthaw(parent, third.id).status.value)

            clock.advance(Duration.ofMinutes(59))
            val back = client.unthaw(aidant, a.id).body<FreezerBagsResponse>().bags.single()
            assertEquals("frozen", back.status)
            assertNull(back.undoableUntil)
            assertNotNull(back.daysLeft)

            clock.advance(Duration.ofMinutes(2))
            assertEquals(ErrorCode.FREEZER_UNDO_UNAVAILABLE, client.unthaw(parent, b.id).errorCode())
            assertNull(client.freezerOf(parent).history.single().undoableUntil)
        }
    }
}
