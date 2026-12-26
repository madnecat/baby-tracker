package fr.candelaresi.serelina.ui.growth.measure

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.DayWheel
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.RecentDayChips
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.measure_date
import fr.candelaresi.serelina.ui.resources.measure_date_row
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** « Mesurée le » : aujourd'hui, hier, ou un jour depuis la naissance. */
@Composable
internal fun MeasuredOnChips(draft: MeasureDraft, birth: LocalDate, today: LocalDate, onChange: (MeasureDraft) -> Unit) =
    RecentDayChips(stringResource(Res.string.measure_date), draft.measuredOn, draft.otherDay, birth, today) { day, other -> onChange(draft.copy(measuredOn = day, otherDay = other)) }

/** La date d'une mesure déjà notée : une ligne, qui ouvre la roue des jours. */
@Composable
internal fun MeasuredOnRow(draft: MeasureDraft, birth: LocalDate, today: LocalDate, last: Boolean, onChange: (MeasureDraft) -> Unit) {
    val title = stringResource(Res.string.measure_date)
    ListRow(stringResource(Res.string.measure_date_row), value = measureDay(draft.measuredOn, today), divider = !last && !draft.otherDay) { onChange(draft.copy(otherDay = !draft.otherDay)) }
    Appearing(Unit.takeIf { draft.otherDay }) {
        DayWheel(draft.measuredOn, minOf(birth, draft.measuredOn)..today, title, Modifier.padding(bottom = Space.m)) { onChange(draft.copy(measuredOn = it)) }
    }
}
