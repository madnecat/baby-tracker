package fr.candelaresi.serelina.ui.child

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_boy
import fr.candelaresi.serelina.ui.resources.child_girl
import fr.candelaresi.serelina.ui.resources.child_unspecified
import org.jetbrains.compose.resources.stringResource

/** « Fille », « Garçon », « Non précisé ». [phone] : en pastilles ; plus large, un seul contrôle étiré. */
@Composable
internal fun SexChoice(sex: ChildSex, phone: Boolean, onChange: (ChildSex) -> Unit) {
    val labels = listOf(
        stringResource(Res.string.child_girl),
        stringResource(Res.string.child_boy),
        stringResource(Res.string.child_unspecified),
    )
    val choose = { index: Int -> onChange(ChildSex.entries[index]) }
    if (phone) SingleChoiceChips(labels, sex.ordinal, choose)
    else SegmentedControl(labels, sex.ordinal, choose, Modifier.fillMaxWidth(), fill = true)
}
