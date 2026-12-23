package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.freezer.FreezerSnapshot
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.contraction.ContractionSeries
import fr.candelaresi.serelina.domain.day.NightRange
import fr.candelaresi.serelina.domain.display.DisplayPreferences
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.PersonRow
import java.time.Instant

/**
 * Tout ce que l'écran Aujourd'hui lit, chargé en une transaction (`TodayService`), puis mis en cartes sans base
 * (`TodayCards`). [history] : les saisies de la personne sur `SLEEP_HISTORY` (l'estimation du sommeil rejoue
 * trois semaines) ; [latest] : la plus récente de chaque type, même ancienne (« Dernières fois »).
 */
internal data class TodayData(
    val now: Instant,
    /** Le compte qui regarde. */
    val viewer: AccountId,
    val person: PersonRow,
    /** [viewer] est un parent (sinon un aidant : enfants seulement, cartes de son mode). */
    val parent: Boolean,
    val nightRange: NightRange,
    val history: List<EventRow>,
    val latest: Map<EventType, EventRow>,
    val hasEverEntered: Boolean,
    val householdHasChild: Boolean,
    val medications: List<MedicationResponse>,
    /** Les fiches des prises des dernières 24 h et de la dernière prise, même retirées : pour leur nom. */
    val dosed: List<Medication>,
    val contractions: List<ContractionSeries>,
    /** Le congélateur du foyer, le même quelle que soit la personne affichée. */
    val freezer: FreezerSnapshot,
    val preferences: DisplayPreferences,
) {
    val features: List<Feature> get() = person.features
    val isChild: Boolean get() = person.kind == PersonKind.CHILD
    val isExpectedChild: Boolean get() = isChild && person.birthDate == null

    fun has(feature: Feature): Boolean = feature in person.features
}
