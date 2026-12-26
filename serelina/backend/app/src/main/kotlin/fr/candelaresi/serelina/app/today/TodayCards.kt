package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.contraction.toResponse
import fr.candelaresi.serelina.app.event.toResponse
import fr.candelaresi.serelina.app.history.nightAndNapsCard
import fr.candelaresi.serelina.contract.BirthCard
import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.contract.LastTimesCard
import fr.candelaresi.serelina.contract.NightModeResponse
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.contract.UpcomingDose
import fr.candelaresi.serelina.domain.contraction.ContractionWindow
import fr.candelaresi.serelina.domain.display.Suggestion
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.sleep.NextSleep
import fr.candelaresi.serelina.domain.sleep.sleepIntervals
import fr.candelaresi.serelina.domain.sleep.sleepLog
import fr.candelaresi.serelina.domain.today.DayMoment
import fr.candelaresi.serelina.domain.today.FeedSides
import fr.candelaresi.serelina.domain.today.Fever
import fr.candelaresi.serelina.domain.today.Last24h
import fr.candelaresi.serelina.domain.today.NightSummary
import fr.candelaresi.serelina.domain.today.TodayCard
import fr.candelaresi.serelina.domain.today.TodayLayout
import java.time.Instant

/**
 * Les cartes d'Aujourd'hui à partir de [TodayData] (B-112) : chaque carte n'est là que si elle a quelque chose à
 * montrer, puis `TodayLayout` les range. Aucune base ici, aucune règle de calcul : elles sont dans le domaine
 * (`NextSleep`, `NightSummary`, `Last24h`, `Fever`, `FeedSides`, `TodayLayout`).
 */
internal class TodayCards(private val d: TodayData) {
    private val now: Instant = d.now
    private val events = d.history.map { it.event }
    private val sleeps = sleepIntervals(events, now)
    private val night = d.nightRange.current(now)
    private val moment = when {
        night != null -> DayMoment.NIGHT
        d.nightRange.isMorning(now) -> DayMoment.MORNING
        else -> DayMoment.DAY
    }
    private val bornChild = d.isChild && !d.isExpectedChild
    private val lastFeed = d.latest[EventType.BREASTFEEDING]?.takeIf { d.has(Feature.BREASTFEEDING) }
    private val lastFinishedFeed = d.history.lastOrNull { it.event.type == EventType.BREASTFEEDING && it.event.endedAt != null }?.event
    private val nextSleep = if (bornChild && d.has(Feature.SLEEP)) {
        NextSleep.estimate(sleepLog(events), d.person.birthDate, now, d.nightRange.zone)
    } else {
        null
    }

    fun response(): TodayResponse {
        val timers = d.history.filter { it.event.isRunning }.map { it.toResponse() }
        val fever = if (d.has(Feature.MEDICATION_TEMPERATURE)) Fever.of(d.latest[EventType.TEMPERATURE]?.event, d.latest[EventType.MEDICATION]?.event, now) else null
        val summary = if (bornChild && moment == DayMoment.MORNING && d.parent && d.hasEverEntered) {
            d.nightRange.lastEnded(now).let { NightSummary.of(it, it.to, events, sleeps) }
        } else {
            null
        }
        val cards = buildMap {
            if (timers.isNotEmpty()) put(TodayCard.TIMERS, Unit)
            if (fever != null) put(TodayCard.FEVER, Unit)
            if (!d.isChild && !d.householdHasChild && d.parent) put(TodayCard.NO_CHILD, Unit)
            if (d.isExpectedChild) put(TodayCard.BIRTH, Unit)
            if (bornChild && !d.hasEverEntered) put(TodayCard.FIRST_DAY, Unit)
            if (suggestion() != null) put(TodayCard.SUGGESTION, Unit)
            if (summary != null) put(TodayCard.NIGHT_SUMMARY, Unit)
            if (nextSleep != null) put(TodayCard.NEXT_SLEEP, Unit)
            if (contractionsCard() != null) put(TodayCard.CONTRACTIONS_LAST_HOUR, Unit)
            if (!d.isChild && d.medications.isNotEmpty()) put(TodayCard.MEDICATIONS, Unit)
            if (d.parent && d.isChild && d.freezer.freezer.expiringSoon().isNotEmpty()) put(TodayCard.FREEZER_EXPIRING, Unit)
            if (!d.parent && d.freezer.caregiverHasAction(d.viewer)) put(TodayCard.FREEZER, Unit)
            // L'aidant a aussi la frise (H5.8 fait foi sur H1.11, audit-design.md).
            if (!d.isExpectedChild) put(TodayCard.LAST_24H, Unit)
            if (d.isChild && !d.isExpectedChild && lastTimes() != null) put(TodayCard.LAST_TIMES, Unit)
            // Sur une fiche adulte, la carte Médicaments dit déjà « possible à 19:50 » (H1.14) : pas d'« À venir » en double.
            if (d.parent && d.isChild && upcoming().isNotEmpty()) put(TodayCard.UPCOMING, Unit)
        }.keys
        val order = TodayLayout.order(cards, moment, d.preferences.todayCards, nightBlock = night != null && bornChild)
        fun shown(card: TodayCard) = card in order
        return TodayResponse(
            serverNow = now.toString(),
            personId = d.person.id.toString(),
            mode = if (night != null) "night" else "day",
            moment = moment.code,
            cards = order.map { it.code },
            timers = timers.takeIf { shown(TodayCard.TIMERS) },
            fever = fever?.takeIf { shown(TodayCard.FEVER) }?.let { feverCard(it, d.dosed) },
            birth = if (shown(TodayCard.BIRTH)) BirthCard(d.person.dueDate?.toString()) else null,
            suggestion = suggestion()?.takeIf { shown(TodayCard.SUGGESTION) },
            nightSummary = summary?.takeIf { shown(TodayCard.NIGHT_SUMMARY) }?.toCard(),
            nextSleep = nextSleep?.takeIf { shown(TodayCard.NEXT_SLEEP) }?.toCard(),
            contractionsLastHour = contractionsCard()?.takeIf { shown(TodayCard.CONTRACTIONS_LAST_HOUR) },
            medications = d.medications.takeIf { shown(TodayCard.MEDICATIONS) },
            freezerExpiring = if (shown(TodayCard.FREEZER_EXPIRING)) d.freezer.freezer.expiringSoon().map(d.freezer::bag) else null,
            freezer = if (shown(TodayCard.FREEZER)) d.freezer.view().summary else null,
            last24h = if (shown(TodayCard.LAST_24H)) Last24h.of(events, sleeps, now, if (d.isChild) 2 else 3).toCard(d.history, d.dosed) else null,
            lastTimes = lastTimes()?.takeIf { shown(TodayCard.LAST_TIMES) },
            upcoming = upcoming().takeIf { shown(TodayCard.UPCOMING) },
            night = night?.takeIf { bornChild }?.let { nightMode(NightSummary.of(it, now, events, sleeps)) },
            quickEntry = QuickEntry(d, lastFinishedFeed, nextSleep).response(),
        )
    }

