package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.WEB_ORIGIN
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.signup
import fr.candelaresi.serelina.app.auth.signupRequest
import fr.candelaresi.serelina.app.auth.uniqueEmail
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Les invitations : créer, voir, accepter, annuler ; 7 jours, usage unique (B-105 ; api.md, tests.md). */
class InvitationsTest {
    @Test
    fun `un parent invite un aidant, qui voit l'invitation puis l'accepte une seule fois`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val nounou = client.someone(mailbox, "Sacha")

            val invitation = client.newInvitation(parent, "caregiver")
            assertTrue(invitation.url.startsWith("$WEB_ORIGIN/invitation#token="))
            assertEquals("caregiver", invitation.role)
            // 7 jours après l'heure fixe des tests.
            assertEquals(Instant.parse("2026-04-05T01:30:00Z"), Instant.parse(invitation.expiresAt))
            assertEquals(listOf(invitation.id), client.householdOf(parent).invitations.map { it.id })

            // Public : le rôle est annoncé avant la création du compte (H7.8).
            val seen = authClient().inspect(invitation.token).body<InvitationInspectResponse>()
            assertEquals(InvitationInspectResponse("Alix", emptyList(), "caregiver", invitation.expiresAt), seen)

            val joined = client.accept(nounou, invitation.token)
            assertEquals(200, joined.status.value)
            val me = joined.body<MeResponse>()
            assertEquals(parent.householdId, me.household?.id)
            assertEquals("caregiver", me.household?.role)
            // Un aidant ne voit que les enfants : pas la fiche adulte du parent.
            assertEquals(emptyList(), me.household?.persons)

            val household = client.householdOf(parent)
            assertEquals(listOf("Alix" to "parent", "Sacha" to "caregiver"), household.members.map { it.displayName to it.role })
            assertEquals(emptyList(), household.invitations)

            // Usage unique : le même lien ne sert plus, ni à voir ni à accepter.
            val other = client.someone(mailbox, "Noa")
            assertEquals(ErrorCode.INVITATION_INVALID, client.accept(other, invitation.token).errorCode())
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(invitation.token).errorCode())
        }
    }

    @Test
    fun `l'ancien foyer vide de la personne invitee est supprime`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val second = client.someone(mailbox, "Camille")
            val joined = client.join(parent, second, "parent")
            // Le foyer créé à son inscription n'existe plus : même pour son ancien titulaire, 404.
            assertEquals(ErrorCode.NOT_FOUND, client.household(joined, second.householdId).errorCode())
            // Devenu parent : il a sa fiche adulte dans le nouveau foyer.
            val persons = client.householdOf(joined).persons.map { it.kind to it.displayName }.sortedBy { it.second }
            assertEquals(listOf("adult" to "Alix", "adult" to "Camille"), persons)
        }
    }

    @Test
    fun `deja membre, ou un foyer actuel qui n'est pas vide`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.someone(mailbox, "Camille")
            val sacha = client.join(alix, client.someone(mailbox, "Sacha"), "caregiver")

            assertEquals(ErrorCode.ALREADY_MEMBER, client.accept(sacha, client.newInvitation(alix, "parent").token).errorCode())
            // Le foyer d'Alix a un autre membre : il n'est pas vide.
            val fromCamille = client.newInvitation(camille, "parent")
            assertEquals(ErrorCode.ALREADY_IN_HOUSEHOLD, client.accept(alix, fromCamille.token).errorCode())
            // Le refus n'a rien utilisé : l'invitation reste en attente.
            assertEquals(listOf(fromCamille.id), client.householdOf(camille).invitations.map { it.id })
        }
    }

    @Test
    fun `une invitation annulee ou expiree ne sert plus`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val revoked = client.newInvitation(parent, "parent")
            assertEquals(204, client.delete(invitationPath(parent.householdId, revoked.id)) { withBearer(parent.token) }.status.value)
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(revoked.token).errorCode())
            // Déjà annulée : plus rien à annuler.
            assertEquals(404, client.delete(invitationPath(parent.householdId, revoked.id)) { withBearer(parent.token) }.status.value)

            val expiring = client.newInvitation(parent, "caregiver")
            clock.advance(Duration.ofDays(7))
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(expiring.token).errorCode())
            assertEquals(emptyList(), client.householdOf(parent).invitations)
        }
    }

    @Test
    fun `creer un compte depuis une invitation fait rejoindre le foyer a la confirmation`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val invitation = client.newInvitation(parent, "caregiver")
            val sacha = client.someone(mailbox, "Sacha", invitationToken = invitation.token)
            assertEquals(parent.householdId, sacha.householdId)
            assertEquals("caregiver", client.me(sacha).household?.role)

            // Une invitation devenue invalide entre-temps : le compte reçoit son propre foyer.
            val cancelled = client.newInvitation(parent, "parent")
            client.delete(invitationPath(parent.householdId, cancelled.id)) { withBearer(parent.token) }
            val noa = client.someone(mailbox, "Noa", invitationToken = cancelled.token)
            assertNotEquals(parent.householdId, noa.householdId)
            assertEquals("parent", client.me(noa).household?.role)
        }
    }

    @Test
    fun `une nouvelle inscription ne remplace pas l'invitation notee a la premiere`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val inconnu = client.someone(mailbox, "Bastien")
            val email = uniqueEmail("sacha")
            client.signup(signupRequest(email, displayName = "Sacha").copy(invitationToken = client.newInvitation(alix, "parent").token))
            mailbox.awaitEmail(email)
            clock.advance(Duration.ofMinutes(2)) // un e-mail de confirmation par minute et par adresse
            val autre = client.newInvitation(inconnu, "parent")
            assertEquals(202, client.signup(signupRequest(email, displayName = "Sacha").copy(invitationToken = autre.token)).status.value)
            mailbox.awaitEmail(email, n = 2)
            val response = client.post(ApiPaths.AUTH_VERIFY_EMAIL) {
                header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
                setBody(VerifyEmailRequest(token = mailbox.lastTokenFor(email), timezone = "Europe/Paris"))
            }
            assertEquals(alix.householdId, response.body<SessionResponse>().me.household?.id)
            // L'autre lien n'a pas servi : il est toujours en attente.
            assertEquals(HttpStatusCode.OK, client.inspect(autre.token).status)
        }
    }

    @Test
    fun `un jeton mal forme est refuse, et les liens faux sont limites par adresse IP`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect("pas un jeton").errorCode())
            repeat(19) { assertEquals(410, client.inspect("x".repeat(43)).status.value) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.inspect("x".repeat(43)).errorCode())
        }
    }
}
