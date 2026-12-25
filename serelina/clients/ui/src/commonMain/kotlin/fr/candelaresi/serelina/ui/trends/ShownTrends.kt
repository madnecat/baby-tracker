package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.currentDay

/**
 * Les graphiques de [period], ou [kind] seul. En changeant de période, ceux d'avant restent le temps que les nouveaux
 * arrivent : l'écran ne se vide pas à chaque appui.
 */
@Composable
internal fun shownTrends(session: TrendsSession, period: TrendPeriod, kind: TrendKind? = null): Resource<Trends> {
    val answer by remember(session.reader, period, kind) { session.reader.trends(period, kind) }.collectAsState()
    val received = answer.value
    val trends = remember(received) { received?.let(::Trends) }
    var last by remember(session.reader, kind) { mutableStateOf<Trends?>(null) }
    if (trends != null) last = trends
    // Minuit est passé : les jours ont tous glissé d'un cran, et rien d'autre ne le dit.
    val today = currentDay()
    val late = trends != null && trends.lastDay < today
    LaunchedEffect(session.reader, period, today, late) { if (late) session.reader.retry() }
    return Resource(trends ?: last.takeIf { answer.problem == null }, answer.problem)
}

/** Un graphique : celui de la liste, déjà là, ou demandé seul quand il n'y est pas (la température, depuis Aujourd'hui). */
@Composable
internal fun shownTrend(session: TrendsSession, period: TrendPeriod, kind: TrendKind): Resource<Trends> {
    val list = shownTrends(session, period)
    return if (list.value?.get(kind) == null && list.value != null) shownTrends(session, period, kind) else list
}
