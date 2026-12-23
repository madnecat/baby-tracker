package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.APPEAR_MILLIS
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SwitchRow
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.FlowAction
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.FlowStep
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.feature_bottle
import fr.candelaresi.serelina.ui.resources.feature_breastfeeding
import fr.candelaresi.serelina.ui.resources.feature_contractions
import fr.candelaresi.serelina.ui.resources.feature_contractions_detail
import fr.candelaresi.serelina.ui.resources.feature_diapers
import fr.candelaresi.serelina.ui.resources.feature_growth
import fr.candelaresi.serelina.ui.resources.feature_medication
import fr.candelaresi.serelina.ui.resources.feature_outings
import fr.candelaresi.serelina.ui.resources.feature_sleep
import fr.candelaresi.serelina.ui.resources.features_essentials
import fr.candelaresi.serelina.ui.resources.features_from_birth
import fr.candelaresi.serelina.ui.resources.features_intro
import fr.candelaresi.serelina.ui.resources.features_optional
import fr.candelaresi.serelina.ui.resources.features_pregnancy
import fr.candelaresi.serelina.ui.resources.features_title
import fr.candelaresi.serelina.ui.resources.flow_continue
import fr.candelaresi.serelina.ui.resources.flow_skip
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * « Ce qui sera suivi » (planches H7.5 et H7.5 bis). C'est « Continuer », ou « Passer », qui crée l'enfant : voir
 * [ChildDraft].
 */
@Composable
internal fun FeaturesScreen(model: FeaturesModel, firstSteps: Boolean, onBack: () -> Unit, onDone: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(model.initialChoices) }
    val toggle = { key: String, on: Boolean ->
        // Pendant l'envoi, rien ne bouge ; sans griser les interrupteurs, qui clignoteraient.
        if (!model.sending) chosen = if (on) chosen + key else chosen - key
    }
    OnDone(model) { onDone() }
    // L'échec s'affiche au-dessus du bouton et le pousse : il faut pouvoir réessayer sans défiler.
    val button = remember { BringIntoViewRequester() }
    LaunchedEffect(model.problem) {
        if (model.problem == null) return@LaunchedEffect
        delay(APPEAR_MILLIS.toLong())
        button.bringIntoView()
    }
    // Le geste de retour du téléphone, que masquer « Retour » n'arrête pas.
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = model.locked) {}

    FlowScreen(
        stringResource(Res.string.features_title),
        // Pendant l'envoi, sans effet mais toujours là : le masquer le ferait clignoter.
        onBack = { if (!model.locked) onBack() }.takeUnless { model.noWayBack },
        // L'enfant existe mais un réglage échoue : sans « Retour » ni « Passer », on resterait coincé.
        action = if (firstSteps || model.noWayBack) FlowAction(stringResource(Res.string.flow_skip), model::skip) else null,
        step = FlowStep.Features.takeIf { firstSteps },
        footer = {
            // Au-dessus du bouton : sous les interrupteurs, l'échec serait hors de l'écran.
            model.problem?.let { ProblemNote(flowProblemText(it)) }
            PrimaryButton(
                stringResource(Res.string.flow_continue),
                { model.confirm(chosen) },
                Modifier.fillMaxWidth().bringIntoViewRequester(button),
                busy = model.sending,
            )
        },
    ) {
        Text(
            stringResource(Res.string.features_intro),
            Modifier.padding(horizontal = Space.xs),
            color = Serelina.colors.text2,
            style = Serelina.type.label,
        )
        if (model.parents.isNotEmpty()) {
            val title = stringResource(Res.string.feature_contractions)
            val rows = model.parents.map {
                Tracked(it.id, title, stringResource(Res.string.feature_contractions_detail, it.displayName.orEmpty()))
            }
            TrackedGroup(stringResource(Res.string.features_pregnancy), rows, chosen, toggle)
        }
        val essentials = if (model.expected) Res.string.features_from_birth else Res.string.features_essentials
        TrackedGroup(stringResource(essentials), EssentialFeatures.map { feature(it) }, chosen, toggle)
        TrackedGroup(stringResource(Res.string.features_optional), OptionalFeatures.map { feature(it) }, chosen, toggle)
    }
}

/** Une ligne à allumer : [key] est ce que le modèle reçoit. */
private class Tracked(val key: String, val name: String, val detail: String? = null)

@Composable
private fun feature(code: String) = Tracked(
    code,
    stringResource(
        when (code) {
            "breastfeeding" -> Res.string.feature_breastfeeding
            "bottle" -> Res.string.feature_bottle
            "diapers" -> Res.string.feature_diapers
            "sleep" -> Res.string.feature_sleep
            "medication_temperature" -> Res.string.feature_medication
            "outings" -> Res.string.feature_outings
            else -> Res.string.feature_growth
        },
    ),
)

@Composable
private fun TrackedGroup(title: String, rows: List<Tracked>, chosen: List<String>, onToggle: (String, Boolean) -> Unit) = Column(
    verticalArrangement = Arrangement.spacedBy(Space.m),
) {
    GroupName(title, Modifier.padding(start = Space.xs, top = 6.dp))
    ListCard(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, row ->
            if (index > 0) ListDivider()
            SwitchRow(row.name, row.key in chosen, { onToggle(row.key, it) }, detail = row.detail)
        }
    }
}
