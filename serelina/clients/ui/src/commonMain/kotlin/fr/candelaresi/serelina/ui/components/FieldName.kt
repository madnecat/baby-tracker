package fr.candelaresi.serelina.ui.components

/**
 * Comment le lecteur d'écran apprend le nom d'un champ.
 *
 * iOS : par une description, lue avant le texte saisi. Android : TalkBack lirait cette description à la place du texte
 * saisi ; il prend donc le libellé affiché dans le champ.
 */
internal expect val fieldNamedByDescription: Boolean
