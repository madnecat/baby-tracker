package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.ChoiceTile
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.diaper_consistency
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** Ce qu'il y a dans la couche (planche H2.7). La consistance ne se demande que s'il y a des selles. [chips] : en pastilles, dans un volet étroit. */
@Composable
internal fun DiaperChoices(diaper: Diaper?, onDiaper: (Diaper) -> Unit, consistency: Consistency?, onConsistency: (Consistency?) -> Unit, chips: Boolean = false) =
    // Sans écart entre les tuiles et la consistance : cachée, elle ne doit rien ajouter.
    Column {
        if (chips) SingleChoiceChips(Diaper.entries.map { stringResource(it.label) }, diaper?.ordinal, { onDiaper(Diaper.entries[it]) })
        else EqualRow(Modifier.fillMaxWidth().selectableGroup(), gap = 10.dp) {
            Diaper.entries.forEach { ChoiceTile(stringResource(it.label), it == diaper, { onDiaper(it) }) }
        }
        Appearing(diaper?.takeIf { it.dirty }) {
            Column(Modifier.padding(top = Space.l), Arrangement.spacedBy(Space.m)) {
                GroupName(stringResource(Res.string.diaper_consistency))
                SingleChoiceChips(
                    Consistency.entries.map { stringResource(it.label) },
                    consistency?.ordinal,
                    { index -> onConsistency(Consistency.entries[index].takeIf { it != consistency }) },
                )
            }
        }
    }
