package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.event.toResponse
import fr.candelaresi.serelina.app.history.toResponse
import fr.candelaresi.serelina.contract.DoseResponse
import fr.candelaresi.serelina.contract.FeverCard
import fr.candelaresi.serelina.contract.Last24hCard
import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.contract.NextSleepCard
import fr.candelaresi.serelina.contract.NightSummaryCard
import fr.candelaresi.serelina.domain.event.MedicationDetails
import fr.candelaresi.serelina.domain.event.TemperatureDetails
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.sleep.NextSleep
import fr.candelaresi.serelina.domain.today.Fever
import fr.candelaresi.serelina.domain.today.Last24h
import fr.candelaresi.serelina.domain.today.NightSummary
import fr.candelaresi.serelina.persistence.household.EventRow

// Les cartes d'Aujourd'hui dans le format de l'API (B-112) : seulement la mise en forme de ce que le domaine a
// calculé (instants en ISO 8601, codes en texte).

internal fun NightSummary.toCard() = NightSummaryCard(
    morning = night.morning.toString(),
    from = night.from.toString(),
    to = until.toString(),
    sleepMinutes = sleepMinutes,
    wakings = wakings,
    longestSleepMinutes = longestSleepMinutes,
    feeds = counts.feeds,
    diapers = counts.diapers,
    medications = counts.medications,
)

internal fun NextSleep.toCard() = NextSleepCard(
    state = state.code,
    kind = kind?.code,
    from = from?.toString(),
    to = to?.toString(),
    point = point?.toString(),
    lastWakeAt = lastWakeAt?.toString(),
    asleepSince = asleepSince?.toString(),
    pastTypical = pastTypical,
    confidence = confidence.code,
    personal = personal,
    samples = samples,
    phase = phase.phase,
    flags = flags,
)

/** Les noms à écrire à côté des prises. */
internal fun List<Medication>.toNames() = map { MedicationNameResponse(it.id.toString(), it.name, it.presetKey) }

/** [rows] : les saisies chargées, pour répondre les dernières avec leurs dates d'écriture. [medications] : les fiches de leurs prises. */
internal fun Last24h.toCard(rows: List<EventRow>, medications: List<Medication>): Last24hCard {
    val byId = rows.associateBy { it.event.id }
    return Last24hCard(
        from = from.toString(),
        segments = segments.map { it.toResponse() },
        feeds = counts.feeds,
        diapers = counts.diapers,
        sleepMinutes = sleepMinutes,
        medications = counts.medications,
        temperatures = counts.temperatures,
        latest = latest.mapNotNull { byId[it.id]?.toResponse() },
        medicationNames = medications.filter { m -> latest.any { it.medicationId == m.id } }.toNames(),
    )
}

/** [medications] : les fiches des prises, même retirées, pour le nom de la dernière. */
internal fun feverCard(fever: Fever, medications: List<Medication>): FeverCard {
    val dose = fever.lastDose
    val details = dose?.details as? MedicationDetails
    val medication = medications.find { it.id == dose?.medicationId }
    return FeverCard(
        tenthsC = (fever.temperature.details as TemperatureDetails).tenthsC,
        measuredAt = fever.temperature.startedAt.toString(),
        lastDose = dose?.let {
            DoseResponse(
                medicationId = it.medicationId?.toString(),
                name = medication?.name,
                presetKey = medication?.presetKey,
                givenAt = it.startedAt.toString(),
                doseAmount = details?.doseAmount?.toDouble(),
                doseUnit = details?.doseUnit,
            )
        },
    )
}
