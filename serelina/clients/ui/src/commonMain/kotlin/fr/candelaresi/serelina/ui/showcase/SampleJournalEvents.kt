package fr.candelaresi.serelina.ui.showcase

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Assez pour comparer un mois au précédent. */
private const val DAYS = 70

/** Les saisies d'exemple, proches de la planche H3.1 : une journée qui se répète, avec quelques minutes d'écart. */
internal fun sampleJournalEvents(person: MePerson, clock: HouseholdClock): List<EventResponse> {
    val now = clock.now()
    return (0 until DAYS).flatMap { ago ->
        val date = clock.today().minus(ago, DateTimeUnit.DAY)
        with(SampleJournalDay(person.id, date, date.atStartOfDayIn(clock.timeZone), now)) { if (person.isAdult) adult() else child() }
    }.filterNotNull()
}

private val MePerson.isAdult get() = kind == "adult"

private class SampleJournalDay(private val personId: String, private val date: LocalDate, private val midnight: Instant, private val now: Instant) {
    /** De 0 à 40 min, toujours le même pour un jour. */
    private val drift = date.day * 7 % 5 * 10

    fun child() = listOf(
        lasting(EventKind.Sleep, 3, 10, 130 + drift),
        lasting(EventKind.Sleep, 6, 55, 75 + drift),
        lasting(EventKind.Sleep, 11, 10, 65),
        lasting(EventKind.Outing, 14, 10, 120),
        lasting(EventKind.Sleep, 14, 20, 70),
        lasting(EventKind.Sleep, 20, 20 + drift / 2, 370 - drift),
        lasting(EventKind.TummyTime, 10, 20, 10).takeIf { date.day % 2 == 0 },
        feed(2, 45, left = 11, right = 9),
        feed(6, 20, left = 0, right = 18),
        feed(12, 30, left = 15, right = 12, pause = 3),
        feed(16, 40, left = 10, right = 8),
        feed(19, 40, left = 14, right = 10),
        instant(EventKind.Bottle, 9, 30) { put("volumeMl", 120); put("contents", "formula") },
        diaper(6, 45, dirty = true),
        diaper(9, 5, dirty = false),
        diaper(12, 40, dirty = false),
        diaper(17, 5, dirty = date.day % 3 == 0),
        instant(EventKind.Medication, 18, 15, "vitamin_d") { put("doseAmount", 3); put("doseUnit", "drop") },
        instant(EventKind.Temperature, 18, 30) { put("tenthsC", 372) }.takeIf { date.day % 6 == 0 },
    )

    fun adult() = listOf(
        instant(EventKind.Medication, 8, 5, "paracetamol") { put("doseAmount", 1); put("doseUnit", "g") },
        instant(EventKind.Temperature, 10, 45) { put("tenthsC", 372) },
    )

    private fun lasting(kind: EventKind, hour: Int, minute: Int, length: Int) = event(kind, hour, minute, length)

    private fun instant(kind: EventKind, hour: Int, minute: Int, medicationId: String? = null, details: JsonObjectBuilder.() -> Unit) = event(kind, hour, minute, 0, medicationId, details)

    private fun diaper(hour: Int, minute: Int, dirty: Boolean) = instant(EventKind.Diaper, hour, minute) {
        put("wet", true)
        put("dirty", dirty)
    }

    private fun feed(hour: Int, minute: Int, left: Int, right: Int, pause: Int = 0) = event(EventKind.Breastfeeding, hour, minute, left + right + pause) {
        put("firstSide", if (left > 0) "left" else "right")
        putJsonObject("sides") {
            put("left", left * 60)
            put("right", right * 60)
        }
        if (pause > 0) putJsonArray("pauses") {
            addJsonObject {
                val from = at(hour, minute) + left.minutes
                put("from", "$from")
                put("to", "${from + pause.minutes}")
            }
        }
    }

    private fun at(hour: Int, minute: Int) = midnight + hour.hours + minute.minutes

    /** `null` : pas encore arrivé. Une saisie commencée tourne encore. */
    private fun event(kind: EventKind, hour: Int, minute: Int, length: Int, medicationId: String? = null, details: JsonObjectBuilder.() -> Unit = {}): EventResponse? {
        val start = at(hour, minute)
        val end = start + length.minutes
        if (start > now) return null
        return sampleEvent("$date-${kind.code}-$hour", personId, kind.code, start, end.takeIf { it <= now }, medicationId, buildJsonObject(details))
            .copy(enteredBy = if ((hour + date.day) % 2 == 0) FIRST_PARENT else SECOND_PARENT, createdAt = "${minOf(end, now)}")
    }
}
