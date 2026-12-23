package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.newInvitation
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.household.token
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MePerson
import io.ktor.client.call.body
import kotlin.test.Test
import kotlin.test.assertEquals

/** Les fonctions à la carte, par enfant et par parent (B-106 ; écrans H6.3, H7.5, « Fonctions d'un parent »). */
class FeaturesTest {
    @Test
    fun `activer et desactiver une fonction d'un enfant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val on = client.setFeature(parent, lea.id, "growth", true).body<MePerson>()
            assertEquals(listOf("breastfeeding", "bottle", "diapers", "sleep", "medication_temperature", "growth"), on.features)
            val off = client.setFeature(parent, lea.id, "breastfeeding", false).body<MePerson>()
            assertEquals(listOf("bottle", "diapers", "sleep", "medication_temperature", "growth"), off.features)
            // Deux fois la même demande : même résultat.
            assertEquals(off, client.setFeature(parent, lea.id, "breastfeeding", false).body<MePerson>())

            assertEquals(ErrorCode.VALIDATION_FAILED, client.setFeature(parent, lea.id, "contractions", true).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.setFeature(parent, lea.id, "pumping_freezer", true).errorCode())
        }
    }

    @Test
    fun `un parent a ses propres fonctions, et le jour J masque les contractions`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }
            assertEquals(ErrorCode.VALIDATION_FAILED, client.setFeature(parent, adult.id, "sleep", true).errorCode())
            // Une fiche de parent naît avec « Médicaments et température » (décision de Thomas du 2026-12-20).
            assertEquals(listOf("medication_temperature"), adult.features)
            assertEquals(listOf("medication_temperature", "contractions"), client.setFeature(parent, adult.id, "contractions", true).body<MePerson>().features)

            // Deux enfants attendus : la première naissance garde les contractions, la seconde les masque.
            val first = client.newChild(parent, CreateChildRequest(dueDate = "2026-04-10"))
            val second = client.newChild(parent, CreateChildRequest(dueDate = "2026-09-01"))
            // Un choix fait avant le jour J est gardé : pas de tétée pour le premier.
            client.setFeature(parent, first.id, "breastfeeding", false)
            val born = client.birth(parent, first.id, BirthRequest(birthDate = "2026-03-20", displayName = "Lou")).body<MePerson>()
            assertEquals(listOf("bottle", "diapers", "sleep", "medication_temperature"), born.features)
            assertEquals(listOf("medication_temperature", "contractions"), featuresOf(client.householdOf(parent).persons, adult.id))

            client.birth(parent, second.id, BirthRequest(birthDate = "2026-03-29", displayName = "Noé"))
            assertEquals(listOf("medication_temperature"), featuresOf(client.householdOf(parent).persons, adult.id))
            // Elle se réactive à la main (une nouvelle grossesse).
            assertEquals(listOf("medication_temperature", "contractions"), client.setFeature(parent, adult.id, "contractions", true).body<MePerson>().features)
        }
    }

    @Test
    fun `un parent invite a medicaments et temperature des son arrivee, avec un compte deja la ou cree par l'invitation`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val dany = client.join(alix, client.someone(mailbox, "Dany"), "parent")
            val sacha = client.someone(mailbox, "Sacha", invitationToken = client.newInvitation(alix, "parent").token)

            val adults = client.householdOf(alix).persons.filter { it.kind == "adult" }
            assertEquals(setOf(alix.accountId, dany.accountId, sacha.accountId), adults.map { it.accountId }.toSet())
            adults.forEach { assertEquals(listOf("medication_temperature"), it.features, it.displayName) }
        }
    }

    private fun featuresOf(persons: List<MePerson>, id: String) = persons.single { it.id == id }.features
}
