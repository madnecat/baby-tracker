package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.warning_already_logged
import fr.candelaresi.serelina.ui.resources.warning_just_given
import fr.candelaresi.serelina.ui.resources.warning_last
import fr.candelaresi.serelina.ui.resources.warning_last_value
import fr.candelaresi.serelina.ui.resources.warning_late_dose
import fr.candelaresi.serelina.ui.resources.warning_log_nothing
import fr.candelaresi.serelina.ui.resources.warning_next
import fr.candelaresi.serelina.ui.resources.warning_rule
import fr.candelaresi.serelina.ui.resources.warning_too_soon
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.currentMinute
import org.jetbrains.compose.resources.stringResource

/**
 * « Plus tôt que prévu sur la fiche » (planche H2.22), sous le nom du médicament : dit ce qui est déjà noté, avant qu'on donne deux fois la même dose.
 * Ne bloque pas : la prescription peut différer.
 */
@Composable
internal fun WarningSheet(medication: MedicationResponse, onLateDose: () -> Unit, close: () -> Unit) {
    val now = currentMinute()
    val rule = DoseRule.of(medication, LocalHouseholdClock.current)
    val next = rule.nextPossible()
    val tooSoon = next != null && next > now
    val title = when {
        tooSoon -> Res.string.warning_too_soon
        // Rien ne l'attend, mais une dose vient juste d'être notée, par l'autre parent peut-être.
        rule.justGiven(now) -> Res.string.warning_just_given
        // La dernière dose est plus ancienne : on en note une à une heure passée, ou la feuille est restée ouverte.
        else -> Res.string.warning_already_logged
    }
    Column(
        Modifier.fillMaxWidth().border(Sizes.buttonLine, Serelina.colors.text, Shapes.card).padding(Space.l).semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(Space.m),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(Res.drawable.ic_circle_alert, label = null, size = 20.dp)
            Text(stringResource(title), style = Serelina.type.button)
        }
        medication.doses.maxOrNull()?.let {
            Fact(stringResource(Res.string.warning_last), stringResource(Res.string.warning_last_value, dayTime(it, now), agoText(it, now)))
        }
        if (tooSoon) Fact(stringResource(Res.string.warning_next), nextDoseText(medication, next, now))
    }
    Text(
        listOfNotNull(stringResource(Res.string.warning_rule, ruleText(medication)).takeUnless { rule.onDemand }, adviceText()).joinToString(" "),
        color = Serelina.colors.text2,
        style = Serelina.type.label,
    )
    PrimaryButton(stringResource(Res.string.warning_log_nothing), close, Modifier.fillMaxWidth())
    TextAction(stringResource(Res.string.warning_late_dose), onLateDose, Modifier.fillMaxWidth())
}

/** « Dernière dose » en petit, « 6:30, il y a 3 h 11 » en grand. */
@Composable
private fun Fact(label: String, value: String) = Column {
    Text(label, color = Serelina.colors.text2, style = Serelina.type.label)
    Text(value, style = Serelina.type.title)
}
