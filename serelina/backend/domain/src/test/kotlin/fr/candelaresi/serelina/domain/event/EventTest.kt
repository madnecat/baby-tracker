package fr.candelaresi.serelina.domain.event

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.MedicationId
import java.math.BigDecimal
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les règles d'une saisie (B-107) : heures, `details` par type, dose copiée de la fiche, droits d'un aidant. */
class EventTest {
    @Test
    fun `une saisie instantanee finit a son debut`() {
        val bottle = create(draft(EventType.BOTTLE, details = """{"volumeMl":120,"contents":"formula"}""")).ok()
        assertEquals(bottle.startedAt, bottle.endedAt)
        assertEquals(BottleDetails(120, BottleContents.FORMULA), bottle.details)
        assertEquals(json("""{"volumeMl":120,"contents":"formula"}"""), bottle.details.toJson())
        val refused = create(draft(EventType.BOTTLE, end = "13:10:00", details = """{"volumeMl":120}""")).refusal()
        assertEquals(EventRefusal(EventProblem.TIMES_INVALID, "endedAt", "This entry has no duration"), refused)
    }

    @Test
    fun `heures - fin apres le debut, au plus 5 minutes dans le futur`() {
        assertEquals("endedAt", create(draft(EventType.SLEEP, start = "13:00:00", end = "12:00:00")).refusal().field)
        assertEquals(EventProblem.TIMES_INVALID, create(draft(EventType.SLEEP, start = "13:00:00", end = "12:00:00")).refusal().problem)
        // 5 minutes d'avance passent (horloge du téléphone), 6 non.
        create(draft(EventType.DIAPER, start = "14:05:00", details = """{"wet":true}""")).ok()
        assertEquals("startedAt", create(draft(EventType.DIAPER, start = "14:06:00", details = """{"wet":true}""")).refusal().field)
        // Un minuteur ne démarre pas dans le futur ; dans le passé, oui (H2.9).
        assertEquals(EventProblem.TIMES_INVALID, create(draft(EventType.SLEEP, start = "14:01:00")).refusal().problem)
        assertTrue(create(draft(EventType.SLEEP, start = "13:30:00")).ok().isRunning)
    }

    @Test
    fun `heures - une saisie avant l'an 2000 est refusee (debordement des calculs de dates, P-15)`() {
        fun sleepFrom(start: Instant) = EventDraft(EventId.random(), PERSON, EventType.SLEEP, start, null, null, json("{}"))
        // Un minuteur commencé en l'an -5000 (horloge déréglée, client forgé) débordait `Instant.toEpochMilli`
        // dans l'estimation du sommeil : Aujourd'hui, les Tendances, le Journal et l'export tombaient en 500.
        val tooOld = Event.create(sleepFrom(Instant.parse("1999-12-31T23:59:59Z")), ACCOUNT, NOW, null).refusal()
        assertEquals(EventProblem.TIMES_INVALID, tooOld.problem)
        assertEquals("startedAt", tooOld.field)
        // La borne elle-même passe.
        assertTrue(Event.create(sleepFrom(Event.MIN_TIME), ACCOUNT, NOW, null).ok().isRunning)
    }

    @Test
    fun `details stricts - champ inconnu, mauvais type, valeur hors liste`() {
        assertEquals("details.colour", create(draft(EventType.SLEEP, details = """{"colour":"blue"}""")).refusal().field)
        assertEquals("details.volumeMl", create(draft(EventType.BOTTLE, details = """{"volumeMl":"120"}""")).refusal().field)
        assertEquals("details.volumeMl", create(draft(EventType.BOTTLE, details = """{"volumeMl":0}""")).refusal().field)
        assertEquals("details.volumeMl", create(draft(EventType.BOTTLE)).refusal().field)
        assertEquals("details.contents", create(draft(EventType.BOTTLE, details = """{"volumeMl":90,"contents":"juice"}""")).refusal().field)
        assertEquals("details.tenthsC", create(draft(EventType.TEMPERATURE, details = """{"tenthsC":37.8}""")).refusal().field)
        assertEquals(TemperatureDetails(378), create(draft(EventType.TEMPERATURE, details = """{"tenthsC":378}""")).ok().details)
        // L'état d'un minuteur n'est jamais envoyé par le client.
        assertEquals(
            "details.currentSide",
            create(draft(EventType.BREASTFEEDING, details = """{"firstSide":"left","currentSide":"right"}""")).refusal().field,
        )
    }

