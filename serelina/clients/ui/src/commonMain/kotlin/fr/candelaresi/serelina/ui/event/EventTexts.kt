package fr.candelaresi.serelina.ui.event

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.diaper_both
import fr.candelaresi.serelina.ui.resources.diaper_dirty
import fr.candelaresi.serelina.ui.resources.diaper_wet
import fr.candelaresi.serelina.ui.resources.event_running
import fr.candelaresi.serelina.ui.resources.preset_ibuprofen
import fr.candelaresi.serelina.ui.resources.preset_iron
import fr.candelaresi.serelina.ui.resources.preset_paracetamol
import fr.candelaresi.serelina.ui.resources.preset_vitamin_d
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.preciseDurationText
import fr.candelaresi.serelina.ui.units.doseText
import fr.candelaresi.serelina.ui.units.temperatureText
import fr.candelaresi.serelina.ui.units.volumeText
import org.jetbrains.compose.resources.stringResource

/** Entre deux précisions, partout dans l'app : « gauche · 14 min ». */
internal const val SEPARATOR = " · "

/** Le nom d'un médicament : traduit s'il a été choisi dans la liste, sinon tel que la famille l'a écrit. */
@Composable
internal fun medicationName(name: String, presetKey: String?): String = when (presetKey) {
    "paracetamol" -> stringResource(Res.string.preset_paracetamol)
    "ibuprofen" -> stringResource(Res.string.preset_ibuprofen)
    "vitamin_d" -> stringResource(Res.string.preset_vitamin_d)
    "iron" -> stringResource(Res.string.preset_iron)
    else -> name
}

/** Le nom d'une saisie : « Couche », ou celui du médicament. */
@Composable
internal fun eventName(event: EventResponse, medications: List<MedicationNameResponse>): String {
    val medication = medications.find { it.id == event.medicationId }
    return when {
        medication != null -> medicationName(medication.name, medication.presetKey)
        else -> event.kind?.let { stringResource(it.label) } ?: event.type
    }
}

/** Sa précision : « pipi », « 1 h 05 », « 120 ml », « gauche · 18 min ». */
@Composable
internal fun eventDetail(event: EventResponse): String? = when (event.kind) {
    EventKind.Breastfeeding -> feedDetail(event)
    EventKind.Bottle -> event.volumeMl?.let { volumeText(it) }
    EventKind.Diaper -> when {
        event.wet && event.dirty -> stringResource(Res.string.diaper_both)
        event.wet -> stringResource(Res.string.diaper_wet)
        event.dirty -> stringResource(Res.string.diaper_dirty)
        else -> null
    }
    EventKind.Medication -> doseText(event.doseAmount, event.doseUnit)
    EventKind.Temperature -> event.tenthsC?.let { temperatureText(it) }
    EventKind.Contraction -> event.duration?.let { preciseDurationText(it) } ?: stringResource(Res.string.event_running)
    EventKind.Sleep, EventKind.Outing, EventKind.TummyTime -> event.duration?.let { durationText(it) } ?: stringResource(Res.string.event_running)
    null -> null
}

/** Une tétée d'un seul côté dit lequel ; des deux côtés, sa durée suffit. */
@Composable
private fun feedDetail(event: EventResponse): String {
    val side = event.sidesGiven.singleOrNull()?.let { stringResource(it.label) }
    val length = event.duration?.let { durationText(it) } ?: stringResource(Res.string.event_running)
    return listOfNotNull(side, length).joinToString(SEPARATOR)
}
