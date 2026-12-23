package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Space

/**
 * La feuille d'une tablette ou d'un ordinateur : le même contenu que [Sheet], dans un panneau à droite (planches H9.5
 * à H9.7). La coquille de l'app le place, le fait glisser et dessine son fond.
 *
 * [closing] : il est en train de partir, ses boutons ne répondent plus.
 */
@Composable
internal fun SidePanel(
    title: String,
    owner: Owner?,
    closing: Boolean,
    close: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) = OnCard {
    Column(
        modifier.fillMaxHeight()
            .semantics { paneTitle = title }
            // 8 sous la barre du système, et au moins 21 : le titre du panneau s'aligne sur l'en-tête de l'écran.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)
                    .add(WindowInsets(top = 8.dp)).union(WindowInsets(top = 21.dp)),
            )
            .ignoreTouches(closing),
    ) {
        PaneHeader(title, owner, close, margin = Space.xl, ownerBelow = true)
        // Un autre contenu dans le même panneau repart du haut.
        val scroll = key(title) { rememberScrollState() }
        Column(
            Modifier.verticalScroll(scroll)
                .padding(start = Space.xl, end = Space.xl, top = Space.l, bottom = Space.xl),
            Arrangement.spacedBy(Space.l),
        ) { content(close) }
    }
}
