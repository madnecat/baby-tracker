package fr.candelaresi.serelina.ui.growth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.growth.chart.GrowthChart
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.age_years
import fr.candelaresi.serelina.ui.resources.growth_choose_reference
import fr.candelaresi.serelina.ui.resources.growth_curves_boys
import fr.candelaresi.serelina.ui.resources.growth_curves_end
import fr.candelaresi.serelina.ui.resources.growth_curves_girls
import fr.candelaresi.serelina.ui.resources.growth_expected
import fr.candelaresi.serelina.ui.resources.growth_home_other
import fr.candelaresi.serelina.ui.resources.growth_home_weight
import fr.candelaresi.serelina.ui.resources.growth_no_reference
import fr.candelaresi.serelina.ui.resources.growth_overline
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.tab_trends
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.trends.TrendKind
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** La colonne des mesures, à droite du graphique en large (planche H10.4). */
private val MeasuresWidth = 272.dp

/** La croissance d'un enfant (planches H4.6, H4.7, H4.11 et H10.4) : ses mesures sur les courbes de l'OMS. */
@Composable
internal fun GrowthScreen(navigator: Navigator, session: GrowthSession) {
    val person = session.person
    // Une autre personne n'est pas forcément suivie.
    val gone = !TrendKind.Growth.existsFor(person)
    LaunchedEffect(gone) { if (gone) navigator.back(Screen.Growth) }
    if (gone) return
    val answer by session.reader.growth.collectAsState()
    val growth = answer.value
    // Ici : tourner l'appareil change la mise en page, pas la courbe choisie.
    var kind by rememberSaveable { mutableStateOf(MeasureKind.Weight) }
    AskForReference(navigator, session, growth)
    val back = BackLink(stringResource(Res.string.tab_trends)) { navigator.back(Screen.Growth) }
    AppScreen(stringResource(TrendKind.Growth.title), stringResource(Res.string.growth_overline, nameOf(person)), back) {
        ScrollingColumn {
            if (growth == null) return@ScrollingColumn NothingYet(answer.problem, session.reader::retry)
            val birth = growth.birthDate?.let(LocalDate::parse) ?: return@ScrollingColumn Card(Modifier.fillMaxWidth()) { CardHint(stringResource(Res.string.growth_expected)) }
            RefusedNote(answer.problem, session.reader::retry)
            val onReference = { navigator.openPanel(Panel.GrowthReference(person.id)) }
            val measures: @Composable () -> Unit = {
                MeasuresCard(growth, onAdd = { navigator.openPanel(Panel.Measure(person.id)) }) { navigator.openPanel(Panel.Measure(person.id, it.id)) }
            }
            BoxWithConstraints {
                val window = LocalScreenContext.current.window
                val height = if (window == WindowClass.Compact) 180.dp else 300.dp
                if (window == WindowClass.Large && maxWidth >= MeasuresWidth * 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                        Box(Modifier.weight(1f)) { CurvesCard(kind, { kind = it }, growth, birth, height, onReference) }
                        Box(Modifier.width(MeasuresWidth)) { measures() }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                    CurvesCard(kind, { kind = it }, growth, birth, height, onReference)
                    measures()
                }
            }
        }
    }
}

/** Le sexe n'est pas précisé, et la référence pas encore choisie : la question s'ouvre avec l'écran. Refermée, elle revient à la prochaine ouverture. */
@Composable
private fun AskForReference(navigator: Navigator, session: GrowthSession, growth: GrowthResponse?) {
    var asked by rememberSaveable(session.person.id) { mutableStateOf(false) }
    val missing = growth != null && growth.birthDate != null && growth.reference == null
    LaunchedEffect(missing) {
        if (!missing || asked || navigator.panel != null) return@LaunchedEffect
        asked = true
        navigator.openPanel(Panel.GrowthReference(session.person.id))
    }
}

@Composable
private fun CurvesCard(
    kind: MeasureKind,
    onKind: (MeasureKind) -> Unit,
    growth: GrowthResponse,
    birth: LocalDate,
    height: Dp,
    onReference: () -> Unit,
) = Card(Modifier.fillMaxWidth()) {
    val age = ageInMonths(birth, LocalHouseholdClock.current.today())
    val compact = LocalScreenContext.current.window == WindowClass.Compact
    SegmentedControl(
        MeasureKind.entries.map { stringResource(it.label) },
        kind.ordinal,
        { onKind(MeasureKind.entries[it]) },
        if (compact) Modifier.fillMaxWidth() else Modifier,
        fill = compact,
        small = true,
    )
    Spacer(Modifier.height(Space.xs))
    GrowthChart(kind, growth, age, height)
    InfoNote(noteOf(kind, growth, age), icon = Res.drawable.ic_info)
    if (growth.reference == null) TextAction(stringResource(Res.string.growth_choose_reference), onReference)
}

/** L'avertissement est toujours là, avec d'où viennent les courbes et où elles s'arrêtent. */
@Composable
private fun noteOf(kind: MeasureKind, growth: GrowthResponse, ageMonths: Float): String {
    val curves = when (growth.reference) {
        null -> stringResource(Res.string.growth_no_reference)
        ChildSex.Male.code -> stringResource(Res.string.growth_curves_boys)
        else -> stringResource(Res.string.growth_curves_girls)
    }
    val end = if (growth.reference != null && ageMonths >= kind.curveEnd) {
        (kind.curveEnd / 12).let { stringResource(Res.string.growth_curves_end, pluralStringResource(Res.plurals.age_years, it, it)) }
    } else null
    return listOfNotNull(stringResource(if (kind == MeasureKind.Weight) Res.string.growth_home_weight else Res.string.growth_home_other), curves, end).joinToString(" ")
}
