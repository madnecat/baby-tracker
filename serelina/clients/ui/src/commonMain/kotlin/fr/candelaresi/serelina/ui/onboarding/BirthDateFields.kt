package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_birth
import fr.candelaresi.serelina.ui.resources.child_birth_date
import fr.candelaresi.serelina.ui.resources.child_due_date
import fr.candelaresi.serelina.ui.resources.child_expected
import fr.candelaresi.serelina.ui.resources.child_other_date
import fr.candelaresi.serelina.ui.resources.child_today
import fr.candelaresi.serelina.ui.resources.child_yesterday
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.shortDateFormat
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

/**
 * « Naissance » ou « Date prévue » : les pastilles, et la roue qu'ouvrent les deux dernières. [born] : l'enfant est né,
 * « À venir » n'est plus une réponse (planche H7.10).
 */
@Composable
internal fun BirthDateFields(form: ChildForm, today: LocalDate, born: Boolean = false, onChange: (ChildForm) -> Unit) = Column(
    verticalArrangement = Arrangement.spacedBy(Space.m),
) {
    val label = when {
        form.expected -> Res.string.child_due_date
        born -> Res.string.child_birth_date
        else -> Res.string.child_birth
    }
    GroupName(stringResource(label))
    // Sans écart entre les pastilles et la roue : fermée, elle ne doit rien ajouter.
    Column {
        SingleChoiceChips(
            listOfNotNull(
                stringResource(Res.string.child_today),
                stringResource(Res.string.child_yesterday),
                stringResource(Res.string.child_other_date),
                if (born) null else stringResource(Res.string.child_expected),
            ),
            form.choice?.ordinal,
            { onChange(form.choose(BirthChoice.entries[it], today)) },
        )
        // `contentKey` : la roue qui s'en va garde ses dates, seule la nouvelle suit la saisie.
        AnimatedContent(form, contentKey = { it.wheelChoice }) { shown ->
            val choice = shown.wheelChoice
            if (choice != null) {
                DateWheel(choice, shown.date, today, Modifier.padding(top = Space.m)) {
                    // La roue qui s'en va ne doit plus rien écrire.
                    if (form.choice == choice) onChange(form.pick(it))
                }
            }
        }
    }
}

private val ChildForm.wheelChoice get() = choice?.takeIf { it == BirthChoice.Other || it == BirthChoice.Expected }

@Composable
private fun DateWheel(choice: BirthChoice, date: String?, today: LocalDate, modifier: Modifier, onPick: (LocalDate) -> Unit) {
    val dates = remember(choice, today) {
        val range = ChildForm.wheelRange(choice, today)
        List(range.start.daysUntil(range.endInclusive) + 1) { range.start.plus(it, DateTimeUnit.DAY) }
    }
    val format = shortDateFormat()
    // La première date change quand les noms des mois sont chargés.
    val labels = remember(dates, format(today)) { dates.map(format) }
    Wheel(
        labels,
        date?.let { dates.first().daysUntil(LocalDate.parse(it)) }?.coerceIn(dates.indices) ?: dates.lastIndex,
        { onPick(dates[it]) },
        stringResource(if (choice == BirthChoice.Expected) Res.string.child_due_date else Res.string.child_birth_date),
        modifier.padding(horizontal = 30.dp),
    )
}

/** Le nom d'un groupe de pastilles : « Naissance », « Sexe ». */
@Composable
internal fun GroupName(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, color = Serelina.colors.text2, style = Serelina.type.labelStrong)
