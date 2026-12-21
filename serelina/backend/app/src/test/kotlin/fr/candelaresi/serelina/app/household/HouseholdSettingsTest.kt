package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.account.updateHousehold
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import io.ktor.client.call.body
import kotlin.test.Test
import kotlin.test.assertEquals

/** `PATCH /households/{h}` (B-113) : fuseau et plage de nuit, pour les parents. */
class HouseholdSettingsTest {
    @Test
    fun `fuseau et plage de nuit changent separement`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val before = client.householdOf(alix)

            val moved = client.updateHousehold(alix, UpdateHouseholdRequest(timezone = "America/Montreal"))
            assertEquals(200, moved.status.value)
            assertEquals(before.copy(timezone = "America/Montreal"), moved.body<HouseholdResponse>())

            client.updateHousehold(alix, UpdateHouseholdRequest(nightStart = "20:30"))
            val expected = before.copy(timezone = "America/Montreal", nightStart = "20:30")
            assertEquals(expected, client.householdOf(alix))
            assertEquals(expected, client.updateHousehold(alix, UpdateHouseholdRequest()).body<HouseholdResponse>())
        }
    }

    @Test
    fun `valeurs refusees, la fin est comparee au debut deja enregistre`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val before = client.householdOf(alix)
            val refused = listOf(
                "timezone" to UpdateHouseholdRequest(timezone = "Paris"),
                "nightStart" to UpdateHouseholdRequest(nightStart = "19:10"),
                "nightEnd" to UpdateHouseholdRequest(nightEnd = "7h"),
                "nightEnd" to UpdateHouseholdRequest(nightEnd = before.nightStart),
            )
            for ((field, request) in refused) {
                val response = client.updateHousehold(alix, request)
                assertEquals(400, response.status.value, "$request")
                val error = response.body<ApiError>()
                assertEquals(ErrorCode.VALIDATION_FAILED to field, error.code to error.field)
            }
            assertEquals(before, client.householdOf(alix))
        }
    }

    @Test
    fun `un aidant recoit 403, un autre foyer 404`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val sam = client.join(alix, client.someone(mailbox, "Sam"), "caregiver")
            val noa = client.someone(mailbox, "Noa")
            val change = UpdateHouseholdRequest(nightStart = "21:00")
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.updateHousehold(sam, change).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.updateHousehold(noa, change, alix.householdId).errorCode())
        }
    }
}
