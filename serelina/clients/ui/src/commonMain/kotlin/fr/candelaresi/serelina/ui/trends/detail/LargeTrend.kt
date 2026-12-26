package fr.candelaresi.serelina.ui.trends.detail

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.TrendPeriod
import fr.candelaresi.serelina.ui.trends.TrendsSession

/** Au téléphone : la période au-dessus du dessin, les jours, la légende et les trois chiffres dessous. Les explications se lisent en faisant défiler. */
private val AroundPhoneChart = 270.dp

/** Sur un grand écran, les explications tiennent aussi. */
private val AroundWideChart = 340.dp

/** Un graphique en grand, seul ou à côté de la liste : le dessin prend toute la hauteur que l'écran laisse, sans devenir démesuré. */
@Composable
internal fun LargeTrend(kind: TrendKind, session: TrendsSession, period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit) = BoxWithConstraints {
    val context = LocalScreenContext.current
    val room = maxHeight - context.bottomSpace
    val height = if (context.window == WindowClass.Compact) (room - AroundPhoneChart).coerceIn(150.dp, 420.dp)
    else (room - AroundWideChart).coerceIn(240.dp, 480.dp)
    ScrollingColumn { TrendDetail(kind, session, period, onPeriod, height) }
}
