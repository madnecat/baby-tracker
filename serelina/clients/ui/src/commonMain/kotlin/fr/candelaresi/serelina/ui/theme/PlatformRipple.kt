package fr.candelaresi.serelina.ui.theme

/**
 * L'onde Material au toucher : le standard d'Android et du web, pas celui d'iOS (design/decisions.md, K2).
 *
 * `expect` annonce une déclaration que chaque plateforme fournit avec `actual`, un peu comme une méthode
 * `partial` dont le corps serait dans un projet par plateforme.
 */
internal expect val platformHasRipple: Boolean
