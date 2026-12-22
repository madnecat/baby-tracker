package fr.candelaresi.serelina.ui.navigation

/**
 * Le retour, depuis le premier écran d'un autre onglet, mène-t-il à Aujourd'hui ? L'usage sur Android, où le geste sert
 * aussi à quitter l'app. Sur iPhone, glisser depuis le bord ne change jamais d'onglet.
 */
internal expect val backLeadsToToday: Boolean
