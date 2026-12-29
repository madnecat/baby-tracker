package fr.candelaresi.serelina.ui.showcase

import fr.candelaresi.serelina.contract.BirthCard
import fr.candelaresi.serelina.contract.DoseResponse
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.FeverCard
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.Last24hCard
import fr.candelaresi.serelina.contract.LastTimesCard
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.MedicationStateResponse
import fr.candelaresi.serelina.contract.NextSleepCard
import fr.candelaresi.serelina.contract.NightModeResponse
import fr.candelaresi.serelina.contract.NightSummaryCard
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.contract.UpcomingDose
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.main.followsContractions
import fr.candelaresi.serelina.ui.main.isChild
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Les réponses d'exemple d'Aujourd'hui, proches de celles des planches. Leurs textes ne passent pas par les traductions.
// Le jour, les dernières 24 h sont celles de SampleJournalEvents : les deux se changent ensemble.

internal fun sampleToday(person: MePerson, case: SampleCase, now: Instant, contractions: SampleContractions, stock: FreezerResponse): TodayResponse = with(SampleDay(person.id, now, stock)) {
    when {
        !person.isChild -> forEntry(adult(contractions.takeIf { person.followsContractions }), if (person.followsContractions) ParentTypes else ParentTypes - EventKind.Contraction)
        person.birthDate == null -> response(listOf("birth"), case.timers).copy(birth = BirthCard("2026-01-14"))
        case.moment == SampleMoment.Night -> forEntry(night(case.timers, case.caregiver), ChildTypes)
        else -> forEntry(child(case), ChildTypes)
    }
}

private val ParentTypes = listOf(EventKind.Contraction, EventKind.Medication, EventKind.Temperature)
private val ChildTypes = EventKind.entries - EventKind.Contraction

/** Construit les réponses autour de [now]. */
private class SampleDay(private val personId: String, private val now: Instant, private val stock: FreezerResponse) {
    private val expiring = stock.bags.filter { it.daysLeft!! <= 7 }

    fun ago(hours: Int, minutes: Int = 0) = (now - hours.hours - minutes.minutes).toString()

    fun response(cards: List<String>, timers: List<EventResponse>, mode: String = "day") = TodayResponse(
        serverNow = now.toString(),
        personId = personId,
        mode = mode,
        moment = mode,
        cards = if (timers.isEmpty()) cards else listOf("timers") + cards,
        timers = timers,
        quickEntry = quickEntry(emptyList()),
    )

    /** Les valeurs probables des planches H2.1 et H2.2. */
    private fun quickEntry(types: List<EventKind>) = QuickEntryResponse(
        types = types.map { it.code },
        suggestedSide = "left",
        lastBottleMl = 120,
        lastWakeAt = ago(1, 50),
        lastTemperatureTenthsC = 384,
        freezerNextReference = 13,
        freezerLastQuantityMl = 120,
    )

    fun forEntry(answer: TodayResponse, types: List<EventKind>) = answer.copy(quickEntry = quickEntry(types))

    fun night(timers: List<EventResponse>, caregiver: Boolean) = response(if (caregiver) listOf("freezer") else emptyList(), timers, "night").copy(
        freezer = stock.summary.takeIf { caregiver },
        night = NightModeResponse(
            lastFeed = event("breastfeeding", 2, 54, 14) { put("sides", buildJsonObject { put("left", 840) }) },
            lastFeedSide = "left",
            suggestedSide = "right",
            tonight = summary,
        ),
    )

    fun child(case: SampleCase): TodayResponse {
        val order = case.cards.takeIf { it.mode == "fixed" }?.order.orEmpty()
        val editable = (order + listOf("nightSummary", "nextSleep", "last24h", "lastTimes", "upcoming")).distinct() - case.cards.hidden.toSet()
        val fever = listOf("fever").takeIf { case.fever }.orEmpty()
        val freezer = listOfNotNull(if (case.caregiver) "freezer" else "freezerExpiring".takeIf { expiring.isNotEmpty() })
        return response(fever + (if (case.caregiver) editable - "nightSummary" - "upcoming" else editable) + freezer, case.timers).copy(
            fever = FeverCard(384, ago(1), DoseResponse(name = "Paracétamol", presetKey = "paracetamol", givenAt = ago(0, 15))).takeIf { case.fever },
            nightSummary = summary.takeIf { case.moment == SampleMoment.Morning },
            nextSleep = NextSleepCard(
                "awake",
                point = (now + 15.minutes).toString(),
                to = (now + 45.minutes).toString(),
                lastWakeAt = ago(1, 50),
                confidence = "high",
                personal = true,
                samples = 12,
                phase = 3,
            ),
            last24h = last24h(),
            lastTimes = LastTimesCard(
                breastfeeding = event("breastfeeding", 1, 35, 27),
                breastfeedingSide = "right",
                diaper = event("diaper", 1, 25),
                medicationsDue = listOf(medication("Vitamine D", "vitamin_d", daily = true)),
            ),
            upcoming = listOf(UpcomingDose("paracetamol", "Paracétamol", "paracetamol", (now + 345.minutes).toString())),
            freezerExpiring = expiring,
            freezer = stock.summary,
        )
    }

