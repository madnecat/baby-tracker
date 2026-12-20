package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.BreastfeedingDetails
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.MedicationDetails
import fr.candelaresi.serelina.domain.event.Pause
import fr.candelaresi.serelina.domain.event.Side
import fr.candelaresi.serelina.domain.event.SideTimes
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.math.BigDecimal
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Le dépôt des saisies (B-107) : `details` en `jsonb` aller-retour, identifiant choisi par le client, minuteurs en cours. */
class EventsTest {
    private val now = Instant.parse("2026-12-20T14:00:00Z")

    private fun feed(person: PersonId, by: AccountId, id: EventId = EventId.random()) = Event(
        id = id,
        personId = person,
        type = EventType.BREASTFEEDING,
        startedAt = now.minusSeconds(600),
        endedAt = null,
        medicationId = null,
        details = BreastfeedingDetails(
            firstSide = Side.LEFT,
            sides = SideTimes(120, 0),
            pauses = listOf(Pause(now.minusSeconds(300), null)),
            quality = null,
            afterFeed = null,
            currentSide = Side.LEFT,
            sideSince = null,
        ),
        enteredBy = by,
    )

    @Test
    fun `une saisie s'ecrit et se relit telle quelle, et un identifiant deja pris n'ecrase rien`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val lea = data.unEnfant(foyer)
            val event = feed(lea, foyer.parent)
            Database(TestPostgres.appSettings).use { db ->
                db.inHousehold(foyer.id) {
                    assertTrue(insertEvent(foyer.id, event, now))
                    assertFalse(insertEvent(foyer.id, event.copy(type = EventType.SLEEP), now))
                    assertEquals(event, lockEvent(foyer.id, event.id)?.event)
                    assertEquals(listOf(event), runningTimers(foyer.id, lea))
                    assertEquals(fr.candelaresi.serelina.domain.person.PersonKind.CHILD, lockPersonForEvents(foyer.id, lea))
                }
            }
        }
    }

    @Test
    fun `le meme identifiant dans un autre foyer est une autre saisie`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val autre = data.unFoyer()
            val id = EventId.random()
            Database(TestPostgres.appSettings).use { db ->
                db.inHousehold(autre.id) { assertTrue(insertEvent(autre.id, feed(data.unEnfant(autre), autre.parent, id), now)) }
                db.inHousehold(foyer.id) {
                    assertNull(lockEvent(foyer.id, id))
                    assertTrue(insertEvent(foyer.id, feed(data.unEnfant(foyer), foyer.parent, id), now))
                }
            }
        }
    }

    @Test
    fun `modifier, supprimer, et la dose d'une fiche de la meme personne seulement`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val lea = data.unEnfant(foyer)
            val tom = data.unEnfant(foyer)
            val medication = MedicationId(data.unMedicament(foyer, lea))
            val event = feed(lea, foyer.parent)
            Database(TestPostgres.appSettings).use { db ->
                db.inHousehold(foyer.id) {
                    insertEvent(foyer.id, event, now)
                    val stopped = event.copy(endedAt = now)
                    updateEvent(foyer.id, stopped, now.plusSeconds(1))
                    assertEquals(stopped, lockEvent(foyer.id, event.id)?.event)
                    assertEquals(emptyList(), runningTimers(foyer.id, lea))
                    deleteEvent(foyer.id, event.id)
                    assertNull(lockEvent(foyer.id, event.id))

                    assertEquals(MedicationDetails(BigDecimal("2.500"), "ml"), medicationDose(foyer.id, lea, medication))
                    assertNull(medicationDose(foyer.id, tom, medication))
                }
            }
        }
    }
}
