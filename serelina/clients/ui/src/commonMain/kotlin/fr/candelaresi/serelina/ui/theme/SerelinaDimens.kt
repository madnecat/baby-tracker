package fr.candelaresi.serelina.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Les espacements : une grille de 4, sept valeurs (design-system.md, § 3). */
internal object Space {
    /** Une valeur et son unité, une icône et son texte. */
    val xs = 4.dp

    /** Les lignes d'une carte, deux pastilles. */
    val s = 8.dp

    /** Entre deux cartes. */
    val m = 12.dp

    /** L'intérieur d'une carte ; la marge de l'écran au téléphone. */
    val l = 16.dp

    /** Entre deux sections ; la marge en largeur moyenne. */
    val xl = 24.dp

    /** La marge en grande largeur. */
    val xxl = 32.dp

    /** Les grands vides. */
    val xxxl = 48.dp
}

internal object Shapes {
    val small = RoundedCornerShape(8.dp)
    val field = RoundedCornerShape(12.dp)
    val card = RoundedCornerShape(20.dp)
    val giant = RoundedCornerShape(28.dp)

    /** Le panneau de droite, posé par-dessus l'écran. */
    val panel = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val pill = CircleShape
}

internal object Sizes {
    /** La cible tactile minimale. */
    val touch = 48.dp

    /** La hauteur minimale d'une ligne de liste. */
    val row = 52.dp
    val icon = 24.dp

    /** Dans une ligne de texte : une erreur, un encart. */
    val iconSmall = 16.dp

    /** Dans les tuiles de la feuille du +. */
    val tileIcon = 28.dp
    val hairline = 1.dp
    val buttonLine = 1.5.dp

    /** Le contour d'un champ actif ou en erreur. */
    val focusLine = 2.dp
}

/** La colonne d'un formulaire sur une fenêtre large (planche H10.21). */
internal val FormWidth = 420.dp
