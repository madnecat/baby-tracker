package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.MenuInset
import fr.candelaresi.serelina.ui.components.menuPressArea
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.ic_chevron_down
import fr.candelaresi.serelina.ui.resources.ic_globe
import fr.candelaresi.serelina.ui.resources.language
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

internal class LanguageChoice(val current: AppLanguage, val onChange: (AppLanguage) -> Unit)

/** La pastille de la langue. Elle suit l'appareil tant qu'on n'y touche pas. */
@Composable
internal fun LanguageMenu(choice: LanguageChoice, color: Color) = Box {
    var open by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalContentColor provides color) {
        Row(
            // 48 pour le doigt, 32 pour l'œil : le contour est dessiné à l'intérieur.
            Modifier.heightIn(min = Sizes.touch).clip(Shapes.pill).clickable(role = Role.DropdownList) { open = true }
                .padding(vertical = Space.s).border(Sizes.hairline, color.copy(alpha = 0.4f), Shapes.pill).heightIn(min = 32.dp)
                .padding(horizontal = Space.m),
            Arrangement.spacedBy(Space.s),
            Alignment.CenterVertically,
        ) {
            Icon(Res.drawable.ic_globe, stringResource(Res.string.language), size = Sizes.iconSmall)
            Text(choice.current.label, style = Serelina.type.labelStrong)
            Icon(Res.drawable.ic_chevron_down, label = null, size = Sizes.iconSmall)
        }
    }
    DropdownMenu(
        open,
        onDismissRequest = { open = false },
        shape = Shapes.card,
        containerColor = Serelina.colors.card.background,
        border = Serelina.colors.card.outline?.let { BorderStroke(Sizes.hairline, it) },
    ) {
        AppLanguage.entries.forEach { language ->
            val selected = language == choice.current
            val pick = {
                open = false
                choice.onChange(language)
            }
            Row(
                Modifier.padding(horizontal = MenuInset).widthIn(min = 160.dp).fillMaxWidth().heightIn(min = Sizes.touch)
                    .menuPressArea(Modifier.selectable(selected, role = Role.RadioButton, onClick = pick)),
                Arrangement.spacedBy(Space.m),
                Alignment.CenterVertically,
            ) {
                Text(language.label, Modifier.weight(1f), Serelina.colors.text, style = Serelina.type.body)
                if (selected) Icon(Res.drawable.ic_check, label = null, size = 20.dp, color = Serelina.colors.text)
            }
        }
    }
}
