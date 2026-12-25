package fr.candelaresi.serelina.app.journal

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.history.PersonHistory.Companion.loadHistory
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.person.dateOf
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.journal.JournalDay
import fr.candelaresi.serelina.domain.journal.JournalGroup
import fr.candelaresi.serelina.domain.journal.JournalPeriod
import fr.candelaresi.serelina.domain.sleep.sleepIntervals
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * Le Journal (B-112 ; api.md « Journal », H3.1 à H3.4) : parents seulement (`403` pour l'aidant), toute personne du
 * foyer. Jours **calendaires** du fuseau du foyer (le Journal suit le calendrier, les Tendances sont glissantes).
 * Les contractions ont leur propre vue (`…/contractions`, B-111). Lecture seule, recalculée à chaque appel.
 */
class JournalService(private val access: HouseholdAccess, private val clock: Clock) {
    /** `GET …/journal/day?date=&type=` : sans `date`, aujourd'hui ; `type` : un groupe (filtre de la liste). */
    fun day(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, rawDate: String?, rawType: String?): JournalDayResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val date = dateOf("date", rawDate)
            val parsed = rawType?.let { JournalGroup.parse(it) ?: invalid("type", "unknown type") }
            val history = loadHistory(household, personId, now) { calendar, _, today -> calendar.day(date ?: today).let { it.from to it.to } }
            val filter = parsed?.also { if (!it.availableWith(history.person.features)) invalid("type", "this type is not enabled for this person") }
            val day = history.days.day(date ?: history.today)
            val events = history.events
            val view = JournalDay.of(day, events, sleepIntervals(events, now), history.person.features, filter, now)
            journalDayView(view, history.rows, history.medications, now)
        }
    }

    /**
     * `GET …/journal/period?view=week|month&start=&types=&measure=`. Semaine : celle (lundi → dimanche) qui contient
     * `start` (aujourd'hui par défaut), `types` séparés par des virgules (sommeil et repas par défaut). Mois : celui qui
     * contient `start`, `measure` `sleep` (par défaut), `feeds` ou `diapers`.
     */
    fun period(
        accountId: AccountId,
        rawHouseholdId: String?,
        rawPersonId: String?,
        rawView: String?,
        rawStart: String?,
        rawTypes: String?,
        rawMeasure: String?,
    ): JournalPeriodResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val start = dateOf("start", rawStart)
            when (rawView) {
                "week" -> week(household, personId, now, start, rawTypes)
                "month" -> month(household, personId, now, start, rawMeasure)
                else -> invalid("view", "view must be week or month")
            }
        }
    }

    private fun JdbcTransaction.week(household: HouseholdId, personId: PersonId, now: Instant, start: LocalDate?, rawTypes: String?): JournalPeriodResponse {
        val chosen = rawTypes?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
            ?.map { JournalGroup.parse(it) ?: invalid("types", "unknown type") }?.toSet()
        if (chosen != null && chosen.isEmpty()) invalid("types", "types must name at least one type")
        val history = loadHistory(household, personId, now) { calendar, _, today ->
            val monday = JournalPeriod.weekStart(start ?: today)
            calendar.day(monday).from to calendar.day(monday.plusDays(6)).to
        }
        val features = history.person.features
        if (chosen != null && chosen.any { !it.availableWith(features) }) invalid("types", "a type is not enabled for this person")
        val groups = chosen ?: JournalGroup.WEEK_DEFAULTS.filter { it.availableWith(features) }.toSet()
        val monday = JournalPeriod.weekStart(start ?: history.today)
        val days = history.days.range(monday, monday.plusDays(6))
        return journalWeekView(JournalPeriod.week(history.input(days, withWakeWindows = false), groups), now)
    }

    private fun JdbcTransaction.month(household: HouseholdId, personId: PersonId, now: Instant, start: LocalDate?, rawMeasure: String?): JournalPeriodResponse {
        val measure = rawMeasure?.let { JournalGroup.parse(it)?.takeIf { g -> g in JournalPeriod.MONTH_MEASURES } ?: invalid("measure", "measure must be sleep, feeds or diapers") }
            ?: JournalGroup.SLEEP
        val history = loadHistory(household, personId, now) { calendar, _, today ->
            val month = YearMonth.from(start ?: today)
            calendar.day(month.minusMonths(1).atDay(1)).from to calendar.day(month.atEndOfMonth()).to
        }
        if (!measure.availableWith(history.person.features)) invalid("measure", "this measure is not enabled for this person")
        val month = YearMonth.from(start ?: history.today)
        val previous = month.minusMonths(1)
        val days = history.days.range(month.atDay(1), month.atEndOfMonth())
        val previousDays = history.days.range(previous.atDay(1), previous.atEndOfMonth())
        return journalMonthView(JournalPeriod.month(history.input(days, withWakeWindows = false), month, measure, history.input(previousDays, withWakeWindows = false)), now)
    }
}
