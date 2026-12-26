package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.JournalColumnResponse
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalDotResponse
import fr.candelaresi.serelina.contract.JournalEntryResponse
import fr.candelaresi.serelina.contract.JournalLaneResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.contract.JournalRecordResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.contract.TrendFigureResponse
import fr.candelaresi.serelina.contract.TrendSeriesResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.wet
import fr.candelaresi.serelina.ui.journal.JournalForm
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.JournalQuery
import fr.candelaresi.serelina.ui.journal.JournalReader
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * Le Journal de la page de démonstration : rien ne part au serveur, mais corriger, ajouter et effacer marchent. Ses
 * comptes imitent ceux du serveur, en plus simple.
 */
internal class SampleJournal(private val person: MePerson, private val clock: HouseholdClock, authors: Map<String, String>, private val contractions: SampleContractions?) : JournalReader {
    private var noted = sampleJournalEvents(person, clock)

    /** Celles de [contractions] vivent à part : le grand bouton les change aussi. */
    private val events get() = noted + contractions?.events(person.id).orEmpty()
    private val answers = mutableMapOf<JournalQuery<*>, MutableStateFlow<Resource<*>>>()

    init {
        contractions?.onChanged = ::recompute
    }

    override val authors = MutableStateFlow(authors)
    override val missed: ApiProblem? = null

    override fun retry() = Unit

    @Suppress("UNCHECKED_CAST") // Rangée par `compute`, avec le type de sa demande.
    override fun <T> answer(query: JournalQuery<T>): StateFlow<Resource<T>> = answers.getOrPut(query) { MutableStateFlow(Resource(compute(query))) } as StateFlow<Resource<T>>

    val session = JournalSession(person, this, form(), form())

    private fun form(): JournalForm = object : SampleSending<String>(), JournalForm {
        override var justChanged by mutableStateOf<String?>(null)

        override fun change(eventId: String, changes: PatchEventRequest) = update(eventId) { list ->
            list.map { event ->
                if (event.id != eventId) event else event.copy(
                    startedAt = changes.startedAt ?: event.startedAt,
                    endedAt = changes.endedAt ?: event.endedAt,
                    details = JsonObject((event.details + changes.details.orEmpty()).filterValues { it != JsonNull }),
                )
            }
        }

        override fun add(id: String, slot: Slot, details: JsonObject) = update(id) { it + sampleEvent(id, person.id, slot.kind.code, slot.start, slot.end, details = details) }

        override fun remove(eventId: String) = update(eventId) { list -> list.filter { it.id != eventId } }

        private fun update(id: String, change: (List<EventResponse>) -> List<EventResponse>) {
            val changed = change(events)
            if (events.any { it.id == id && it.kind == EventKind.Contraction }) contractions?.edit(id, changed.find { it.id == id })
            else {
                noted = changed.filter { it.kind != EventKind.Contraction }
                recompute()
            }
            done = id
        }
    }

    private fun recompute() = answers.forEach { (query, answer) -> answer.value = Resource(compute(query)) }

    private fun compute(query: JournalQuery<*>): Any = when (query) {
        is JournalQuery.Day -> day(query)
        is JournalQuery.Week -> week(query)
        is JournalQuery.Month -> month(query)
    }

    private fun bounds(date: LocalDate) = date.atStartOfDayIn(clock.timeZone) to date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(clock.timeZone)

    private fun touching(date: LocalDate) = bounds(date).let { (from, to) -> events.filter { it.start < to && (it.end ?: clock.now()) >= from } }

    /** Coupées à minuit. */
    private fun segments(date: LocalDate, group: JournalGroup): List<TimelineSegmentResponse> {
        val (from, to) = bounds(date)
        return touching(date).filter { it.kind in group.kinds }.map {
            TimelineSegmentResponse(it.id, it.type, "${maxOf(it.start, from)}", "${minOf(it.end ?: clock.now(), to)}", running = it.end == null)
        }
    }

