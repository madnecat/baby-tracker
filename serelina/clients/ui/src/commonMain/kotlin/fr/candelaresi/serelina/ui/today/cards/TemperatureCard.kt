package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.DoseResponse
import fr.candelaresi.serelina.contract.FeverCard
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.medicationName
import fr.candelaresi.serelina.ui.event.tenthsC
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.event_temperature
import fr.candelaresi.serelina.ui.resources.ic_phone
import fr.candelaresi.serelina.ui.resources.ic_thermometer
import fr.candelaresi.serelina.ui.resources.temperature_advice
import fr.candelaresi.serelina.ui.resources.temperature_advice_no_number
import fr.candelaresi.serelina.ui.resources.temperature_dose
import fr.candelaresi.serelina.ui.resources.today_link_curve
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.units.temperatureText
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * « Température » (planches H1.3 et H1.20), quelle que soit la valeur : l'app n'a pas de seuil et ne dit pas « fièvre ».
 * Pas de rouge non plus : ce n'est ni une erreur ni une action définitive.
 */
@Composable
internal fun TemperatureCard(fever: FeverCard, now: Instant, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    CardHeader(
        stringResource(Res.string.event_temperature),
        Res.drawable.ic_thermometer,
        end = if (onOpen == null) null else ({ CardLink(stringResource(Res.string.today_link_curve)) }),
    )
    Text(temperatureText(fever.tenthsC), style = Serelina.type.figure)
    CardLabel(listOfNotNull(agoText(Instant.parse(fever.measuredAt), now), fever.lastDose?.let { doseTaken(it) }).joinToString(SEPARATOR))
    ListDivider()
    Row(Modifier.padding(top = 2.dp), Arrangement.spacedBy(Space.s), Alignment.CenterVertically) {
        Icon(Res.drawable.ic_phone, label = null, size = Sizes.iconSmall)
        val number = medicalNumber(LocalHouseholdClock.current.timeZone)
        Text(
            if (number == null) stringResource(Res.string.temperature_advice_no_number) else stringResource(Res.string.temperature_advice, number),
            style = Serelina.type.label,
        )
    }
}

/** « paracétamol à 13:50 » : au milieu d'une phrase, un nom suggéré perd sa majuscule ; un nom écrit par la famille, non. */
@Composable
private fun doseTaken(dose: DoseResponse): String? {
    val name = medicationName(dose.name ?: return null, dose.presetKey)
    val inSentence = if (dose.presetKey == null) name else name.replaceFirstChar { it.lowercase() }
    return stringResource(Res.string.temperature_dose, inSentence, listTime(Instant.parse(dose.givenAt)))
}

/** Le numéro à appeler, d'après le fuseau du foyer. `null` : un pays dont l'app n'est pas sûre ; mieux vaut n'en donner aucun. */
internal fun medicalNumber(timeZone: TimeZone): String? = when (timeZone.id) {
    "Europe/Paris", "Europe/Monaco" -> "15"
    "Europe/London", "Europe/Belfast" -> "111"
    else -> null
}
