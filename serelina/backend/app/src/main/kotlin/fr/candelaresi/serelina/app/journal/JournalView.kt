package fr.candelaresi.serelina.app.journal

import fr.candelaresi.serelina.app.event.toResponse
import fr.candelaresi.serelina.app.history.oneDecimal
import fr.candelaresi.serelina.app.history.toResponse
import fr.candelaresi.serelina.app.today.toNames
import fr.candelaresi.serelina.contract.JournalColumnResponse
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalDotResponse
import fr.candelaresi.serelina.contract.JournalEntryResponse
import fr.candelaresi.serelina.contract.JournalLaneResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.contract.JournalRecordResponse
import fr.candelaresi.serelina.domain.journal.JournalDay
import fr.candelaresi.serelina.domain.journal.JournalMonth
import fr.candelaresi.serelina.domain.journal.JournalWeek
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.persistence.household.EventRow
import java.time.Instant

// Le Journal dans le format de l'API (B-112) : seulement la mise en forme de ce que le domaine a calculé.

/** [rows] : les saisies chargées, pour répondre chaque ligne avec ses dates d'écriture. [medications] : les fiches de leurs prises. */
internal fun journalDayView(day: JournalDay, rows: List<EventRow>, medications: List<Medication>, now: Instant): JournalDayResponse {
    val byId = rows.associateBy { it.event.id }
    return JournalDayResponse(
        serverNow = now.toString(),
        date = day.day.date.toString(),
        from = day.day.from.toString(),
        to = day.day.to.toString(),
        lanes = day.lanes.map { lane -> JournalLaneResponse(lane.group.code, lane.segments.map { it.toResponse() }) },
        outings = day.outings?.map { it.toResponse() },
        entries = day.entries.mapNotNull { e -> byId[e.event.id]?.let { JournalEntryResponse(it.toResponse(), e.duringOuting?.toString()) } },
        summary = day.summary.map { it.toResponse() },
        medicationNames = medications.filter { m -> day.entries.any { it.event.medicationId == m.id } }.toNames(),
    )
}

internal fun journalWeekView(week: JournalWeek, now: Instant) = JournalPeriodResponse(
    serverNow = now.toString(),
    view = "week",
    dates = week.columns.map { it.day.date.toString() },
    columns = week.columns.map { c ->
        JournalColumnResponse(
            date = c.day.date.toString(),
            segments = c.segments.map { it.toResponse() },
            dots = c.dots.map { d -> JournalDotResponse(d.at.toString(), d.types.map { it.code }, d.eventIds.map { it.toString() }) },
        )
    },
    series = week.summary.map { it.toResponse() },
)

internal fun journalMonthView(month: JournalMonth, now: Instant) = JournalPeriodResponse(
    serverNow = now.toString(),
    view = "month",
    dates = (1..month.month.lengthOfMonth()).map { month.month.atDay(it).toString() },
    series = listOf(month.values.toResponse()),
    measure = month.measure.code,
    previousAverage = month.previousAverage?.let(::oneDecimal),
    longestNight = month.longestNight?.let { JournalRecordResponse(it.date.toString(), it.minutes) },
)
