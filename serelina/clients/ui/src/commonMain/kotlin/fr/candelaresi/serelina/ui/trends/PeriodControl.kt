package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.SegmentedControl
import org.jetbrains.compose.resources.stringResource

/** « 7 jours · 30 jours · 3 mois ». */
@Composable
internal fun PeriodControl(period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) = SegmentedControl(
    TrendPeriod.entries.map { stringResource(it.label) },
    period.ordinal,
    { onPeriod(TrendPeriod.entries[it]) },
    modifier,
    fill = fill,
    small = true,
)
