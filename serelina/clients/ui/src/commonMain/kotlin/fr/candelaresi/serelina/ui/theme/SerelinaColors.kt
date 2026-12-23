package fr.candelaresi.serelina.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import fr.candelaresi.serelina.ui.theme.BrandColors.Cream
import fr.candelaresi.serelina.ui.theme.BrandColors.Indigo
import fr.candelaresi.serelina.ui.theme.BrandColors.LightSand
import fr.candelaresi.serelina.ui.theme.BrandColors.Night
import fr.candelaresi.serelina.ui.theme.BrandColors.Sand
import fr.candelaresi.serelina.ui.theme.BrandColors.Slate

/** Les rôles de couleur d'un thème (design-system.md, « Thèmes »). */
@Immutable
internal data class SerelinaColors(
    val isDark: Boolean,
    val text: Color,
    /** Dates, unités, libellés. */
    val text2: Color,
    /** Désactivé, inactif, « estimation ». */
    val text3: Color,
    /** Filets et séparateurs. */
    val line: Color,
    val primary: Color,
    val onPrimary: Color,
    /** Contour et icône d'une erreur ou d'une action définitive ; fond du bouton d'alerte. */
    val alert: Color,
    val onAlert: Color,
    /** Le texte d'une erreur ou d'une action définitive : le rouge ne se lit pas sur l'Indigo. */
    val alertText: Color,
    /** Ce qui assombrit l'écran derrière une feuille. */
    val scrim: Color,
    /** Le voile derrière l'onglet affiché ou la ligne choisie d'une liste. */
    val selected: Color,
    /** L'interrupteur éteint. */
    val switchOff: Color,
    /** Le contour de la case vide. */
    val checkboxLine: Color,
    val data: DataColors,
    val page: SurfaceColors,
    val card: SurfaceColors,
)

/**
 * Les couleurs qui dépendent de l'endroit : directement sur l'écran, ou dans une carte ou une feuille.
 *
 * En sombre, un bouton secondaire a un contour sur l'écran, mais un fond Indigo dans une carte Nuit. Le composant
 * lit `Serelina.surface` et n'a pas à savoir où il est posé.
 */
@Immutable
internal data class SurfaceColors(
    val background: Color,
    /** Le filet autour de la carte ; absent en sombre. */
    val outline: Color?,
    /** Le fond du bouton secondaire ; absent : contour de la couleur du texte. */
    val secondaryFill: Color?,
    /** Le fond d'une tuile, d'un encart, d'un champ ou de la ligne choisie d'une roue. */
    val inset: Color,
    /** Le filet de ces éléments ; absent en sombre. */
    val insetOutline: Color?,
)

/** Les couleurs des données : une couleur, un sens. Le Sable veut dire « repas », et rien d'autre. */
@Immutable
internal data class DataColors(
    val sleep: Color,
    val feeding: Color,
    val bottle: Color,
    val diaper: Color,
    val outing: Color,
    /** Médicament, température, contraction : la couleur du texte ; la forme fait la différence. */
    val other: Color,
)

internal val LightColors = SerelinaColors(
    isDark = false,
    text = Indigo,
    text2 = Slate,
    text3 = Indigo.copy(alpha = 0.40f),
    line = LightSand,
    primary = Indigo,
    onPrimary = Cream,
    alert = BrandColors.Alert,
    onAlert = Cream,
    alertText = BrandColors.Alert,
    scrim = Indigo.copy(alpha = 0.40f),
    selected = Indigo.copy(alpha = 0.12f),
    switchOff = LightSand,
    checkboxLine = Slate,
    data = DataColors(sleep = Indigo, feeding = Sand, bottle = LightSand, diaper = Slate, outing = Slate, other = Indigo),
    page = SurfaceColors(Cream, outline = null, secondaryFill = null, inset = Cream, insetOutline = LightSand),
    card = SurfaceColors(Cream, outline = LightSand, secondaryFill = null, inset = Cream, insetOutline = LightSand),
)

internal val DarkColors = SerelinaColors(
    isDark = true,
    text = Cream,
    text2 = Cream.copy(alpha = 0.65f),
    text3 = Cream.copy(alpha = 0.40f),
    line = Slate,
    primary = Cream,
    onPrimary = Night,
    alert = BrandColors.Alert,
    onAlert = Cream,
    alertText = Cream,
    scrim = Night.copy(alpha = 0.60f),
    selected = Cream.copy(alpha = 0.12f),
    switchOff = Slate,
    checkboxLine = Cream.copy(alpha = 0.65f),
    data = DataColors(sleep = Slate, feeding = Sand, bottle = LightSand, diaper = Cream, outing = Slate, other = Cream),
    page = SurfaceColors(Indigo, outline = null, secondaryFill = null, inset = Night, insetOutline = null),
    card = SurfaceColors(Night, outline = null, secondaryFill = Indigo, inset = Indigo, insetOutline = null),
)

/** La plage de nuit : l'écran passe en Nuit, même en thème clair. Une carte y ressort en Indigo (planche H1.21). */
internal val NightColors = DarkColors.copy(
    page = SurfaceColors(Night, outline = null, secondaryFill = Indigo, inset = Indigo, insetOutline = null),
    card = SurfaceColors(Indigo, outline = null, secondaryFill = Night, inset = Night, insetOutline = null),
)
