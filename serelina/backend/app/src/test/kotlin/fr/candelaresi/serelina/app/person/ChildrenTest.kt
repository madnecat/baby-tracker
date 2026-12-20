package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.inspect
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.household.newInvitation
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.household.token
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateChildRequest
import io.ktor.client.call.body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ajouter, modifier, faire naître et supprimer un enfant (B-106 ; api.md « Personnes et fonctions à la carte »). */
class ChildrenTest {
    private val essentials = listOf("breastfeeding", "bottle", "diapers", "sleep", "medication_temperature")

    @Test
    fun `un parent ajoute un enfant ne, avec les essentiels actives d'office`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            assertEquals(Triple("child", "Léa", "female"), Triple(lea.kind, lea.displayName, lea.sex))
            assertEquals("2026-01-12" to null, lea.birthDate to lea.dueDate)
            assertEquals(essentials, lea.features)
            // Il apparaît dans le foyer et dans `GET /me`, avant la fiche adulte, avec ses fonctions.
            assertEquals(listOf(lea.id), client.householdOf(parent).persons.filter { it.kind == "child" }.map { it.id })
            assertEquals(lea, client.me(parent).household!!.persons.first())
        }
    }

    @Test
    fun `un enfant a venir peut ne pas avoir de prenom, et le jour J l'enregistre`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val bebe = client.newChild(parent, CreateChildRequest(dueDate = "2026-06-01"))
            assertNull(bebe.displayName)
            assertEquals("unspecified" to "2026-06-01", bebe.sex to bebe.dueDate)
            assertEquals(essentials, bebe.features)
            // L'invitation ne montre pas de prénom vide : « le foyer de Alix ».
            val invitation = client.newInvitation(parent, "caregiver")
            assertEquals(emptyList(), client.inspect(invitation.token).body<InvitationInspectResponse>().childrenNames)

            assertEquals(ErrorCode.VALIDATION_FAILED, client.birth(parent, bebe.id, BirthRequest(birthDate = "2026-03-28")).errorCode())
            val response = client.birth(parent, bebe.id, BirthRequest(birthDate = "2026-03-28", displayName = "Jules", sex = "male"))
            assertEquals(200, response.status.value)
            val jules = response.body<MePerson>()
            assertEquals(Triple("Jules", "male", "2026-03-28"), Triple(jules.displayName, jules.sex, jules.birthDate))
            // La date prévue reste (âge corrigé d'un prématuré, B-109).
            assertEquals("2026-06-01", jules.dueDate)
            assertEquals(ErrorCode.ALREADY_BORN, client.birth(parent, bebe.id, BirthRequest(birthDate = "2026-03-28", displayName = "Jules")).errorCode())
        }
    }

    @Test
    fun `les dates sont jugees dans le fuseau du foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            // Le 29 mars à 01:30 UTC : déjà le 29 à Paris, encore le 28 à Los Angeles.
            val paris = client.someone(mailbox, "Alix", timezone = "Europe/Paris")
            val losAngeles = client.someone(mailbox, "Noa", timezone = "America/Los_Angeles")
            val today = CreateChildRequest(displayName = "Léa", birthDate = "2026-03-29")
            assertEquals(201, client.addChild(paris, today).status.value)
            val refused = client.addChild(losAngeles, today)
            assertEquals(ErrorCode.VALIDATION_FAILED, refused.errorCode())
        }
    }

    @Test
    fun `les demandes mal formees sont refusees avec leur champ`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val cases = listOf(
                CreateChildRequest(displayName = "Léa") to "birthDate",
                CreateChildRequest(displayName = "Léa", birthDate = "2026-01-12", dueDate = "2026-04-01") to "dueDate",
                CreateChildRequest(birthDate = "2026-01-12") to "displayName",
                CreateChildRequest(displayName = "Léa", birthDate = "12/01/2026") to "birthDate",
                CreateChildRequest(displayName = "Léa", birthDate = "2026-01-12", sex = "girl") to "sex",
                CreateChildRequest(displayName = "Léa", birthDate = "2026-01-12", growthReference = "x") to "growthReference",
                CreateChildRequest(dueDate = "2028-01-01") to "dueDate",
            )
            for ((request, field) in cases) {
                val error = client.addChild(parent, request).body<fr.candelaresi.serelina.contract.ApiError>()
                assertEquals(ErrorCode.VALIDATION_FAILED to field, error.code to error.field, "$request")
            }
        }
    }

    @Test
    fun `modifier le profil d'un enfant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val child = client.newChild(parent, CreateChildRequest(displayName = "Camille", birthDate = "2026-02-01"))
            val edited = client.editChild(parent, child.id, UpdateChildRequest(growthReference = "male")).body<MePerson>()
            assertEquals("Camille" to "male", edited.displayName to edited.growthReference)
            val renamed = client.editChild(parent, child.id, UpdateChildRequest(displayName = "Cami", sex = "female")).body<MePerson>()
            // La référence OMS est gardée (« demandée une seule fois », même si l'on revient à « non précisé »).
            assertEquals(Triple("Cami", "female", "male"), Triple(renamed.displayName, renamed.sex, renamed.growthReference))
            assertEquals(ErrorCode.VALIDATION_FAILED, client.editChild(parent, child.id, UpdateChildRequest(displayName = "Ca\u0000mi")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.editChild(parent, child.id, UpdateChildRequest(displayName = " ")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.editChild(parent, child.id, UpdateChildRequest(dueDate = "2026-04-01")).errorCode())
            // La fiche adulte n'est pas un enfant : ces routes ne la voient pas.
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }
            assertEquals(ErrorCode.NOT_FOUND, client.editChild(parent, adult.id, UpdateChildRequest(displayName = "X")).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.deleteChild(parent, adult.id).errorCode())
        }
    }

    @Test
    fun `supprimer un enfant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val child = client.newChild(parent)
            assertEquals(204, client.deleteChild(parent, child.id).status.value)
            assertEquals(listOf("adult"), client.householdOf(parent).persons.map { it.kind })
            assertEquals(ErrorCode.NOT_FOUND, client.deleteChild(parent, child.id).errorCode())
        }
    }

    @Test
    fun `un aidant voit les enfants et leurs fonctions mais ne les change pas, un autre foyer recoit 404`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val child = client.newChild(parent)
            val nounou = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")
            val stranger = client.someone(mailbox, "Noa")

            assertEquals(listOf(child), client.me(nounou).household!!.persons)
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.addChild(nounou, CreateChildRequest(dueDate = "2026-06-01")).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.editChild(nounou, child.id, UpdateChildRequest(displayName = "X")).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.deleteChild(nounou, child.id).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.setFeature(nounou, child.id, "sleep", false).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.birth(nounou, child.id, BirthRequest(birthDate = "2026-03-28", displayName = "X")).errorCode())

            // Un autre foyer : 404, que ce soit par son foyer ou par celui de l'enfant.
            assertEquals(ErrorCode.NOT_FOUND, client.deleteChild(stranger, child.id, parent.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.deleteChild(stranger, child.id).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.setFeature(stranger, child.id, "sleep", false).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.editChild(stranger, child.id, UpdateChildRequest(displayName = "X"), parent.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.editChild(stranger, child.id, UpdateChildRequest(displayName = "X")).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.birth(stranger, child.id, BirthRequest(birthDate = "2026-03-28", displayName = "X"), parent.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.birth(stranger, child.id, BirthRequest(birthDate = "2026-03-28", displayName = "X")).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.deleteChild(parent, "pas-un-uuid").errorCode())
            assertEquals(listOf(child.id), client.householdOf(parent).persons.filter { it.kind == "child" }.map { it.id })
        }
    }
}
