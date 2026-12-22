package fr.candelaresi.serelina.ui.navigation

/**
 * Le retour, depuis le premier écran d'un autre onglet, mène-t-il à Aujourd'hui ? L'usage sur Android, où le geste sert
 * aussi à quitter l'app. Sur iPhone, glisser depuis le bord ne change jamais d'onglet.
 */
internal expect val backLeadsToToday: Boolean

/**
 * Le retour est-il toujours un glissement depuis le bord ? Sur iPad, il tire l'écran sous le doigt : il ne doit pas
 * fermer un panneau posé à l'autre bout, et perdre ce qu'on y saisit. La croix le ferme.
 */
internal expect val backIsAlwaysSwipe: Boolean
