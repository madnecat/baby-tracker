package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.contract.TrendsResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Tendances, Journal et préférences d'affichage (B-112). Horloge des tests : 29 mars 2026, 01:30Z (03:30 à Paris,
// la nuit du passage à l'heure d'été). Léa dort le 28 de 18:30Z à 22:00Z, puis de 22:25Z à 01:00Z.
class InsightsTest {
    private suspend fun HttpClient.sleeps(parent: Someone, lea: String) {
        newEvent(parent, putRequest(lea, "sleep", "2026-03-28T18:30:00Z", "2026-03-28T22:00:00Z"))
        newEvent(parent, putRequest(lea, "breastfeeding", "2026-03-28T22:00:00Z", "2026-03-28T22:20:00Z", """{"firstSide":"left","sides":{"left":600,"right":600}}"""))
        newEvent(parent, putRequest(lea, "sleep", "2026-03-28T22:25:00Z", "2026-03-29T01:00:00Z"))
        newEvent(parent, putRequest(lea, "diaper", "2026-03-29T01:05:00Z", details = """{"wet":true}"""))
    }

    @Test
    fun `tendances - sept jours glissants, sommeil coupe a minuit, moyenne sur les jours finis`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.sleeps(parent, lea)

            val response = client.trends(parent, lea)
            assertEquals(200, response.status.value)
            val trends = response.body<TrendsResponse>()
            assertEquals("7d", trends.period)
            // Par défaut, trois graphiques (H4.1) ; la température reste dans le catalogue (H4.5).
            assertEquals(listOf("sleep", "feeds", "diapers"), trends.charts.map { it.chart })
            assertTrue("temperature" in trends.available)
            assertEquals((23..29).map { "2026-03-$it" }, trends.dates)

            val sleep = trends.charts.single { it.chart == "sleep" }
            val minutes = sleep.series.single { it.key == "minutes" }
            // Le 28 : 19:30 → 23:00 puis 23:25 → minuit (heure d'hiver) ; le 29 : minuit → 03:00 (heure d'été).
            assertEquals(listOf(245L, 120L), minutes.values.takeLast(2))
            assertEquals(List(5) { null }, minutes.values.take(5), "Rien avant la première saisie (pas de zéros)")
            assertEquals(245.0, minutes.average, "Seul le 28 est un jour fini depuis la première saisie")
            assertEquals(listOf(2L, 0L), sleep.series.single { it.key == "count" }.values.takeLast(2))
            // 19:30 → 23:00 : les 25 min d'éveil le séparent du suivant.
            assertEquals(210.0, sleep.figures.single { it.key == "longestNightSleepMinutes" }.value)

