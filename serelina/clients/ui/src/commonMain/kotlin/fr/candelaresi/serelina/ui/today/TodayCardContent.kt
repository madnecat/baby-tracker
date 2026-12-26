package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.resources.birth
import fr.candelaresi.serelina.ui.resources.freezer
import fr.candelaresi.serelina.ui.resources.medications
import fr.candelaresi.serelina.ui.resources.suggestion
import fr.candelaresi.serelina.ui.resources.upcoming
import fr.candelaresi.serelina.ui.today.cards.BirthCard
import fr.candelaresi.serelina.ui.today.cards.ContractionsCard
import fr.candelaresi.serelina.ui.today.cards.FirstDayCard
import fr.candelaresi.serelina.ui.today.cards.FreezerExpiringCard
import fr.candelaresi.serelina.ui.today.cards.FreezerStockCard
import fr.candelaresi.serelina.ui.today.cards.Last24hCard
import fr.candelaresi.serelina.ui.today.cards.LastTimesCard
import fr.candelaresi.serelina.ui.today.cards.MedicationsCard
import fr.candelaresi.serelina.ui.today.cards.NextSleepCard
import fr.candelaresi.serelina.ui.today.cards.NightSummaryCard
import fr.candelaresi.serelina.ui.today.cards.RunningContractionCard
import fr.candelaresi.serelina.ui.today.cards.SuggestionCard
import fr.candelaresi.serelina.ui.today.cards.TemperatureCard
import fr.candelaresi.serelina.ui.today.cards.TimersCard
import fr.candelaresi.serelina.ui.today.cards.UpcomingCard
import kotlin.time.Instant

/** Pour qui, et à quel titre, les cartes sont affichées. [name] : le prénom, dans les phrases. [contractions] : cette personne les suit, et a leur grand bouton. */
@Immutable
internal class CardReader(val name: String, val adult: Boolean, val caregiver: Boolean, val contractions: Boolean = false)

/** Le contenu de chaque carte. Ses données sont là : [TodayCard.isIn] l'a vérifié. */
@Composable
internal fun TodayCardContent(shown: ShownCard, reader: CardReader, now: Instant, actions: TodayActions, doors: TodayDoors, modifier: Modifier = Modifier) {
    val today = shown.today
    val openJournal = doors.onJournal?.let { open -> { open(null) } }
    when (shown.card) {
        TodayCard.Timers -> {
            val contraction = today.timers?.find { reader.contractions && it.kind == EventKind.Contraction }
            if (contraction == null) TimersCard(today.timers.orEmpty(), now, actions, modifier)
            else RunningContractionCard(contraction, today.contractionsLastHour?.last, modifier)
        }
        TodayCard.Temperature -> today.fever?.let { TemperatureCard(it, now, doors.onCurve, modifier) }
        TodayCard.Birth -> today.birth?.let { BirthCard(it, doors.onBirth, modifier) }
        TodayCard.FirstDay -> FirstDayCard(reader.caregiver, doors.onLog, modifier)
        TodayCard.Suggestion -> today.suggestion?.let { SuggestionCard(it, reader.name, actions, modifier) }
        TodayCard.NightSummary -> today.nightSummary?.let { NightSummaryCard(it, now, doors.onJournal?.let { open -> { open(JournalGroup.Sleep) } }, modifier) }
        TodayCard.NextSleep -> today.nextSleep?.let { NextSleepCard(it, now, modifier) }
        TodayCard.Contractions -> today.contractionsLastHour?.let { ContractionsCard(it, doors.onContractions, modifier) }
        TodayCard.Medications -> MedicationsCard(today.medications.orEmpty(), now, doors.onMedications, modifier)
        TodayCard.FreezerExpiring -> FreezerExpiringCard(today.freezerExpiring.orEmpty(), now, doors.onFreezer, modifier)
        TodayCard.Freezer -> today.freezer?.let { FreezerStockCard(it, doors.onFreezer, modifier) }
        TodayCard.Last24h -> today.last24h?.let { Last24hCard(it, now, reader.adult, openJournal, modifier) }
        TodayCard.LastTimes -> today.lastTimes?.let { LastTimesCard(it, now, openJournal, modifier) }
        TodayCard.Upcoming -> UpcomingCard(today.upcoming.orEmpty(), now, doors.onMedications, modifier)
    }
}
