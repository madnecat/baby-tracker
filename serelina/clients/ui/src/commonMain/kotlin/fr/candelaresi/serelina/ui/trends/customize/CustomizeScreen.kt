package fr.candelaresi.serelina.ui.trends.customize

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.DragHandle
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ReorderableColumn
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.tab_trends
import fr.candelaresi.serelina.ui.resources.trends_available
import fr.candelaresi.serelina.ui.resources.trends_customize
import fr.candelaresi.serelina.ui.resources.trends_features
import fr.candelaresi.serelina.ui.resources.trends_for_all
import fr.candelaresi.serelina.ui.resources.trends_shown
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.trends.TrendPeriod
import fr.candelaresi.serelina.ui.trends.TrendsSession
import fr.candelaresi.serelina.ui.trends.shownTrends
import org.jetbrains.compose.resources.stringResource

private val ListWidth = 560.dp

/**
 * « Personnaliser » (planche H4.5) : les graphiques affichés, à ranger, et ceux qu'on peut ajouter. Chaque geste s'applique
 * tout de suite. En large, deux colonnes, et l'on glisse de l'une à l'autre (planche H10.3).
 */
@Composable
internal fun CustomizeScreen(session: TrendsSession, period: TrendPeriod, onBack: () -> Unit) =
    AppScreen(stringResource(Res.string.trends_customize), back = BackLink(stringResource(Res.string.tab_trends), onBack)) {
        val (trends, problem) = shownTrends(session, period)
        ScrollingColumn {
            if (trends == null) return@ScrollingColumn NothingYet(problem, session.reader::retry)
            StaleNote(trends.receivedAt, problem, session.reader::retry)
            RefusedNote(session.choice.problem, session.choice::retry)
            val charts = ShownCharts(session.choice.pending ?: trends.charts.map { it.kind }, trends.available)
            val onChange = { changed: ShownCharts -> if (changed != charts) session.choice.show(changed.shown) }
            BoxWithConstraints {
                if (LocalScreenContext.current.window == WindowClass.Large && maxWidth >= ListWidth) ChartBoard(charts, onChange)
                else ChartLists(charts, onChange)
            }
            val all = stringResource(Res.string.trends_for_all).takeIf { session.severalChildren }
            CardLabel(listOfNotNull(all, stringResource(Res.string.trends_features)).joinToString(" "))
        }
    }

@Composable
private fun ChartLists(charts: ShownCharts, onChange: (ShownCharts) -> Unit) = Column(Modifier.widthIn(max = ListWidth), Arrangement.spacedBy(Space.m)) {
    ListCard {
        GroupName(stringResource(Res.string.trends_shown), Modifier.padding(top = Space.m, bottom = Space.xs))
        ReorderableColumn(charts.shown, onReorder = { onChange(charts.copy(shown = it)) }) { kind, handle, last ->
            ChartRow(kind, last, handle = { DragHandle(it, handle) }) { HideAction(it, charts.canHide) { onChange(charts.hide(kind)) } }
        }
    }
    if (charts.rest.isNotEmpty()) ListCard {
        GroupName(stringResource(Res.string.trends_available), Modifier.padding(top = Space.m, bottom = Space.xs))
        charts.rest.forEach { kind ->
            ChartRow(kind, last = kind == charts.rest.last(), handle = null) { ShowAction(it) { onChange(charts.show(kind)) } }
        }
    }
}