    @Test
    fun `couche - pipi, selles ou les deux, consistance avec des selles`() {
        assertEquals("details.wet", create(draft(EventType.DIAPER)).refusal().field)
        assertEquals(DiaperDetails(true, true, Consistency.SOFT), create(draft(EventType.DIAPER, details = """{"wet":true,"dirty":true,"consistency":"soft"}""")).ok().details)
        assertEquals("details.consistency", create(draft(EventType.DIAPER, details = """{"wet":true,"consistency":"soft"}""")).refusal().field)
    }

    @Test
    fun `sortie - le lieu est un texte court sans caractere de controle`() {
        assertEquals(OutingDetails("Parc"), create(draft(EventType.OUTING, details = """{"location":"  Parc "}""")).ok().details)
        assertEquals(OutingDetails(null), create(draft(EventType.OUTING, details = """{"location":"  "}""")).ok().details)
        assertEquals("details.location", create(draft(EventType.OUTING, details = """{"location":"a\u0000b"}""")).refusal().field)
        assertEquals("details.location", create(draft(EventType.OUTING, details = """{"location":"${"x".repeat(101)}"}""")).refusal().field)
    }

    @Test
    fun `une prise de medicament vise une fiche et en copie la dose, sauf si la feuille l'a changee`() {
        val fiche = MedicationDetails(BigDecimal("2.5"), "ml")
        val medication = MedicationId.random()
        assertEquals("medicationId", create(draft(EventType.MEDICATION)).refusal().field)
        assertEquals("medicationId", create(draft(EventType.TEMPERATURE, details = """{"tenthsC":378}""", medicationId = medication)).refusal().field)
        assertEquals(fiche, create(draft(EventType.MEDICATION, medicationId = medication), fiche).ok().details)
        val changed = create(draft(EventType.MEDICATION, details = """{"doseAmount":3}""", medicationId = medication), fiche).ok()
        assertEquals(MedicationDetails(BigDecimal("3"), "ml"), changed.details)
        assertEquals(json("""{"doseAmount":3,"doseUnit":"ml"}"""), changed.details.toJson())
        assertEquals("details.doseAmount", create(draft(EventType.MEDICATION, details = """{"doseAmount":-1}""", medicationId = medication), fiche).refusal().field)
        assertEquals("details.doseAmount", create(draft(EventType.MEDICATION, details = """{"doseAmount":1.2345}""", medicationId = medication), fiche).refusal().field)
    }

    @Test
    fun `une tetee notee apres coup ne compte pas plus de temps qu'elle n'a dure`() {
        val feed = create(draft(EventType.BREASTFEEDING, "13:00:00", "13:20:00", """{"firstSide":"left","sides":{"left":600,"right":600},"quality":"efficient"}""")).ok()
        assertEquals(SideTimes(600, 600), feed.feed.sides)
        assertEquals(FeedQuality.EFFICIENT, feed.feed.quality)
        assertEquals("details.sides", create(draft(EventType.BREASTFEEDING, "13:00:00", "13:15:00", """{"sides":{"left":600,"right":600}}""")).refusal().field)
        // Sans répartition (« les deux » de la 0.20) : permis.
        assertNull(create(draft(EventType.BREASTFEEDING, "13:00:00", "13:15:00")).ok().feed.sides)
    }

    @Test
    fun `PATCH - les champs envoyes remplacent les anciens, null retire`() {
        val feed = create(draft(EventType.BREASTFEEDING, "13:00:00", "13:20:00", """{"firstSide":"left","quality":"dozed"}""")).ok()
        val patched = feed.correct(EventChanges(null, null, json("""{"quality":null,"afterFeed":"still_hungry"}""")), NOW).ok()
        assertNull(patched.feed.quality)
        assertEquals(AfterFeed.STILL_HUNGRY, patched.feed.afterFeed)
        assertEquals(Side.LEFT, patched.feed.firstSide)
        assertEquals("details.pauses", feed.correct(EventChanges(null, null, json("""{"pauses":[]}""")), NOW).refusal().field)
    }

