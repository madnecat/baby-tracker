package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.person.Child
import fr.candelaresi.serelina.domain.person.Feature

/** Un foyer de la 0.20 converti et vérifié, prêt à être écrit par [writeHousehold]. */
class ConvertedHousehold(
    val timezone: HouseholdTimezone,
    val parents: List<ConvertedParent>,
    val child: Child?,
    val childFeatures: List<Feature>,
    /** Le parent qui reçoit l'onglet « Maman », s'il y en a un. */
    val mom: ConvertedParent?,
    val contractionsEnabled: Boolean,
    val medications: List<ConvertedMedication>,
    val events: List<ConvertedEvent>,
    val growth: List<ConvertedGrowth>,
    val bags: List<ConvertedBag>,
    val intervalsDropped: Int,
)

sealed interface ConversionResult {
    class Ready(val household: ConvertedHousehold) : ConversionResult

    class Refused(val problems: List<Problem>) : ConversionResult
}

/**
 * Convertit tout le foyer, sans base ni fichier (migration-0.20.md, « Correspondance table par table »). Une seule
 * ligne refusée refuse le foyer entier ; toutes les lignes refusées sont données en une fois.
 */
fun convertHousehold(household: LegacyHousehold, request: ImportRequest): ConversionResult {
    val problems = Problems()
    val people = PeopleConversion(household, request, problems)
    val read = household.events.mapNotNull { row -> problems.collect(LegacyTable.EVENTS, row.id) { ReadEvent.of(row) } }

    val parents = people.parents()
    val mom = people.mom(parents, needed = read.any { it.forMom })
    val child = people.child(hasRecords = read.any { !it.forMom } || household.growth.isNotEmpty())
    val accounts = parents.associate { it.legacyId to it.account.id }

    // Les saisies dont la personne manque sont laissées : la personne manquante est déjà signalée.
    val placed = read.mapNotNull { event -> (if (event.forMom) mom?.person else child?.id)?.let { event to it } }
    val medications = MedicationConversion(request.now, problems)
    medications.createSheets(placed.filter { (event, _) -> event.type == EventType.MEDICATION })
    val events = placed.mapNotNull { (event, person) ->
        // Une prise dont la fiche a été refusée est laissée aussi : la fiche est déjà signalée.
        val isDose = event.type == EventType.MEDICATION
        val dose = if (isDose) problems.collect(LegacyTable.EVENTS, event.row.id) { medications.doseOf(event, person) } else null
        if (isDose && dose == null) return@mapNotNull null
        problems.collect(LegacyTable.EVENTS, event.row.id) { event.convert(person, dose, accounts[event.row.createdBy], request.now) }
    }
    val growth = child?.let { person ->
        household.growth.mapNotNull { row -> problems.collect(LegacyTable.GROWTH, row.id) { row.convert(person.id, accounts[row.createdBy]) } }
    }.orEmpty()
    val bags = household.bags.mapNotNull { row -> problems.collect(LegacyTable.FREEZER, row.id) { row.convert(row.createdBy?.let(accounts::get)) } }

    if (problems.all.isNotEmpty()) return ConversionResult.Refused(problems.all.distinct())
    return ConversionResult.Ready(
        ConvertedHousehold(
            timezone = request.mapping.timezone,
            parents = parents,
            child = child,
            childFeatures = childFeatures(events, growth),
            mom = mom,
            contractionsEnabled = !household.hideContractions,
            medications = medications.medications,
            events = events,
            growth = growth,
            bags = bags,
            intervalsDropped = medications.intervalsDropped,
        ),
    )
}

/** Les essentiels d'un nouvel enfant, plus chaque fonction dont la 0.20 a au moins une donnée. */
private fun childFeatures(events: List<ConvertedEvent>, growth: List<ConvertedGrowth>): List<Feature> = buildList {
    addAll(Feature.ESSENTIALS)
    if (events.any { it.event.type == EventType.OUTING }) add(Feature.OUTINGS)
    if (growth.isNotEmpty()) add(Feature.GROWTH)
}
