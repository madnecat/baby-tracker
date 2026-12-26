package fr.candelaresi.serelina.ui.journal.entry

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.VolumeStepper
import fr.candelaresi.serelina.ui.contraction.Intensity
import fr.candelaresi.serelina.ui.contraction.IntensityChips
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.afterFeed
import fr.candelaresi.serelina.ui.event.consistency
import fr.candelaresi.serelina.ui.event.contents
import fr.candelaresi.serelina.ui.event.dirty
import fr.candelaresi.serelina.ui.event.doseAmount
import fr.candelaresi.serelina.ui.event.doseUnit
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.intensity
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.quality
import fr.candelaresi.serelina.ui.event.tenthsC
import fr.candelaresi.serelina.ui.event.volumeMl
import fr.candelaresi.serelina.ui.event.wet
import fr.candelaresi.serelina.ui.log.AfterFeed
import fr.candelaresi.serelina.ui.log.BottleContents
import fr.candelaresi.serelina.ui.log.Consistency
import fr.candelaresi.serelina.ui.log.Diaper
import fr.candelaresi.serelina.ui.log.DiaperChoices
import fr.candelaresi.serelina.ui.log.FeedChoices
import fr.candelaresi.serelina.ui.log.FeedQuality
import fr.candelaresi.serelina.ui.log.TemperatureWheel
import fr.candelaresi.serelina.ui.log.Temperatures
import fr.candelaresi.serelina.ui.log.Volumes
import fr.candelaresi.serelina.ui.medication.DoseStepper
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bottle_contents
import fr.candelaresi.serelina.ui.resources.dose
import fr.candelaresi.serelina.ui.resources.log_volume
import fr.candelaresi.serelina.ui.resources.temperature_measure
import fr.candelaresi.serelina.ui.units.Dose
import org.jetbrains.compose.resources.stringResource

/** « Les mêmes contrôles que la saisie » (planche H3.5). [onTyped] : faux pendant qu'un nombre est à moitié tapé. */
@Composable
internal fun EntryEditors(edits: EntryEdits, onTyped: (Boolean) -> Unit, onChange: (EntryEdits) -> Unit) {
    val event = edits.shown
    when (event.kind) {
        // Pas pendant qu'elle dure : on ne sait pas encore comment elle s'est passée.
        EventKind.Breastfeeding -> if (event.end != null) FeedChoices(
            FeedQuality.entries.find { it.code == event.quality },
            { onChange(edits.withQuality(it)) },
            AfterFeed.entries.find { it.code == event.afterFeed },
            { onChange(edits.withAfterFeed(it)) },
        )
        EventKind.Bottle -> BottleEditor(event, edits, onTyped, onChange)
        EventKind.Diaper -> DiaperChoices(
            Diaper.entries.find { it.wet == event.wet && it.dirty == event.dirty },
            { onChange(edits.withDiaper(it)) },
            Consistency.entries.find { it.code == event.consistency },
            { onChange(edits.withConsistency(it)) },
            // À côté de la liste, trois tuiles ne tiennent pas de front.
            chips = LocalInSidePane.current,
        )
        EventKind.Temperature -> event.tenthsC?.let { tenths ->
            GroupName(stringResource(Res.string.temperature_measure))
            TemperatureWheel(tenths.coerceIn(Temperatures.first(), Temperatures.last())) { onChange(edits.withTemperature(it)) }
        }
        EventKind.Medication -> DoseStepper(
            Dose.of(event.doseAmount),
            event.doseUnit,
            stringResource(Res.string.dose),
            // Vidée, le serveur y remettrait celle de la fiche.
            optional = edits.saved.doseAmount == null,
            onTyped,
        ) { onChange(edits.withDose(it)) }
        EventKind.Contraction -> if (event.end != null) IntensityChips(Intensity.of(event.intensity)) { onChange(edits.withIntensity(it)) }
        // Une durée, et rien d'autre : ses heures se changent sur la frise.
        EventKind.Sleep, EventKind.Outing, EventKind.TummyTime, null -> Unit
    }
}

@Composable
private fun BottleEditor(event: EventResponse, edits: EntryEdits, onTyped: (Boolean) -> Unit, onChange: (EntryEdits) -> Unit) {
    GroupName(stringResource(Res.string.log_volume))
    VolumeStepper(event.volumeMl ?: 0, Volumes, stringResource(Res.string.log_volume), onTyped) { onChange(edits.withVolume(it)) }
    GroupName(stringResource(Res.string.bottle_contents))
    val contents = BottleContents.of(event.contents)
    SingleChoiceChips(BottleContents.entries.map { stringResource(it.label) }, contents?.ordinal, { index -> onChange(edits.withContents(BottleContents.entries[index].takeIf { it != contents })) })
}
