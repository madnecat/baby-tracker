package fr.candelaresi.serelina.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Les six couleurs de la charte (design/design-system.md, § 1). Aucune autre couleur dans l'app, sauf [Alert].
 *
 * Un écran ne s'en sert pas directement : il prend un rôle dans `Serelina.colors` ou `Serelina.surface`, qui
 * change avec le thème. Seule l'identité (écran de bienvenue) les utilise telles quelles.
 */
internal object BrandColors {
    val Indigo = Color(0xFF1A1D3A)
    val Night = Color(0xFF12142A)
    val Slate = Color(0xFF3B5A7A)
    val Sand = Color(0xFFC9A46C)
    val LightSand = Color(0xFFE6C48E)
    val Cream = Color(0xFFF7F3EC)

    /** Hors charte, usage restreint : actions définitives et erreurs qui bloquent une saisie. */
    val Alert = Color(0xFFB3261E)
}
