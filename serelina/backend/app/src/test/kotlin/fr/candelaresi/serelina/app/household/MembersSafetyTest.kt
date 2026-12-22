package fr.candelaresi.serelina.app.household

import io.ktor.http.HttpStatusCode
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.request.delete
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Ce que la relecture technique de la PR 51 a demandé (B-105) : isolation entre deux foyers, liens d'un
 * parent retiré, concurrence sur le dernier parent, ordre des contrôles.
 */
class MembersSafetyTest {
    @Test
    fun `un parent retire, meme revenu aidant, ne peut plus faire entrer personne par ses anciens liens`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            val sacha = client.join(alix, client.someone(mailbox, "Sacha"), "parent")

            val fromCamille = client.newInvitation(camille, "parent")
            val fromSacha = client.newInvitation(sacha, "parent")
            val fromAlix = client.newInvitation(alix, "caregiver")

            assertEquals(204, client.removeMember(alix, camille.accountId).status.value)
            client.reinvite(alix, sacha, "caregiver")
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(fromCamille.token).errorCode())
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(fromSacha.token).errorCode())
            // Les liens des autres parents restent valables.
            assertEquals(listOf(fromAlix.id), client.householdOf(alix).invitations.map { it.id })
        }
    }

    @Test
    fun `l'identifiant d'un membre ou d'une invitation d'un autre foyer repond 404 et ne change rien`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val noa = client.someone(mailbox, "Noa")
            val sacha = client.join(noa, client.someone(mailbox, "Sacha"), "caregiver")
            val noaInvitation = client.newInvitation(noa, "parent")

            // Alix vise, dans son propre foyer, des identifiants du foyer de Noa.
            assertEquals(ErrorCode.NOT_FOUND, client.removeMember(alix, sacha.accountId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.removeMember(alix, noa.accountId).errorCode())
            val revoke = client.delete(invitationPath(alix.householdId, noaInvitation.id)) { withBearer(alix.token) }
            assertEquals(ErrorCode.NOT_FOUND, revoke.errorCode())

            // Rien n'a bougé chez Noa.
            val household = client.householdOf(noa)
            assertEquals(listOf("Noa" to "parent", "Sacha" to "caregiver"), household.members.map { it.displayName to it.role })
            assertEquals(listOf(noaInvitation.id), household.invitations.map { it.id })
        }
    }

    @Test
    fun `deux parents qui se retirent l'un l'autre en meme temps laissent un parent`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            client.join(alix, client.someone(mailbox, "Sacha"), "caregiver")

            val statuses = coroutineScope {
                listOf(
                    async { client.removeMember(alix, camille.accountId).status.value },
                    async { client.removeMember(camille, alix.accountId).status.value },
                ).awaitAll()
            }
            assertEquals(1, statuses.count { it == 204 }, "statuts : $statuses")
            assertTrue(statuses.all { it == 204 || it == 404 }, "statuts : $statuses")
            val parent = if (statuses[0] == 204) alix else camille
            assertEquals(1, client.householdOf(parent).members.count { it.role == "parent" })
        }
    }

    @Test
    fun `deux parents qui partent d'eux-memes en meme temps - le second est le dernier parent, il reste`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            val statuses = coroutineScope {
                listOf(alix, camille).map { who -> async { client.removeMember(who, who.accountId).status.value } }.awaitAll()
            }
            assertEquals(listOf(204, 409), statuses.sorted())
        }
    }

    @Test
    fun `un aidant recoit 403 avant que l'identifiant vise soit lu`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val sacha = client.join(alix, client.someone(mailbox, "Sacha"), "caregiver")
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.removeMember(sacha, "pas-un-uuid").errorCode())
            val revoke = client.delete(invitationPath(sacha.householdId, "pas-un-uuid")) { withBearer(sacha.token) }
            assertEquals(ErrorCode.FORBIDDEN_ROLE, revoke.errorCode())
        }
    }

    @Test
    fun `un foyer qui n'a qu'une invitation envoyee est vide, et son invitation disparait avec lui`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.someone(mailbox, "Camille")
            val envoyee = client.newInvitation(alix, "parent")
            assertEquals(HttpStatusCode.OK, client.accept(alix, client.newInvitation(camille, "parent").token).status)
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(envoyee.token).errorCode())
        }
    }
}