    /** « Nuit et siestes » (H1.6) : pour un parent, la règle est dans le domaine ([Suggestion.nightAndNapsDue]). */
    private fun suggestion(): SuggestionCard? {
        val phase = nextSleep?.phase?.phase ?: return null
        if (!d.parent || !Suggestion.nightAndNapsDue(phase, d.features, d.preferences.dismissedSuggestions)) return null
        return nightAndNapsCard(d.nightRange)
    }

    /** « Dernière heure » (H8.1) : seulement quand « Grossesse et contractions » est activée et qu'il y a des contractions. */
    private fun contractionsCard(): ContractionsLastHourCard? {
        if (d.isChild || !d.has(Feature.CONTRACTIONS) || d.contractions.isEmpty()) return null
        val latest = d.contractions.last()
        val ongoing = latest.isOngoing(now)
        return ContractionsLastHourCard(
            lastHour = ContractionWindow.of(latest, now, ContractionWindow.LAST_HOUR).toResponse(),
            seriesStartedAt = latest.startedAt.toString().takeIf { ongoing },
            seriesCount = latest.count.takeIf { ongoing },
            seriesGaps = latest.gaps?.takeIf { ongoing }?.toResponse(),
            last = latest.entries.last().toResponse(),
        )
    }

    private fun lastTimes(): LastTimesCard? {
        val card = LastTimesCard(
            breastfeeding = lastFeed?.toResponse(),
            breastfeedingSide = lastFeed?.let { FeedSides.lastSide(it.event)?.code },
            bottle = d.latest[EventType.BOTTLE]?.takeIf { d.has(Feature.BOTTLE) }?.toResponse(),
            diaper = d.latest[EventType.DIAPER]?.takeIf { d.has(Feature.DIAPERS) }?.toResponse(),
            wokeAt = d.latest[EventType.SLEEP]?.takeIf { d.has(Feature.SLEEP) }?.event?.endedAt?.toString(),
            medicationsDue = d.medications.filter { it.daily && it.state.givenToday == false },
        )
        val empty = card.breastfeeding == null && card.bottle == null && card.diaper == null && card.wokeAt == null && card.medicationsDue.isEmpty()
        return card.takeUnless { empty }
    }

    /** « À venir » (H1.2) : les médicaments dont une dose redevient possible plus tard, du plus proche au plus lointain. */
    private fun upcoming(): List<UpcomingDose> = d.medications
        .mapNotNull { m -> m.state.nextPossibleAt?.takeIf { Instant.parse(it) > now }?.let { UpcomingDose(m.id, m.name, m.presetKey, it) } }
        .sortedBy { Instant.parse(it.possibleAt) }

    /** Le bloc de nuit (H1.5) : le dernier repas, tétée ou biberon (décision de Thomas du 21 déc.), et le côté d'une tétée. */
    private fun nightMode(tonight: NightSummary): NightModeResponse {
        val lastMeal = listOfNotNull(lastFeed, d.latest[EventType.BOTTLE]).maxByOrNull { it.event.startedAt }
        return NightModeResponse(
            lastFeed = lastMeal?.toResponse(),
            lastFeedSide = lastMeal?.let { FeedSides.lastSide(it.event)?.code },
            suggestedSide = FeedSides.suggestedNext(lastFinishedFeed, now)?.code,
            tonight = tonight.toCard(),
        )
    }
}
