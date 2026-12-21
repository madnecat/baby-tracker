package fr.candelaresi.serelina.app.trends

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.person.personIdOf
import fr.candelaresi.serelina.app.trends.PersonHistory.Companion.loadHistory
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.contract.TrendsResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.display.DisplayPreferences
import fr.candelaresi.serelina.domain.display.Suggestion
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.domain.sleep.NextSleep
import fr.candelaresi.serelina.domain.sleep.sleepLog
import fr.candelaresi.serelina.domain.trends.TrendChart
import fr.candelaresi.serelina.domain.trends.TrendCharts
import fr.candelaresi.serelina.domain.trends.TrendPeriod
import fr.candelaresi.serelina.persistence.household.displayPreferences
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Les Tendances (B-112 ; api.md « Tendances et croissance », H4.1 à H4.5) : parents seulement (l'aidant n'a pas
 * d'onglet Tendances, `403`), toute personne du foyer (une fiche adulte n'a que la température). Périodes glissantes
 * en jours du fuseau du foyer. Sans `chart`, les graphiques choisis par ce compte (ou ceux par défaut) ; avec, ce
 * graphique seul (H4.4). Tout est recalculé à chaque lecture.
 */
class TrendsService(private val access: HouseholdAccess, private val clock: Clock) {
    fun read(accountId: AccountId, rawHouseholdId: String?, rawPersonId: String?, rawPeriod: String?, rawChart: String?): TrendsResponse {
        val personId = personIdOf(rawPersonId)
        val now = Instant.now(clock)
        return access.inParentHousehold(accountId, rawHouseholdId) { household ->
            val period = rawPeriod?.let { TrendPeriod.parse(it) ?: invalid("period", "period must be 7d, 30d or 3m") } ?: TrendPeriod.DAYS_7
            val chart = rawChart?.let { TrendChart.parse(it) ?: invalid("chart", "unknown chart") }
            val history = loadHistory(household, personId, now) { calendar, today ->
                minOf(calendar.day(period.firstDay(today)).from, now.minus(SLEEP_HISTORY))
            }
            val features = history.person.features
            val available = TrendChart.entries.filter { it.availableWith(features) }
            if (chart != null && chart !in available) throw notFound()
            val prefs = displayPreferences(household, accountId)
            val shown = chart?.let(::listOf) ?: TrendChart.displayed(prefs.trendCharts, features)
            val days = history.days.range(period.firstDay(history.today), history.today)
            val input = history.input(days)
            TrendsResponse(
                serverNow = now.toString(),
                period = period.code,
                dates = days.map { it.date.toString() },
                charts = shown.map { TrendCharts.compute(it, input).toResponse() },
                available = available.map { it.code },
                suggestion = suggestion(history, prefs, now),
            )
        }
    }

    /** La suggestion « Nuit et siestes » (H4.3) : comme celle d'Aujourd'hui (même règle, une seule fois). */
    private fun suggestion(history: PersonHistory, prefs: DisplayPreferences, now: Instant): SuggestionCard? {
        val person = history.person
        val features = person.features
        if (person.kind != PersonKind.CHILD || person.birthDate == null || Feature.SLEEP !in features || Feature.NIGHT_AND_NAPS in features) return null
        if (Suggestion.NIGHT_AND_NAPS in prefs.dismissedSuggestions) return null
        val recent = history.rows.map { it.event }.filter { it.startedAt >= now.minus(SLEEP_HISTORY) || it.endedAt == null }
        val phase = NextSleep.estimate(sleepLog(recent), person.birthDate, now, history.days.zone).phase.phase
        if (phase < 2) return null
        return SuggestionCard(Suggestion.NIGHT_AND_NAPS.code, history.nightRange.start.toString(), history.nightRange.end.toString())
    }

    private companion object {
        /** Les phases du sommeil se rejouent sur 22 jours (comme Aujourd'hui). */
        val SLEEP_HISTORY: Duration = Duration.ofDays(23)
    }
}
