package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.request.delete
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Le foyer, ses membres et leurs rôles, et qui y a accès (B-105 ; api.md « Rôles et accès », tests.md). */
class HouseholdRoutesTest {
    @Test
    fun `un parent voit son foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix", timezone = "America/Montreal")
            val household = client.householdOf(parent)
            assertEquals(parent.householdId, household.id)
            assertEquals("America/Montreal", household.timezone)
            assertEquals("19:00" to "07:00", household.nightStart to household.nightEnd)
            assertEquals(listOf("adult" to "Alix"), household.persons.map { it.kind to it.displayName })
            // Sa fiche adulte porte son compte : « Thomas · vous » dans « Changer de personne » (H5.7).
            assertEquals(parent.accountId, household.persons.single().accountId)
            val member = household.members.single()
            assertEquals(Triple(parent.accountId, "parent", 0), Triple(member.accountId, member.role, member.entryCount))
        }
    }

    @Test
    fun `un foyer dont on n'est pas membre repond 404, un aidant sur une route de parent 403`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val stranger = client.someone(mailbox, "Noa")
            val nounou = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")

            assertEquals(ErrorCode.NOT_FOUND, client.household(stranger, parent.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.household(stranger, UUID.randomUUID().toString()).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.household(stranger, "pas-un-uuid").errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.invite(stranger, "parent", parent.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.removeMember(stranger, nounou.accountId, parent.householdId).errorCode())

            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.household(nounou).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.invite(nounou, "parent").errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.changeRole(nounou, nounou.accountId, "parent").errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.removeMember(nounou, parent.accountId).errorCode())
        }
    }

    @Test
    fun `le foyer garde toujours un parent`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val sacha = client.join(alix, client.someone(mailbox, "Sacha"), "caregiver")

            assertEquals(ErrorCode.LAST_PARENT, client.changeRole(alix, alix.accountId, "caregiver").errorCode())
            assertEquals(ErrorCode.LAST_PARENT, client.removeMember(alix, alix.accountId).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.changeRole(alix, sacha.accountId, "admin").errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.changeRole(alix, UUID.randomUUID().toString(), "parent").errorCode())

            // Sacha devient parent (avec une fiche adulte), puis Alix peut devenir aidant.
            assertEquals(204, client.changeRole(alix, sacha.accountId, "parent").status.value)
            assertEquals(204, client.changeRole(alix, alix.accountId, "caregiver").status.value)
            val household = client.householdOf(sacha)
            assertEquals(listOf("Sacha" to "parent", "Alix" to "caregiver"), household.members.map { it.displayName to it.role })
            // La fiche d'Alix reste dans le foyer, avec ses saisies ; Sacha a la sienne.
            assertEquals(listOf("Alix", "Sacha"), household.persons.mapNotNull { it.displayName }.sorted())
            // Seule la fiche de Sacha porte un compte : celle d'Alix, devenu aidant, ne sort plus dans H5.7.
            assertEquals(
                listOf("Alix" to null, "Sacha" to sacha.accountId),
                household.persons.map { it.displayName to it.accountId }.sortedBy { it.first },
            )
            assertEquals(listOf(sacha.accountId), client.me(sacha).household?.persons?.mapNotNull { it.accountId })
            // Devenu aidant, Alix n'a plus accès à l'écran Foyer.
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.household(alix.copy(householdId = sacha.householdId)).errorCode())
        }
    }

    @Test
    fun `un membre retire retrouve un foyer vide a lui`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix", timezone = "Asia/Tokyo")
            val sacha = client.join(alix, client.someone(mailbox, "Sacha"), "caregiver")

            assertEquals(204, client.removeMember(alix, sacha.accountId).status.value)
            assertEquals(listOf("Alix"), client.householdOf(alix).members.map { it.displayName })
            // Plus d'accès à l'ancien foyer ; un foyer à lui, au fuseau de celui qu'il quitte.
            assertEquals(ErrorCode.NOT_FOUND, client.household(sacha).errorCode())
            val mine = checkNotNull(client.me(sacha).household)
            assertNotEquals(alix.householdId, mine.id)
            assertEquals("parent" to "Asia/Tokyo", mine.role to mine.timezone)
            assertEquals(listOf("adult" to "Sacha"), mine.persons.map { it.kind to it.displayName })
            // Déjà retiré : plus rien à retirer.
            assertEquals(ErrorCode.NOT_FOUND, client.removeMember(alix, sacha.accountId).errorCode())
            // Une nouvelle invitation le fait revenir (son foyer vide est alors supprimé).
            client.join(alix, sacha.copy(householdId = mine.id), "caregiver")
            assertEquals(2, client.householdOf(alix).members.size)
        }
    }

    @Test
    fun `un parent peut quitter le foyer s'il en reste un autre`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            assertEquals(204, client.removeMember(camille, camille.accountId).status.value)
            val household = client.householdOf(alix)
            assertEquals(listOf("Alix"), household.members.map { it.displayName })
            // La fiche de Camille reste (ses saisies), sans compte : ce n'est plus un parent du foyer.
            assertEquals(
                listOf("Alix" to alix.accountId, "Camille" to null),
                household.persons.map { it.displayName to it.accountId }.sortedBy { it.first },
            )
            assertEquals(404, client.delete(memberPath(alix.householdId, camille.accountId)) { withBearer(alix.token) }.status.value)
        }
    }
}
