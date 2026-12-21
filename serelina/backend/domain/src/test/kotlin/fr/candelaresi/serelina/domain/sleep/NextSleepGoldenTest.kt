package fr.candelaresi.serelina.domain.sleep

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Le portage rend exactement les réponses de la 0.20 (B-112) : `golden-0.20.json` est produit par
 * `serelina/tools/sleep-golden/generate.mjs`, qui fait tourner `web/src/lib/sleep.js` sur les scénarios et les
 * profils générés de la 0.20 (nouveau-né, nuit qui se consolide, siestes, dents, voyage, changement d'heure…).
 */
class NextSleepGoldenTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val cases: List<JsonObject> = Json.parseToJsonElement(
        requireNotNull(javaClass.getResource("/sleep/golden-0.20.json")).readText(),
    ).jsonArray.map { it.jsonObject }

    private fun entries(case: JsonObject) = case.getValue("events").jsonArray.map { e ->
        val a = e.jsonArray
        SleepLogEntry(a[0].jsonPrimitive.content == "sleep", a[1].jsonPrimitive.double, a[2].takeUnless { it is JsonNull }?.jsonPrimitive?.double)
    }

    private fun JsonElement?.text(): String? = if (this == null || this is JsonNull) null else jsonPrimitive.content

    @Test
    fun `les memes reponses que la 0_20, cas par cas`() {
        assertTrue(cases.size >= 40)
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val now = Instant.parse(case.getValue("now").jsonPrimitive.content)
            val dob = case["dateOfBirth"].text()?.let(LocalDate::parse)
            val got = NextSleep.estimate(entries(case), dob, now, zone)
            val want = case.getValue("prediction").jsonObject

            assertEquals(want["state"].text(), got.state.code, "$name : état")
            assertEquals(want["kind"].text(), got.kind?.code, "$name : genre")
            assertEquals(want.getValue("phase").jsonPrimitive.int, got.phase.phase, "$name : phase")
            assertEquals(want.getValue("disturbed").jsonPrimitive.boolean, got.phase.disturbed, "$name : perturbé")
            assertEquals(want["disturbanceReason"].text(), got.phase.disturbanceReason, "$name : raison")
            assertEquals(want["confidence"].text(), got.confidence.code, "$name : confiance")
            assertEquals(want["source"].text() == "personal", got.personal, "$name : source")
            assertEquals(want.getValue("samples").jsonPrimitive.int, got.samples, "$name : observations")
            assertEquals(want.getValue("lowQuality").jsonPrimitive.boolean, got.lowQuality, "$name : qualité")
            assertEquals(want.getValue("staleHistory").jsonPrimitive.boolean, got.staleHistory, "$name : historique arrêté")
            assertEquals(want.getValue("suspectRunningSleep").jsonPrimitive.boolean, got.suspectRunningSleep, "$name : minuteur oublié")
            assertEquals(want["pastTypical"].text() == "true", got.pastTypical, "$name : plus long que d'habitude")
            assertEquals(want["slot"].text(), got.slot?.name?.lowercase(), "$name : moment")
            assertEquals(want.getValue("adjustments").jsonArray.map { it.jsonPrimitive.content }, got.adjustments, "$name : ajustements")
            assertEquals(want.getValue("flags").jsonArray.map { it.jsonPrimitive.content }, got.flags, "$name : drapeaux")
            assertEquals(nightWindow(want["nightWindow"]), got.phase.nightWindow, "$name : nuit mesurée")
            assertEquals(napRegime(want["napRegime"]), got.phase.napRegime, "$name : siestes")
            for (field in listOf("from", "to", "point", "lastWakeAt", "asleepSince")) {
                val expected = want[field].text()?.let(Instant::parse)
                val actual = when (field) {
                    "from" -> got.from
                    "to" -> got.to
                    "point" -> got.point
                    "lastWakeAt" -> got.lastWakeAt
                    else -> got.asleepSince
                }
                if (expected == null || actual == null) {
                    assertEquals(expected, actual, "$name : $field")
                } else {
                    assertTrue(abs(expected.toEpochMilli() - actual.toEpochMilli()) <= 1, "$name : $field $expected ≠ $actual")
                }
            }
            val minutes = want["minutes"].takeUnless { it is JsonNull }?.jsonPrimitive?.double
            assertTrue(minutes == null && got.minutes == null || abs(minutes!! - got.minutes!!) < 1e-6, "$name : minutes $minutes ≠ ${got.minutes}")
        }
    }

    @Test
    fun `memes totaux de sommeil par jour et sur 24 h`() {
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val now = Instant.parse(case.getValue("now").jsonPrimitive.content).toEpochMilli().toDouble()
            val sleeps = SleepIntervals.of(entries(case), now)
            assertEquals(case.getValue("rolling24").jsonPrimitive.long, sleeps.minutesIn(now - DAY_MS, now), "$name : 24 h")
            val clock = SleepClock(zone)
            val perDay = (6 downTo 0).map { i ->
                val start = clock.startOfDay(clock.addDays(now, -i))
                val end = clock.startOfDay(clock.addDays(now, -i + 1))
                sleeps.minutesIn(start, minOf(end, now))
            }
            assertEquals(case.getValue("perDay").jsonArray.map { it.jsonPrimitive.long }, perDay, "$name : par jour")
        }
    }

    private fun nightWindow(e: JsonElement?): NightWindow? = (e as? JsonObject)?.let {
        NightWindow(it.getValue("startHour").jsonPrimitive.int, it.getValue("endHour").jsonPrimitive.int)
    }

    private fun napRegime(e: JsonElement?): NapRegime? = (e as? JsonObject)?.let {
        NapRegime(it.getValue("naps").jsonPrimitive.int, it.getValue("transitioning").jsonPrimitive.boolean)
    }
}