    @Test
    fun `PATCH - corriger les heures (H2_11)`() {
        val sleep = create(draft(EventType.SLEEP, "12:00:00", "13:00:00")).ok()
        val moved = sleep.correct(EventChanges(at("11:45:00"), at("13:05:00"), null), NOW).ok()
        assertEquals(at("11:45:00") to at("13:05:00"), moved.startedAt to moved.endedAt)
        assertEquals(EventProblem.TIMES_INVALID, sleep.correct(EventChanges(at("13:30:00"), null, null), NOW).refusal().problem)
        // Une saisie instantanée se déplace d'un bloc.
        val diaper = create(draft(EventType.DIAPER, "12:00:00", details = """{"dirty":true}""")).ok()
        val diaperMoved = diaper.correct(EventChanges(at("11:50:00"), null, null), NOW).ok()
        assertEquals(diaperMoved.startedAt, diaperMoved.endedAt)
    }

    @Test
    fun `PATCH - une fin donnee a un minuteur l'arrete`() {
        val sleep = create(draft(EventType.SLEEP, "13:00:00")).ok()
        val stopped = sleep.correct(EventChanges(null, at("13:40:00"), null), NOW).ok()
        assertFalse(stopped.isRunning)
        assertEquals(at("13:40:00"), stopped.endedAt)
    }

    @Test
    fun `un aidant change ses saisies et les minuteurs en cours ou tout juste arretes, ne supprime que les siennes`() {
        val other = AccountId.random()
        val bottle = create(draft(EventType.BOTTLE, details = """{"volumeMl":120}""")).ok()
        val sleep = create(draft(EventType.SLEEP)).ok()
        assertTrue(bottle.caregiverMayChange(ACCOUNT, NOW))
        assertFalse(bottle.caregiverMayChange(other, NOW))
        assertTrue(sleep.caregiverMayChange(other, NOW))
        assertTrue(create(draft(EventType.SLEEP, end = "13:50:00")).ok().caregiverMayChange(other, NOW))
        assertFalse(create(draft(EventType.SLEEP, end = "13:40:00")).ok().caregiverMayChange(other, NOW))
        assertFalse(sleep.caregiverMayDelete(other))
        assertTrue(sleep.caregiverMayDelete(ACCOUNT))
    }

    @Test
    fun `PATCH - les cotes d'une tetee terminee ne depassent pas sa duree`() {
        val feed = create(draft(EventType.BREASTFEEDING, start = "13:00:00", end = "13:30:00", details = """{"firstSide":"left"}""")).ok()
        val refused = feed.correct(EventChanges(null, null, json("""{"sides":{"left":1500,"right":600}}""")), NOW).refusal()
        assertEquals("details.sides", refused.field)
        feed.correct(EventChanges(null, null, json("""{"sides":{"left":1200,"right":600}}""")), NOW).ok()
    }

    @Test
    fun `une saisie reprise de la 0_20 passe les memes verifications, sans auteur si besoin`() {
        fun imported(draft: EventDraft) = Event.imported(draft, enteredBy = null, now = NOW)
        val feed = imported(draft(EventType.BREASTFEEDING, end = "13:20:00", details = """{"firstSide":"left","sides":{"left":1200,"right":0}}""")).ok()
        assertNull(feed.enteredBy)
        assertEquals(at("13:20:00"), feed.endedAt)
        assertEquals("details.sides", imported(draft(EventType.BREASTFEEDING, end = "13:10:00", details = """{"sides":{"left":1200,"right":0}}""")).refusal().field)
        assertEquals("endedAt", imported(draft(EventType.SLEEP)).refusal().field)
        assertEquals(EventProblem.TIMES_INVALID, imported(draft(EventType.SLEEP, end = "12:00:00")).refusal().problem)
        assertEquals(EventProblem.TIMES_INVALID, imported(draft(EventType.SLEEP, end = "15:00:00")).refusal().problem)
        assertEquals("details.wet", imported(draft(EventType.DIAPER, end = "13:00:00")).refusal().field)
    }
}
