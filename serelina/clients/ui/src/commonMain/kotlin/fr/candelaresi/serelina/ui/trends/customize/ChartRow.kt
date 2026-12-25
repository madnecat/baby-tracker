package fr.candelaresi.serelina.ui.trends.customize

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.RoundAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_minus
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.resources.trends_hide
import fr.candelaresi.serelina.ui.resources.trends_show
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.trends.TrendKind
import io.ktor.client.call.body
import org.jetbrains.compose.resources.stringResource

/** Un graphique à ranger, à afficher ou à retirer. [handle], [action] : reçoivent son nom, pour le lecteur d'écran. */
@Composable
internal fun ChartRow(kind: TrendKind, last: Boolean, handle: (@Composable (String) -> Unit)?, action: @Composable (String) -> Unit) = Column {
    val name = stringResource(kind.label)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        if (handle != null) handle(name)
        Column(Modifier.weight(1f)) {
            Text(name, style = Serelina.type.body)
            kind.detail?.let { CardLabel(stringResource(it)) }
        }
        action(name)
    }
    if (!last) ListDivider()
}

@Composable
internal fun HideAction(name: String, enabled: Boolean, onClick: () -> Unit) = RoundAction(Res.drawable.ic_minus, stringResource(Res.string.trends_hide, name), onClick, enabled)

@Composable
internal fun ShowAction(name: String, onClick: () -> Unit) = RoundAction(Res.drawable.ic_plus, stringResource(Res.string.trends_show, name), onClick)
