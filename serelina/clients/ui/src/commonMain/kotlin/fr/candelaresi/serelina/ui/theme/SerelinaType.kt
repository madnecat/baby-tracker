package fr.candelaresi.serelina.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.inter
import org.jetbrains.compose.resources.Font

/**
 * Les styles de texte (design-system.md, § 2). Les tailles sont en `sp` : elles suivent la taille de texte
 * réglée sur le téléphone. Aucun style n'a de couleur : elle vient du rôle (`Serelina.colors`).
 */
@Immutable
internal class SerelinaType(font: FontFamily) {
    val screenTitle = style(font, 34, 40, FontWeight.Bold, (-0.02).em)
    val timer = style(font, 56, 60, FontWeight.Bold, (-0.02).em, tabular = true)

    /** Le second minuteur d'une carte. */
    val timerSmall = style(font, 28, 32, FontWeight.Bold, (-0.02).em, tabular = true)

    /** Le temps de la mini-barre. */
    val timerBar = style(font, 20, 26, FontWeight.Bold, (-0.02).em, tabular = true)

    /** La valeur choisie sur la roue d'une feuille. */
    val wheelValue = style(font, 34, 40, FontWeight.Bold, tabular = true)
    val figure = style(font, 24, 30, FontWeight.Bold, (-0.01).em, tabular = true)
    val figureSmall = style(font, 17, 22, FontWeight.SemiBold, tabular = true)

    /** Le titre d'une feuille. */
    val sheetTitle = style(font, 20, 26, FontWeight.Bold)
    val title = style(font, 17, 22, FontWeight.SemiBold)
    val body = style(font, 15, 22, FontWeight.Normal)
    val button = style(font, 15, 20, FontWeight.SemiBold)
    val label = style(font, 13, 18, FontWeight.Normal)
    val labelStrong = style(font, 13, 18, FontWeight.SemiBold)
    val caption = style(font, 11, 14, FontWeight.Medium, 0.01.em, tabular = true)
}

/** Chiffres tabulaires : tous de la même largeur, pour qu'un chrono ne tremble pas et que des valeurs s'alignent. */
internal fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

private fun style(
    font: FontFamily,
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    letterSpacing: TextUnit = 0.sp,
    tabular: Boolean = false,
) = TextStyle(
    fontFamily = font,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = letterSpacing,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
).let { if (tabular) it.tabular() else it }

/** Inter, en un seul fichier : une police variable, dont les quatre graisses de la charte sont des réglages. */
@Composable
internal fun rememberSerelinaType(): SerelinaType {
    val fonts = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
        .map { Font(Res.font.inter, it) }
    return remember(fonts) { SerelinaType(FontFamily(fonts)) }
}
