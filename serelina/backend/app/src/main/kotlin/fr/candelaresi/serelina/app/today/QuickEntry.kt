package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.domain.event.BottleDetails
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.event.TemperatureDetails
import fr.candelaresi.serelina.domain.sleep.NextSleep
import fr.candelaresi.serelina.domain.today.FeedSides

/**
 * Le + pré-rempli (H2.1, H2.2, H2.20 ; design : « biberon pré-rempli avec le dernier volume ») : les types de
 * saisies activés pour la personne, et leurs valeurs probables. Le numéro et la quantité de la prochaine poche :
 * seulement pour un parent (l'aidant ne congèle pas, décision de Thomas du 2026-12-21), quelle que soit la personne affichée.
 */
internal class QuickEntry(private val d: TodayData, private val lastFinishedFeed: Event?, private val nextSleep: NextSleep?) {
    fun response(): QuickEntryResponse {
        val freezer = d.freezer.takeIf { d.parent }
        return QuickEntryResponse(
            types = EventType.entries.filter { it.feature in d.features && (d.isChild || it.feature.forAdult) }.map { it.code },
            suggestedSide = FeedSides.suggestedNext(lastFinishedFeed, d.now)?.code,
            lastBottleMl = (d.latest[EventType.BOTTLE]?.event?.details as? BottleDetails)?.volumeMl,
            lastWakeAt = nextSleep?.lastWakeAt?.toString(),
            medicationsDue = d.medications.filter { it.state.canGiveNow && it.daily && it.state.givenToday == false }.map { it.id },
            lastTemperatureTenthsC = (d.latest[EventType.TEMPERATURE]?.event?.details as? TemperatureDetails)?.tenthsC,
            freezerNextReference = freezer?.freezer?.nextReference(),
            freezerLastQuantityMl = freezer?.lastFrozen?.quantityMl,
        )
    }
}
