package fr.candelaresi.serelina.ui.provisional

import fr.candelaresi.serelina.contract.Last24hCard
import fr.candelaresi.serelina.contract.NightModeResponse
import fr.candelaresi.serelina.contract.NightSummaryCard
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.today.TodayCard
import fr.candelaresi.serelina.ui.today.TodayState
import kotlin.time.Instant

/**
 * L'écran de nuit à n'importe quelle heure, pour l'essayer : « Nuit » dans les Réglages provisoires. En plein jour, le
 * serveur ne donne pas le bloc de nuit ; il se compose ici de sa réponse. À retirer avec C-210, où « Nuit » n'est plus un choix.
 */
internal fun TodayState.asAtNight(clock: HouseholdClock): TodayState {
    val today = today ?: return this
    if (today.night != null) return this
    val block = NightModeResponse(
        lastFeed = listOfNotNull(today.lastTimes?.breastfeeding, today.lastTimes?.bottle).maxByOrNull { it.start },
        lastFeedSide = today.lastTimes?.breastfeedingSide,
        suggestedSide = today.quickEntry.suggestedSide,
        tonight = today.nightSummary ?: today.last24h?.lastNight(clock),
    )
    // La nuit, un parent n'a que le bloc de nuit ; un aidant garde sa carte congélateur.
    return copy(today = today.copy(night = block, freezer = today.freezer.takeIf { TodayCard.Freezer.code in today.cards }))
}

/** « 2 réveils · 5 h de sommeil », d'après les sommeils commencés entre 19 h et 7 h : assez juste pour un essai. */
private fun Last24hCard.lastNight(clock: HouseholdClock): NightSummaryCard? {
    val sleeps = segments.filter { it.type == EventKind.Sleep.code && clock.local(Instant.parse(it.from)).hour.let { hour -> hour >= 19 || hour < 7 } }
    if (sleeps.isEmpty()) return null
    val lengths = sleeps.map { (Instant.parse(it.to) - Instant.parse(it.from)).inWholeMinutes }
    return NightSummaryCard(
        morning = "${clock.local(Instant.parse(sleeps.last().to)).date}",
        from = sleeps.first().from,
        to = sleeps.last().to,
        sleepMinutes = lengths.sum(),
        wakings = sleeps.size - 1,
        longestSleepMinutes = lengths.max(),
        feeds = 0,
        diapers = 0,
        medications = 0,
    )
}