            // Un seul graphique (H4.4) et les erreurs.
            val one = client.trends(parent, lea, period = "30d", chart = "diapers").body<TrendsResponse>()
            assertEquals(listOf("diapers") to 30, one.charts.map { it.chart } to one.dates.size)
            assertEquals(400, client.trends(parent, lea, period = "1y").status.value)
            assertEquals(400, client.trends(parent, lea, chart = "weather").status.value)
            assertEquals(404, client.trends(parent, lea, chart = "tummy_time").status.value)
        }
    }

    @Test
    fun `le plus long sommeil des tendances est celui d'une nuit, jamais une sieste`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.sleeps(parent, lea)
            // Une sieste de 4 h, plus longue que la nuit.
            client.newEvent(parent, putRequest(lea, "sleep", "2026-03-28T10:00:00Z", "2026-03-28T14:00:00Z"))

            val sleep = client.trends(parent, lea, chart = "sleep").body<TrendsResponse>().charts.single()
            assertEquals(210.0, sleep.figures.single { it.key == "longestNightSleepMinutes" }.value)
        }
    }

    @Test
    fun `les tetees sans repartition sont comptees a part`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.sleeps(parent, lea)
            client.newEvent(parent, putRequest(lea, "breastfeeding", "2026-03-28T10:00:00Z", "2026-03-28T10:20:00Z", """{"firstSide":"left"}"""))

            val figures = client.trends(parent, lea, chart = "breast_sides").body<TrendsResponse>().charts.single().figures.associate { it.key to it.value }
            assertEquals(50.0, figures["leftPercent"])
            assertEquals(1.0, figures["feedsWithoutSides"])
        }
    }

    @Test
    fun `tendances sur 30 jours - la nuit qui finit le matin du premier jour compte en entier`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.setFeature(parent, lea, "night_and_naps", true)
            // Premier jour des 30 jours : le 28 février. Sa nuit commence le 27 à 19:00 (18:00Z).
            client.newEvent(parent, putRequest(lea, "sleep", "2026-02-27T18:30:00Z", "2026-02-27T21:30:00Z"))
            client.newEvent(parent, putRequest(lea, "sleep", "2026-02-27T22:00:00Z", "2026-02-28T05:00:00Z"))

            val trends = client.trends(parent, lea, period = "30d", chart = "night_and_naps").body<TrendsResponse>()
            assertEquals("2026-02-28", trends.dates.first())
            assertEquals(180L + 420L, trends.charts.single().series.single { it.key == "night" }.values.first())
        }
    }

    @Test
    fun `une fonction coupee ne s'affiche plus - Aujourd'hui, Journal`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.sleeps(parent, lea)
            client.setFeature(parent, lea, "diapers", false)

            val today = client.todayOf(parent, lea)
            assertTrue("diaper" !in today.quickEntry.types)
            assertNull(today.lastTimes?.diaper)
            val day = client.journalDay(parent, lea, date = "2026-03-29").body<JournalDayResponse>()
            assertTrue(day.entries.none { it.event.type == "diaper" })
            assertEquals(400, client.journalDay(parent, lea, type = "diapers").status.value)
            assertEquals(400, client.journalPeriod(parent, lea, "week", types = "sleep,diapers").status.value)
            assertEquals(400, client.journalPeriod(parent, lea, "week", types = ",").status.value)
            assertEquals(400, client.journalPeriod(parent, lea, "month", measure = "diapers").status.value)
        }
    }

    @Test
    fun `tendances et journal - parents seulement, les graphiques choisis suivent les preferences du compte`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            assertEquals(403, client.trends(nanny, lea).status.value)
            assertEquals(403, client.journalDay(nanny, lea).status.value)
            assertEquals(403, client.journalPeriod(nanny, lea, "week").status.value)

            // Une fiche adulte n'a, par défaut, que la température.
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            assertEquals(listOf("temperature"), client.trends(parent, adult).body<TrendsResponse>().charts.map { it.chart })

            // « Croissance » n'est pas d'office : l'activer la montre, sans passer par « Personnaliser ».
            client.setFeature(parent, lea, "growth", true)
            assertEquals(listOf("sleep", "feeds", "diapers", "growth"), client.trends(parent, lea).body<TrendsResponse>().charts.map { it.chart })

            val chosen = PatchDisplayPreferencesRequest(trendCharts = listOf("diapers", "sleep"))
            assertEquals(200, client.savePreferences(parent, chosen).status.value)
            assertEquals(listOf("diapers", "sleep"), client.trends(parent, lea).body<TrendsResponse>().charts.map { it.chart })
            // Le même choix ne donne rien pour sa fiche adulte : ses graphiques par défaut (la température).
            assertEquals(listOf("temperature"), client.trends(parent, adult).body<TrendsResponse>().charts.map { it.chart })

            // La carte « Croissance (OMS) » se place comme les autres (H4.5), sans données ici (`…/growth`).
            assertEquals(200, client.savePreferences(parent, PatchDisplayPreferencesRequest(trendCharts = listOf("growth", "sleep"))).status.value)
            val withGrowth = client.trends(parent, lea).body<TrendsResponse>()
            assertEquals(listOf("growth", "sleep"), withGrowth.charts.map { it.chart })
            assertTrue(withGrowth.charts.first().series.isEmpty() && "growth" in withGrowth.available)

        }
    }

    @Test
    fun `journal - un jour en couloirs, filtre par type, semaine en colonnes`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.sleeps(parent, lea)

            val day = client.journalDay(parent, lea, date = "2026-03-28").body<JournalDayResponse>()
            assertEquals("2026-03-27T23:00:00Z" to "2026-03-28T23:00:00Z", day.from to day.to)
            val sleepLane = day.lanes.single { it.group == "sleep" }
            assertEquals(listOf("2026-03-28T18:30:00Z", "2026-03-28T22:25:00Z"), sleepLane.segments.map { it.from })
            assertEquals(3, day.entries.size, "Les saisies qui commencent ce jour-là")

            val feeds = client.journalDay(parent, lea, date = "2026-03-28", type = "feeds").body<JournalDayResponse>()
            assertEquals(listOf("breastfeeding"), feeds.entries.map { it.event.type })
            assertEquals(400, client.journalDay(parent, lea, date = "28/03/2026").status.value)

            // Une prise porte l'id de sa fiche : son nom vient à côté, seulement les jours où il y en a une.
            assertTrue(day.medicationNames.isEmpty())
            val syrup = client.newMedication(parent, lea, MedicationRequest(presetKey = "paracetamol", doseAmount = 2.5, doseUnit = "ml"))
            client.newEvent(parent, putRequest(lea, "medication", "2026-03-28T12:00:00Z", medicationId = syrup.id))
            val dosed = client.journalDay(parent, lea, date = "2026-03-28").body<JournalDayResponse>()
            assertEquals(listOf(syrup.id to "paracetamol"), dosed.medicationNames.map { it.id to it.presetKey })

            // La semaine montre le sommeil et les repas par défaut (H3.3) ; les couches sur demande.
            val week = client.journalPeriod(parent, lea, "week").body<JournalPeriodResponse>()
            assertEquals((23..29).map { "2026-03-$it" }, week.dates)
            assertEquals(7, week.columns.size)
            assertTrue(week.columns.flatMap { it.dots }.none { "diaper" in it.types })
            val withDiapers = client.journalPeriod(parent, lea, "week", types = "sleep,feeds,diapers").body<JournalPeriodResponse>()
            assertTrue(withDiapers.columns.single { it.date == "2026-03-29" }.dots.any { "diaper" in it.types })

            val month = client.journalPeriod(parent, lea, "month", measure = "sleep").body<JournalPeriodResponse>()
            assertEquals("sleep", month.measure)
            assertEquals(400, client.journalPeriod(parent, lea, "year").status.value)
        }
    }

    @Test
    fun `preferences d'affichage - par compte, validees, enfant seulement pour l'aidant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")

            assertEquals(DisplayPreferencesBody(), client.preferences(parent).body<DisplayPreferencesBody>())

            val mine = DisplayPreferencesBody(
                displayedPersonId = lea,
                todayCards = TodayCardsPreferences(mode = "fixed", order = listOf("lastTimes", "nightSummary"), hidden = listOf("upcoming")),
                dismissedSuggestions = listOf("night_and_naps"),
            )
            val saved = client.savePreferences(parent, PatchDisplayPreferencesRequest(mine.displayedPersonId, mine.todayCards, dismissedSuggestions = mine.dismissedSuggestions))
            assertEquals(200, saved.status.value)
            assertEquals(mine, saved.body<DisplayPreferencesBody>())
            assertEquals(mine, client.preferences(parent).body<DisplayPreferencesBody>())

            // Un champ absent ne change pas.
            val charts = client.savePreferences(parent, PatchDisplayPreferencesRequest(trendCharts = listOf("sleep"))).body<DisplayPreferencesBody>()
            assertEquals(mine.copy(trendCharts = listOf("sleep")), charts)

            // Celles de l'aidant sont à lui ; il n'affiche qu'un enfant.
            assertEquals(DisplayPreferencesBody(), client.preferences(nanny).body<DisplayPreferencesBody>())
            assertEquals(400, client.savePreferences(nanny, PatchDisplayPreferencesRequest(displayedPersonId = adult)).status.value)
            assertEquals(200, client.savePreferences(nanny, PatchDisplayPreferencesRequest(displayedPersonId = lea)).status.value)
            assertEquals(lea, assertNotNull(client.preferences(nanny).body<DisplayPreferencesBody>().displayedPersonId))
            assertEquals(charts, client.preferences(parent).body<DisplayPreferencesBody>())

            // Codes inconnus et carte non masquable.
            val unknownCard = PatchDisplayPreferencesRequest(todayCards = TodayCardsPreferences(order = listOf("weather")))
            assertEquals(400, client.savePreferences(parent, unknownCard).status.value)
            val fixedFever = PatchDisplayPreferencesRequest(todayCards = TodayCardsPreferences(hidden = listOf("fever")))
            assertEquals(400, client.savePreferences(parent, fixedFever).status.value)
            assertEquals(400, client.savePreferences(parent, PatchDisplayPreferencesRequest(trendCharts = listOf("weather"))).status.value)
        }
    }
}
