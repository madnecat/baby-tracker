package fr.candelaresi.serelina.ui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.SystemBars
import fr.candelaresi.serelina.ui.components.IconAction
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.ThemeMode
import org.jetbrains.compose.resources.stringResource

/**
 * La page de démonstration du design system, dans les versions de test : tous les composants, à comparer aux planches
 * (design/canvas, Ref-* et HF-*). Un composant neuf s'ajoute ici en même temps.
 *
 * Ses textes sont des exemples, en français seulement : ils ne passent pas par les traductions.
 */
@Composable
internal fun ShowcaseScreen(onClose: () -> Unit, onSystemBars: (SystemBars) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(ThemeMode.Light) }
    LaunchedEffect(mode) {
        val dark = mode != ThemeMode.Light
        onSystemBars(SystemBars(lightTopIcons = dark, lightBottomIcons = dark))
    }
    SerelinaTheme(mode) {
        Column(
            Modifier.fillMaxSize().background(Serelina.surface.background).safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Une colonne de téléphone, même sur une tablette ou sur le web.
            val column = Modifier.widthIn(max = 420.dp).padding(horizontal = Space.l)
            Header(mode, { mode = it }, onClose, column)
            Column(
                Modifier.verticalScroll(rememberScrollState()).then(column).padding(vertical = Space.xl),
                Arrangement.spacedBy(Space.xxl),
            ) {
                SheetsSection()
                ButtonsSection()
                ChoicesSection()
                FieldsSection()
                ValuesSection()
                ListsSection()
                TimersSection()
                TypeSection()
                ColorsSection()
                IconsSection()
            }
        }
    }
}

@Composable
private fun Header(mode: ThemeMode, onMode: (ThemeMode) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(top = Space.s), Arrangement.spacedBy(Space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Composants", Modifier.weight(1f).semantics { heading() }, style = Serelina.type.screenTitle)
            IconAction(Res.drawable.ic_x, stringResource(Res.string.action_close), onClose)
        }
        SegmentedControl(
            listOf("Clair", "Sombre", "Nuit"),
            mode.ordinal,
            { onMode(ThemeMode.entries[it]) },
            Modifier.fillMaxWidth(),
            fill = true,
        )
    }
}

/** Une partie de la page, avec son titre. */
@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m)) {
        Text(title, Modifier.semantics { heading() }, style = Serelina.type.sheetTitle)
        content()
    }
}

/** Le nom d'un groupe, comme au-dessus des pastilles d'une feuille. */
@Composable
internal fun GroupLabel(text: String) = Text(text, color = Serelina.colors.text2, style = Serelina.type.labelStrong)