    fun adult(contractions: SampleContractions?) = response(listOfNotNull("contractionsLastHour".takeIf { contractions != null }, "medications", "last24h"), listOfNotNull(contractions?.running(personId))).copy(
        contractionsLastHour = contractions?.card(),
        medications = listOf(
            medication("Paracétamol", "paracetamol", daily = false, given = ago(0, 15), possible = (now + 345.minutes).toString()),
            medication("Fer", "iron", daily = true),
        ),
        last24h = Last24hCard(
            from = ago(24),
            segments = emptyList(),
            feeds = 0,
            diapers = 0,
            sleepMinutes = 0,
            medications = 2,
            temperatures = 1,
            latest = listOf(
                event("medication", 0, 15, medicationId = "paracetamol") { put("doseAmount", 1); put("doseUnit", "g") },
                event("temperature", 3, 20) { put("tenthsC", 372) },
                event("medication", 5, 50, medicationId = "iron"),
            ),
            medicationNames = Names,
        ),
    )

    private val summary = NightSummaryCard("2025-12-02", "2025-12-01T18:00:00Z", "2025-12-02T06:00:00Z", 300, 2, 200, 3, 2, 0)

    private fun last24h() = Last24hCard(
        from = ago(24),
        segments = listOf(
            segment("sleep", 23, 45, 70),
            segment("sleep", 17, 35, 350),
            segment("sleep", 10, 55, 170),
            segment("sleep", 7, 10, 115),
            segment("sleep", 2, 55, 65),
            segment("breastfeeding", 21, 25, 18),
            segment("breastfeeding", 18, 25, 24),
            segment("breastfeeding", 11, 20, 20),
            segment("breastfeeding", 7, 45, 18),
            segment("breastfeeding", 1, 35, 30),
            segment("bottle", 4, 35),
            segment("diaper", 21, 0),
            segment("diaper", 7, 20),
            segment("diaper", 5, 0),
            segment("diaper", 1, 25),
            segment("medication", 19, 50),
            segment("outing", 23, 55, 120),
        ),
        feeds = 6,
        diapers = 4,
        sleepMinutes = 770,
        medications = 1,
        temperatures = 0,
        latest = listOf(event("diaper", 1, 25) { put("wet", true) }, event("breastfeeding", 1, 35, 27)),
    )

    private fun segment(type: String, hours: Int, minutes: Int, length: Int = 0): TimelineSegmentResponse {
        val from = now - hours.hours - minutes.minutes
        return TimelineSegmentResponse("$type-$hours-$minutes", type, from.toString(), (from + length.minutes).toString())
    }

    private fun event(type: String, hours: Int, minutes: Int, length: Int = 0, medicationId: String? = null, details: JsonObjectBuilder.() -> Unit = {}): EventResponse {
        val start = now - hours.hours - minutes.minutes
        return sampleEvent("$type-$hours-$minutes", personId, type, start, start + length.minutes, medicationId, buildJsonObject(details))
    }

    private fun medication(name: String, key: String, daily: Boolean, given: String? = null, possible: String? = null) = MedicationResponse(
        id = key,
        personId = personId,
        name = name,
        presetKey = key,
        doseAmount = 1.0.takeIf { !daily },
        doseUnit = "g".takeIf { !daily },
        daily = daily,
        state = MedicationStateResponse(canGiveNow = possible == null, nextPossibleAt = possible, dosesLast24h = 1, givenToday = false, lastGivenAt = given),
    )
}

internal fun sampleEvent(id: String, personId: String, type: String, start: Instant, end: Instant?, medicationId: String? = null, details: JsonObject = JsonObject(emptyMap())) =
    EventResponse(id, personId, type, start.toString(), end?.toString(), medicationId, details, null, start.toString(), start.toString())

private val Names = listOf(MedicationNameResponse("paracetamol", "Paracétamol", "paracetamol"), MedicationNameResponse("iron", "Fer", "iron"))
