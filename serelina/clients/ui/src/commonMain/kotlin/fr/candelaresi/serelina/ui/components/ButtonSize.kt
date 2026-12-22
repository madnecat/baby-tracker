package fr.candelaresi.serelina.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/**
 * Les mesures d'un bouton. Sa hauteur est un minimum : il grandit avec la taille de texte du téléphone.
 *
 * [large] : un libellé plus grand.
 */
internal enum class ButtonSize(
    val minHeight: Dp,
    val sidePadding: Dp = Space.l,
    val iconSize: Dp = 18.dp,
    val large: Boolean = false,
) {
    /** Dans une carte. */
    Card(44.dp),

    /** Les − et + d'un réglage, le « + Noter » de la barre latérale. */
    Step(Sizes.touch),

    /** En bas d'une feuille ou d'un écran. */
    Sheet(52.dp),

    /** Le « + Noter » qui flotte sur l'écran d'un aidant : au téléphone (H1.11), puis sur une grande fenêtre (H10.10). */
    FloatingPhone(56.dp, sidePadding = 20.dp, iconSize = 22.dp, large = true),
    Floating(56.dp, sidePadding = 22.dp, iconSize = 20.dp),

    /** La plage de nuit : une seule main, dans le noir (planche H1.15). */
    Night(64.dp, iconSize = 22.dp, large = true),
}