    private fun day(query: JournalQuery.Day): JournalDayResponse {
        val (from, to) = bounds(query.date)
        val touching = touching(query.date).sortedByDescending { it.start }
        val groups = JournalGroup.shownWith(person.features)
        fun outingAround(event: EventResponse) = touching.find { it.kind == EventKind.Outing && it.id != event.id && event.start >= it.start && event.start < (it.end ?: clock.now()) }?.id
        return JournalDayResponse(
            "${clock.now()}",
            "${query.date}",
            "$from",
            "$to",
            lanes = groups.filter { it in JournalGroup.Measures }.map { JournalLaneResponse(it.code, segments(query.date, it)) },
            outings = segments(query.date, JournalGroup.Outings).takeIf { JournalGroup.Outings in groups },
            entries = touching.filter { query.group == null || it.kind in query.group.kinds }.map { JournalEntryResponse(it, outingAround(it)) },
            summary = query.group?.let { summary(it, query.date) }.orEmpty(),
            medicationNames = listOf(MedicationNameResponse("vitamin_d", "Vitamine D", "vitamin_d"), MedicationNameResponse("paracetamol", "Paracétamol", "paracetamol")),
        )
    }

    private fun summary(group: JournalGroup, date: LocalDate): List<TrendFigureResponse> {
        val shown = touching(date).filter { it.kind in group.kinds }
        fun count(key: String, match: (EventResponse) -> Boolean = { true }) = TrendFigureResponse(key, "count", shown.count(match).toDouble())
        return when (group) {
            JournalGroup.Sleep -> listOf(TrendFigureResponse("sleepMinutes", "minutes", measure(group, date)?.toDouble()), count("sleepCount"))
            JournalGroup.Feeds -> listOf(count("feeds"), count("breastfeeding") { it.kind == EventKind.Breastfeeding }, count("bottle") { it.kind == EventKind.Bottle })
            JournalGroup.Diapers -> listOf(count("diapers"), count("wet") { it.wet })
            JournalGroup.Medication -> listOf(count("medications") { it.kind == EventKind.Medication }, count("temperatures") { it.kind == EventKind.Temperature })
            else -> listOf(count("count"))
        }
    }

    private fun measure(group: JournalGroup, date: LocalDate): Long? {
        val segments = segments(date, group)
        if (segments.isEmpty()) return null
        return if (group == JournalGroup.Sleep) segments.sumOf { (Instant.parse(it.to) - Instant.parse(it.from)).inWholeMinutes } else segments.size.toLong()
    }

    private fun series(group: JournalGroup, dates: List<LocalDate>) = dates.map { measure(group, it) }.let { values ->
        TrendSeriesResponse(if (group == JournalGroup.Sleep) "sleepMinutes" else group.code, "", values, values.dropLastWhile { it == null }.dropLast(1).filterNotNull().ifEmpty { null }?.average())
    }

    private fun week(query: JournalQuery.Week): JournalPeriodResponse {
        val dates = List(7) { query.monday.plus(it, DateTimeUnit.DAY) }
        val (lasting, instant) = query.groups.partition { group -> group.kinds.first().lasts }
        val columns = dates.map { date ->
            val dots = instant.flatMap { segments(date, it) }.sortedBy { it.from }.fold(emptyList<List<TimelineSegmentResponse>>()) { groups, segment ->
                val near = groups.lastOrNull()?.takeIf { Instant.parse(segment.from) - Instant.parse(it.last().from) < NEAR }
                if (near == null) groups + listOf(listOf(segment)) else groups.dropLast(1) + listOf(near + segment)
            }
            JournalColumnResponse("$date", lasting.flatMap { segments(date, it) }, dots.map { JournalDotResponse(it.first().from, it.map { one -> one.type }.distinct(), it.map { one -> one.eventId }) })
        }
        return JournalPeriodResponse("${clock.now()}", "week", dates.map { "$it" }, columns, JournalGroup.Measures.map { series(it, dates) })
    }

    private fun month(query: JournalQuery.Month): JournalPeriodResponse {
        fun datesOf(start: LocalDate) = generateSequence(start) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it.month == start.month }.toList()
        val dates = datesOf(query.start)
        // Entière, et comptée le jour du réveil.
        val night = events.filter { event -> event.kind == EventKind.Sleep && event.end?.let { clock.local(it).date in dates } == true }.maxByOrNull { it.end!! - it.start }
        return JournalPeriodResponse(
            "${clock.now()}",
            "month",
            dates.map { "$it" },
            series = listOf(series(query.measure, dates)),
            measure = query.measure.code,
            previousAverage = series(query.measure, datesOf(query.start.minus(1, DateTimeUnit.MONTH))).average,
            longestNight = night?.takeIf { query.measure == JournalGroup.Sleep }?.let { JournalRecordResponse("${clock.local(it.end!!).date}", (it.end!! - it.start).inWholeMinutes) },
        )
    }
}

/** Comme le serveur : plus proches, deux saisies se réunissent. */
private val NEAR = 20.minutes
