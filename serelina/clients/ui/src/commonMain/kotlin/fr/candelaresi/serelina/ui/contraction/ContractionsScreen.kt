package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.candelaresi.serelina.contract.ContractionSeriesDetailResponse
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.backToList
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contractions_since
import fr.candelaresi.serelina.ui.resources.group_contractions
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** « 1 h » et « 2 h » jusqu'à maintenant, ou toute la série. */
private enum class SeriesView(val window: Duration?) { LastHour(1.hours), LastTwoHours(2.hours), Whole(null) }

/** À partir de là, la liste passe à côté des chiffres. */
private val SideBySideWidth = 720.dp

/**
 * La vue contractions (planches H8.4 et H8.5), ouverte depuis « Dernière heure » ou depuis une série du Journal. « 1 h » et
 * « 2 h » parlent de maintenant : une série passée n'a pas ces onglets.
 */
@Composable
internal fun ContractionsScreen(screen: Screen.Contractions, navigator: Navigator, personId: String, contractions: Contractions) {
    val other = personId != screen.personId
    // Une autre personne est affichée : cette série n'est pas la sienne.
    LaunchedEffect(other) { if (other) navigator.back(screen) }
    if (other) return
    val answer = contractions.read(screen.seriesId)
    val response = answer.value
    // Toutes ses contractions ont été effacées.
    val gone = answer.problem.refusal == ErrorCode.NOT_FOUND || response != null && response.selected == null
    LaunchedEffect(gone) { if (gone) navigator.back(screen) }
    var view by rememberSaveable { mutableStateOf(SeriesView.LastHour) }
    AppScreen(stringResource(Res.string.group_contractions), back = navigator.backToList(screen)) {
        ScrollingColumn {
            val series = response?.selected ?: return@ScrollingColumn NothingYet(answer.problem.takeUnless { gone }, contractions::retry)
            StaleNote(Instant.parse(response.serverNow), answer.problem, contractions::retry)
            if (series.summary.ongoing) {
                EveryMinute(contractions)
                Views(series.summary, view) { view = it }
            }
            SeriesContent(response, series, if (series.summary.ongoing) view else SeriesView.Whole)
        }
    }
}

/** « 1 h » se compte jusqu'à maintenant : sans nouvelle contraction, le temps qui passe change quand même les chiffres. */
@Composable
private fun EveryMinute(contractions: Contractions) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, contractions) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(1.minutes)
                contractions.retry()
            }
        }
    }
}

@Composable
private fun Views(series: ContractionSeriesResponse, view: SeriesView, onView: (SeriesView) -> Unit) = SegmentedControl(
    SeriesView.entries.map { it.window?.let { window -> durationText(window) } ?: stringResource(Res.string.contractions_since, listTime(Instant.parse(series.startedAt))) },
    view.ordinal,
    { onView(SeriesView.entries[it]) },
    Modifier.fillMaxWidth(),
    fill = true,
)

@Composable
private fun SeriesContent(response: ContractionsResponse, series: ContractionSeriesDetailResponse, view: SeriesView) {
    // L'heure de la réponse, et non celle de l'écran : les blocs dessinés sont ceux que les chiffres comptent.
    val now = Instant.parse(response.serverNow)
    val shown = view.window?.let { window -> series.contractions.filter { Instant.parse(it.startedAt) > now - window } } ?: series.contractions
    val figures: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            when (view) {
                SeriesView.LastHour -> WindowCard(response.lastHour, series.summary, shown, now)
                SeriesView.LastTwoHours -> WindowCard(response.lastTwoHours, series.summary, shown, now)
                SeriesView.Whole -> {
                    SeriesChartCard(series, now)
                    SeriesSummaryCard(series.summary)
                }
            }
        }
    }
    BoxWithConstraints {
        if (maxWidth < SideBySideWidth) Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            figures()
            ContractionList(shown)
        } else Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            Box(Modifier.weight(1f)) { figures() }
            Box(Modifier.weight(1f)) { ContractionList(shown) }
        }
    }
}
