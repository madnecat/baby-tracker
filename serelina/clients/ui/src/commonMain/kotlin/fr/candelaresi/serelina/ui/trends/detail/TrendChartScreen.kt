package fr.candelaresi.serelina.ui.trends.detail

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.tab_trends
import fr.candelaresi.serelina.ui.resources.trend_temperature_detail
import fr.candelaresi.serelina.ui.resources.trends_overline
import fr.candelaresi.serelina.ui.resources.trends_overline_period
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.TrendPeriod
import fr.candelaresi.serelina.ui.trends.TrendsSession
import org.jetbrains.compose.resources.stringResource

/** La période au-dessus du dessin, les jours, la légende et les trois chiffres dessous, avec leurs espaces. */
private val AroundChart = 270.dp

/** Un graphique en grand (planche H4.4). À côté de la liste, en large, il n'a que sa carte (planche H10.2). */
@Composable
internal fun TrendChartScreen(screen: Screen.TrendChart, navigator: Navigator, session: TrendsSession, period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit) {
    val kind = screen.kind
    // Une autre personne n'a pas forcément ce graphique.
    val gone = !kind.existsFor(session.person)
    LaunchedEffect(gone) { if (gone) navigator.back(screen) }
    if (gone) return
    val name = nameOf(session.person)
    val overline = if (kind == TrendKind.Temperature) stringResource(Res.string.trends_overline, name, stringResource(Res.string.trend_temperature_detail))
    else stringResource(Res.string.trends_overline_period, name, stringResource(period.label))
    AppScreen(stringResource(kind.title), overline, BackLink(stringResource(Res.string.tab_trends)) { navigator.back(screen) }) {
        val context = LocalScreenContext.current
        BoxWithConstraints {
            // Au téléphone, la même largeur que dans la liste : c'est en hauteur que le graphique s'ouvre, jusqu'aux trois chiffres.
            val height = if (context.window == WindowClass.Compact) (maxHeight - context.bottomSpace - AroundChart).coerceIn(150.dp, 420.dp) else 240.dp
            ScrollingColumn { TrendDetail(kind, session, period, onPeriod, height) }
        }
    }
}
