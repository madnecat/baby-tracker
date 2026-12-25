package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.theme.Space

/** Une semaine ou un mois : le dessin, et ses [cards] dessous ; à sa droite en large (planches H9.11 et H9.12). */
@Composable
internal fun PeriodLayout(filters: @Composable () -> Unit, chart: @Composable () -> Unit, cards: @Composable ColumnScope.() -> Unit) = ScrollingColumn {
    filters()
    if (LocalScreenContext.current.window == WindowClass.Large) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.l)) {
            Box(Modifier.weight(1f)) { chart() }
            Column(Modifier.width(260.dp), Arrangement.spacedBy(Space.m), content = cards)
        }
    } else {
        chart()
        cards()
    }
}
