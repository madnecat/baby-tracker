package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.ThawOptionResponse
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SplitRow
import fr.candelaresi.serelina.ui.components.VolumeStepper
import fr.candelaresi.serelina.ui.components.insetSurface
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.stock_empty_title
import fr.candelaresi.serelina.ui.resources.thaw_bag
import fr.candelaresi.serelina.ui.resources.thaw_confirm
import fr.candelaresi.serelina.ui.resources.thaw_confirm_all
import fr.candelaresi.serelina.ui.resources.thaw_from_last
import fr.candelaresi.serelina.ui.resources.thaw_from_start
import fr.candelaresi.serelina.ui.resources.thaw_leaves
import fr.candelaresi.serelina.ui.resources.thaw_leaves_last
import fr.candelaresi.serelina.ui.resources.thaw_not_enough
import fr.candelaresi.serelina.ui.resources.thaw_size
import fr.candelaresi.serelina.ui.resources.thaw_suggested
import fr.candelaresi.serelina.ui.resources.thaw_total_exact
import fr.candelaresi.serelina.ui.resources.thaw_total_more
import fr.candelaresi.serelina.ui.resources.thaw_whole_bags
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.units.volumeText
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Sans biberon noté : de quoi partir. */
private const val START_ML = 120
private val TargetMl = 1..2000

/** Le temps de finir une rafale d'appuis avant de demander les poches. */
private const val SETTLED_MILLIS = 300L

/** [lastBottleMl], [person] : le dernier biberon de la personne affichée, d'où part la taille. */
@Immutable
internal class ThawStart(val lastBottleMl: Int?, val person: String)

/** « Décongeler du lait » (planches H5.11 et H5.25) : la taille du biberon, et jusqu'à trois façons de l'atteindre. */
@Composable
internal fun ThawSheet(start: ThawStart, session: FreezerSession, onThawed: (List<FreezerBagResponse>) -> Unit) {
    val form = session.thawing
    OwnsSending(form)
    OnDone(form, onThawed)
    var target by rememberSaveable { mutableIntStateOf(start.lastBottleMl?.coerceIn(TargetMl) ?: START_ML) }
    var typed by remember { mutableStateOf(true) }
    val (plan, problem) = rememberPlan(target, session.reader)
    var index by rememberSaveable { mutableIntStateOf(0) }
    val option = plan?.options?.getOrNull(index) ?: plan?.options?.firstOrNull()
    ShowsChosen(session.highlighted, option)

    val size = stringResource(Res.string.thaw_size)
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        GroupName(size)
        VolumeStepper(target, TargetMl, size, { typed = it }) {
            target = it
            index = 0
        }
    }
    InfoNote(if (start.lastBottleMl == null) stringResource(Res.string.thaw_from_start) else stringResource(Res.string.thaw_from_last, ofName(start.person)))
    if (plan == null) return NothingYet(problem, session.reader::retry)
    if (option == null) return Text(stringResource(Res.string.stock_empty_title), style = Serelina.type.body)
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(Space.m)) {
        plan.options.forEachIndexed { position, shown ->
            ThawOption(shown, plan, suggested = position == 0 && plan.enough, selected = shown === option) { index = position }
        }
    }
    InfoNote(stringResource(Res.string.thaw_whole_bags), icon = Res.drawable.ic_info)
    RefusedNote(problem, session.reader::retry)
    StockProblemNote(form.problem)
    PrimaryButton(
        if (plan.enough) stringResource(Res.string.thaw_confirm, referencesText(option.bags.map { it.reference })) else stringResource(Res.string.thaw_confirm_all),
        { form.thaw(option.bags.map { it.id }) },
        Modifier.fillMaxWidth(),
        // Les options affichées doivent répondre à la taille affichée.
        enabled = typed && plan.targetMl == target,
        busy = form.sending,
    )
}

/** Les options pour [target]. Tant que les nouvelles ne sont pas là, celles d'avant restent à l'écran. */
@Composable
private fun rememberPlan(target: Int, reader: FreezerReader): Pair<ThawPlanResponse?, ApiProblem?> {
    var asked by remember { mutableIntStateOf(target) }
    LaunchedEffect(target) {
        delay(SETTLED_MILLIS)
        asked = target
    }
    val answer by remember(asked) { reader.plan(asked) }.collectAsStateWithLifecycle()
    var last by remember { mutableStateOf<ThawPlanResponse?>(null) }
    answer.value?.let { last = it }
    return last to answer.problem
}

/** Sur une grande fenêtre, les poches choisies ressortent dans la liste, à gauche (planche H10.7). */
@Composable
private fun ShowsChosen(highlighted: MutableState<Set<String>>, option: ThawOptionResponse?) {
    LaunchedEffect(option) { highlighted.value = option?.bags.orEmpty().map { it.id }.toSet() }
    DisposableEffect(Unit) { onDispose { highlighted.value = emptySet() } }
}

/** Des poches entières à sortir ensemble, ce qu'elles donnent, et ce qu'elles laissent se perdre. */
@Composable
private fun ThawOption(option: ThawOptionResponse, plan: ThawPlanResponse, suggested: Boolean, selected: Boolean, onSelect: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(Shapes.field).selectable(selected, role = Role.RadioButton, onClick = onSelect)
        .then(if (selected) Modifier.background(Serelina.surface.inset, Shapes.field).border(Sizes.focusLine, Serelina.colors.text, Shapes.field) else Modifier.insetSurface(Shapes.field)).padding(14.dp),
    Arrangement.spacedBy(Space.xs),
) {
    val bags = option.bags.map { stringResource(Res.string.thaw_bag, it.reference, volumeText(it.quantityMl)) }.joinToString(" + ")
    SplitRow(
        start = { Text(bags, it, style = Serelina.type.button) },
        end = if (suggested) ({ SuggestedTag() }) else null,
    )
    CardLabel(
        when {
            !plan.enough -> stringResource(Res.string.thaw_not_enough, volumeText(-option.overshootMl))
            option.overshootMl == 0 -> stringResource(Res.string.thaw_total_exact, volumeText(option.totalMl))
            else -> stringResource(Res.string.thaw_total_more, volumeText(option.totalMl), volumeText(option.overshootMl))
        },
    )
    option.leavesUrgent.forEach { LeavesUrgent(it) }
}

@Composable
private fun SuggestedTag() = Text(
    stringResource(Res.string.thaw_suggested),
    Modifier.background(Serelina.colors.primary, Shapes.pill).padding(horizontal = Space.s, vertical = 2.dp),
    color = Serelina.colors.onPrimary,
    style = Serelina.type.caption,
)

@Composable
private fun LeavesUrgent(bag: FreezerBagResponse) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    val days = bag.daysLeft ?: 0
    Icon(Res.drawable.ic_circle_alert, label = null, size = Sizes.iconSmall)
    Text(
        if (days == 0) stringResource(Res.string.thaw_leaves_last, bag.reference) else pluralStringResource(Res.plurals.thaw_leaves, days, bag.reference, days),
        style = Serelina.type.labelStrong,
    )
}
