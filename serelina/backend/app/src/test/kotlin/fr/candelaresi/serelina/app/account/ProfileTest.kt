package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.UpdateMeRequest
import io.ktor.client.call.body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `PATCH /me` (B-113) : prénom, langue, unités, apparence. */
class ProfileTest {
    @Test
    fun `seuls les champs envoyes changent, et auto revient au reglage du telephone`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val before = client.me(alix)

            val dark = client.updateMe(alix, UpdateMeRequest(theme = "dark", units = "imperial"))
            assertEquals(200, dark.status.value)
            assertEquals(before.copy(theme = "dark", units = "imperial"), dark.body<MeResponse>())

            client.updateMe(alix, UpdateMeRequest(language = "en"))
            assertEquals(before.copy(theme = "dark", units = "imperial", language = "en"), client.me(alix))

            assertNull(client.updateMe(alix, UpdateMeRequest(theme = "auto")).body<MeResponse>().theme)
            // Rien d'envoyé : rien ne change.
            assertEquals(before.copy(units = "imperial", language = "en"), client.updateMe(alix, UpdateMeRequest()).body<MeResponse>())
        }
    }

    @Test
    fun `le prenom change aussi sur la fiche adulte et chez les membres`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")

            assertEquals(200, client.updateMe(alix, UpdateMeRequest(displayName = " Noa ")).status.value)
            val household = client.householdOf(camille)
            assertEquals(setOf("Noa", "Camille"), household.members.map { it.displayName }.toSet())
            assertEquals(setOf("Noa", "Camille"), household.persons.filter { it.kind == "adult" }.map { it.displayName }.toSet())
        }
    }

    @Test
    fun `une valeur refusee nomme le champ et ne change rien`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val before = client.me(alix)
            val refused = mapOf(
                "displayName" to UpdateMeRequest(displayName = " ", theme = "dark"),
                "language" to UpdateMeRequest(language = "de", theme = "dark"),
                "units" to UpdateMeRequest(units = "kg", theme = "dark"),
                "theme" to UpdateMeRequest(theme = "sepia", language = "en"),
            )
            for ((field, request) in refused) {
                val response = client.updateMe(alix, request)
                assertEquals(400, response.status.value)
                val error = response.body<ApiError>()
                assertEquals(ErrorCode.VALIDATION_FAILED to field, error.code to error.field)
            }
            assertEquals(before, client.me(alix))
            assertEquals(ErrorCode.UNAUTHENTICATED, client.updateMe(alix.copy(token = "inconnu"), UpdateMeRequest()).errorCode())
        }
    }
}
