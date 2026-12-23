package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.medicationName
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.card_daily
import fr.candelaresi.serelina.ui.resources.card_dose
import fr.candelaresi.serelina.ui.resources.card_interval
import fr.candelaresi.serelina.ui.resources.card_limit
import fr.candelaresi.serelina.ui.resources.card_no_limit
import fr.candelaresi.serelina.ui.resources.card_on_demand
import fr.candelaresi.serelina.ui.resources.log_other
import fr.candelaresi.serelina.ui.resources.medication_name
import fr.candelaresi.serelina.ui.resources.medication_name_suggested
import fr.candelaresi.serelina.ui.theme.Space
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.stringResource

/** Le nom : une pastille suggérée, ou « Autre… » et un champ. [changing] : le nom d'une fiche, qu'on ne suggère plus. */
@Composable
internal fun NameFields(card: MedicationCard, name: TextFieldState, changing: Boolean, onChange: (MedicationCard) -> Unit) = Column {
    if (!changing) {
        Group(stringResource(Res.string.medication_name_suggested)) {
            SingleChoiceChips(
                Presets.map { medicationName(it, it) } + stringResource(Res.string.log_other),
                if (card.typed) Presets.size else Presets.indexOf(card.preset).takeIf { it >= 0 },
                { index -> onChange(card.copy(preset = Presets.getOrNull(index), typed = index == Presets.size)) },
            )
        }
    }
    Appearing(Unit.takeIf { card.typed }) {
        TextField(
            name,
            stringResource(Res.string.medication_name),
            if (changing) Modifier else Modifier.padding(top = Space.m),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
    }
}

/** La dose habituelle et son unité. [cardUnit] : celle de la fiche, proposée même si l'app ne la connaît pas (« sachet »). */
@Composable
internal fun DoseFields(card: MedicationCard, cardUnit: String?, onChange: (MedicationCard) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    DoseStepper(card.dose, card.unit, stringResource(Res.string.card_dose), optional = true) { onChange(card.copy(dose = it)) }
    val units = (listOfNotNull(cardUnit?.takeIf { DoseUnit.of(it) == null }) + DoseUnit.entries.map { it.code })
    SingleChoiceChips(units.map { unitText(it) }, units.indexOf(card.unit), { onChange(card.copy(unit = units[it])) })
}

private val UsualIntervals = listOf(4, 6, 8, 12).map { it * 60 }

/** La roue de « Autre… » part de la valeur la plus prudente : l'app ne propose pas de règle. */
private const val WHEEL_START_MINUTES = MINUTES_PER_DAY
private const val WHEEL_START_LIMIT = 1

/** « Écart entre deux prises ». [cardMinutes] : celui de la fiche, qui a sa pastille même s'il n'est pas courant. */
@Composable
internal fun RhythmFields(card: MedicationCard, cardMinutes: Int?, onChange: (MedicationCard) -> Unit) = Group(stringResource(Res.string.card_interval)) {
    val rhythms = (UsualIntervals + listOfNotNull(cardMinutes)).distinct().sorted().map(Rhythm::Every) + Rhythm.Daily + Rhythm.OnDemand
    Column {
        SingleChoiceChips(
            rhythms.map { rhythmText(it) } + stringResource(Res.string.log_other),
            if (card.otherRhythm) rhythms.size else rhythms.indexOf(card.rhythm).takeIf { it >= 0 },
            { index ->
                val chosen = rhythms.getOrNull(index)
                if (chosen != null) onChange(card.copy(rhythm = chosen, otherRhythm = false))
                else if (!card.otherRhythm) onChange(card.copy(rhythm = card.rhythm as? Rhythm.Every ?: Rhythm.Every(WHEEL_START_MINUTES), otherRhythm = true))
            },
        )
        Appearing((card.rhythm as? Rhythm.Every)?.takeIf { card.otherRhythm }) { shown ->
            val values = MedicationCard.WheelMinutes
            Wheel(
                values.map { intervalText(it) },
                values.indexOfLast { it <= shown.minutes }.coerceAtLeast(0),
                // La roue qui s'en va ne doit plus rien écrire.
                { if (card.otherRhythm) onChange(card.copy(rhythm = Rhythm.Every(values[it]))) },
                stringResource(Res.string.card_interval),
                Modifier.padding(top = Space.m, start = 30.dp, end = 30.dp),
            )
        }
    }
}

@Composable
private fun rhythmText(rhythm: Rhythm): String = when (rhythm) {
    is Rhythm.Every -> intervalText(rhythm.minutes)
    Rhythm.Daily -> stringResource(Res.string.card_daily)
    Rhythm.OnDemand -> stringResource(Res.string.card_on_demand)
}

private val UsualLimits = listOf(3, 4, 5)

/** « Maximum par 24 h ». [cardLimit] : celui de la fiche. */
@Composable
internal fun LimitFields(card: MedicationCard, cardLimit: Int?, onChange: (MedicationCard) -> Unit) = Group(stringResource(Res.string.card_limit)) {
    val limits = (UsualLimits + listOfNotNull(cardLimit)).distinct().sorted() + NO_LIMIT
    Column {
        SingleChoiceChips(
            limits.map { if (it == NO_LIMIT) stringResource(Res.string.card_no_limit) else "$it" } + stringResource(Res.string.log_other),
            if (card.otherLimit) limits.size else limits.indexOf(card.limit).takeIf { it >= 0 },
            { index ->
                val chosen = limits.getOrNull(index)
                if (chosen != null) onChange(card.copy(limit = chosen, otherLimit = false))
                else if (!card.otherLimit) onChange(card.copy(limit = card.limit?.takeIf { it != NO_LIMIT } ?: WHEEL_START_LIMIT, otherLimit = true))
            },
        )
        Appearing(card.limit?.takeIf { card.otherLimit }) { shown ->
            val values = MedicationCard.WheelLimits
            Wheel(
                values.map { "$it" },
                values.indexOf(shown).coerceAtLeast(0),
                { if (card.otherLimit) onChange(card.copy(limit = values[it])) },
                stringResource(Res.string.card_limit),
                Modifier.padding(top = Space.m, start = 30.dp, end = 30.dp),
            )
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    GroupName(title)
    content()
}
