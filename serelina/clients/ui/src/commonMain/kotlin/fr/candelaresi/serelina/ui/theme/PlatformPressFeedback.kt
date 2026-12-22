package fr.candelaresi.serelina.ui.theme

/** Ce que montre un élément sous le doigt : le standard de chaque plateforme (design/decisions.md, K2). */
internal enum class PressFeedback {
    /** L'onde Material, fournie par Compose. */
    Ripple,

    /** L'élément s'atténue, comme sur iOS (FadeIndication.kt). */
    Fade,
}

/**
 * `expect` annonce une déclaration que chaque plateforme fournit avec `actual`, un peu comme une méthode
 * `partial` dont le corps serait dans un projet par plateforme.
 */
internal expect val platformPressFeedback: PressFeedback
