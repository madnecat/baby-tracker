package fr.candelaresi.serelina.app.contraction

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.event.deleteEvent
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// L'horloge des tests est le 2026-03-29 à 01:30 UTC (FIXED_CLOCK) : les contractions ont lieu un peu avant.

private suspend fun HttpClient.contractions(who: Someone, personId: String, series: String? = null): HttpResponse =
    get(ApiPaths.HOUSEHOLD_PERSON_CONTRACTIONS.replace("{householdId}", who.householdId).replace("{personId}", personId)) {
        withBearer(who.token)
        series?.let { parameter("series", it) }
    }

private fun contraction(personId: String, start: String, end: String?, intensity: String? = null) =
    putRequest(personId, "contraction", startedAt = start, endedAt = end, details = intensity?.let { """{"intensity":"$it"}""" } ?: "{}")

class ContractionsTest {
    @Test
    fun `series, derniere heure, contraction en cours et serie ouverte`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            assertEquals(200, client.setFeature(parent, adult, "contractions", true).status.value)

            val empty = client.contractions(parent, adult).body<ContractionsResponse>()
            assertEquals(0 to emptyList(), empty.lastHour.count to empty.series)
            assertNull(empty.selected)

            // Une fausse alerte la veille au soir, puis une série cette nuit (32 min de calme avant la dernière).
            val alert = client.newEvent(parent, contraction(adult, "2026-03-28T20:00:00Z", "2026-03-28T20:00:40Z", "strong"))
            client.newEvent(parent, contraction(adult, "2026-03-29T00:40:00Z", "2026-03-29T00:41:00Z"))
            client.newEvent(parent, contraction(adult, "2026-03-29T00:46:00Z", "2026-03-29T00:47:10Z"))
            client.newEvent(parent, contraction(adult, "2026-03-29T00:52:00Z", "2026-03-29T00:52:50Z", "mild"))
            val running = client.newEvent(parent, contraction(adult, "2026-03-29T01:25:00Z", null))

            val read = client.contractions(parent, adult)
            assertEquals(200, read.status.value)
            val body = read.body<ContractionsResponse>()
            assertEquals("2026-03-29T01:30:00Z", body.serverNow)
            assertEquals(listOf<Number?>(60, 4, 900L, 60L), listOf<Number?>(body.lastHour.minutes, body.lastHour.count, body.lastHour.meanGapSeconds, body.lastHour.meanDurationSeconds))
            assertEquals(120 to 4, body.lastTwoHours.minutes to body.lastTwoHours.count)

            val last = assertNotNull(body.last)
            assertEquals(running.id, last.id)
            assertNull(last.durationSeconds)
            assertEquals(33L * 60, last.gapSeconds) // « 33 min depuis le début de la précédente »

            assertEquals(listOf(4, 1), body.series.map { it.count })
            val (tonight, yesterday) = body.series
            assertEquals(true to false, tonight.ongoing to yesterday.ongoing)
            assertNull(tonight.endedAt)
            assertEquals("2026-03-28T20:00:40Z", yesterday.endedAt)
            assertEquals(alert.id, yesterday.id)
            val gaps = assertNotNull(tonight.gaps)
            assertEquals(listOf(360L, 1980L, 360L, 1980L, 900L), listOf(gaps.firstSeconds, gaps.lastSeconds, gaps.minSeconds, gaps.maxSeconds, gaps.meanSeconds))
            val durations = assertNotNull(tonight.durations)
            assertEquals(60L to 50L, durations.firstSeconds to durations.lastSeconds)
            assertNull(yesterday.gaps)

            val selected = assertNotNull(body.selected)
            assertEquals(tonight, selected.summary)
            assertEquals(listOf(null, 360L, 360L, 1980L), selected.contractions.map { it.gapSeconds })
            assertEquals(listOf(null, null, "mild", null), selected.contractions.map { it.intensity })

            // Ouvrir l'ancienne série par l'identifiant d'une de ses contractions.
            val opened = client.contractions(parent, adult, series = alert.id).body<ContractionsResponse>()
            assertEquals(alert.id, opened.selected?.summary?.id)
            assertEquals("strong", opened.selected?.contractions?.single()?.intensity)
            assertEquals(40L, opened.selected?.contractions?.single()?.durationSeconds)

            // Par n'importe quelle contraction de la série (ici la 3e) ; supprimée, elle n'ouvre plus rien.
            val third = selected.contractions[2].id
            assertEquals(tonight.id, client.contractions(parent, adult, series = third).body<ContractionsResponse>().selected?.summary?.id)
            assertEquals(204, client.deleteEvent(parent, third).status.value)
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, adult, series = third).errorCode())
        }
    }

    @Test
    fun `refus - serie inconnue ou mal formee, enfant, aidant, lisible apres le retrait de la fonction`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            client.setFeature(parent, adult, "contractions", true)
            client.newEvent(parent, contraction(adult, "2026-03-29T01:00:00Z", "2026-03-29T01:01:00Z"))

            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, adult, series = UUID.randomUUID().toString()).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.contractions(parent, adult, series = "pas-un-id").errorCode())

            val lea = client.newChild(parent)
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, lea.id).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, UUID.randomUUID().toString()).errorCode())

            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.contractions(nanny, adult).errorCode())
            // Les droits passent avant la lecture de ?series= : jamais 400 pour l'aidant.
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.contractions(nanny, adult, series = "pas-un-id").errorCode())

            // Isolation : une autre fiche du foyer, un autre foyer, une saisie qui n'est pas une contraction.
            val other = client.join(parent, client.someone(mailbox, "Charlie"), "parent")
            val otherAdult = client.householdOf(parent).persons.single { it.kind == "adult" && it.id != adult }.id
            client.setFeature(parent, otherAdult, "contractions", true)
            val theirs = client.newEvent(other, contraction(otherAdult, "2026-03-29T01:10:00Z", "2026-03-29T01:11:00Z"))
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, adult, series = theirs.id).errorCode())
            val bottle = client.newEvent(parent, putRequest(lea.id, "bottle", startedAt = "2026-03-29T01:00:00Z", details = """{"volumeMl":90,"contents":"formula"}"""))
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, adult, series = bottle.id).errorCode())

            val elsewhere = client.someone(mailbox, "Robin")
            val elsewhereAdult = client.householdOf(elsewhere).persons.single { it.kind == "adult" }.id
            client.setFeature(elsewhere, elsewhereAdult, "contractions", true)
            val foreign = client.newEvent(elsewhere, contraction(elsewhereAdult, "2026-03-29T01:00:00Z", "2026-03-29T01:01:00Z"))
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, elsewhereAdult).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(parent, adult, series = foreign.id).errorCode())

            val stranger = client.someone(mailbox, "Noa")
            assertEquals(ErrorCode.NOT_FOUND, client.contractions(stranger.copy(householdId = parent.householdId), adult).errorCode())

            // Après la naissance, la fonction se masque ; l'historique reste lisible.
            assertEquals(200, client.setFeature(parent, adult, "contractions", false).status.value)
            val after = client.contractions(parent, adult)
            assertEquals(200, after.status.value)
            assertEquals(1, after.body<ContractionsResponse>().series.single().count)
        }
    }
}
