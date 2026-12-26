package fr.candelaresi.serelina.ui.text

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.list_and
import org.jetbrains.compose.resources.stringResource

/** « de Léa », « d'Emma » en français ; le prénom seul ailleurs, où la phrase porte la marque. */
@Composable
internal fun ofName(name: String): String = if (currentLanguage() == AppLanguage.French.code) frenchOf(name) else name

/** « Léa », « Léa et Tom », « Léa, Tom et Zoé ». Vide sans personne. */
@Composable
internal fun listText(items: List<String>): String =
    if (items.size < 2) items.firstOrNull().orEmpty() else stringResource(Res.string.list_and, items.dropLast(1).joinToString(", "), items.last())

/** « de Léa », « d'Emma » : l'élision du français devant une voyelle ou un h. */
internal fun frenchOf(name: String): String {
    val first = name.firstOrNull()?.lowercaseChar() ?: return "de "
    // Un y suivi d'une consonne se lit comme un i (« d'Yves », mais « de Yann »).
    val elides = first in ELIDING || (first == 'y' && name.getOrNull(1)?.lowercaseChar()?.let { it !in VOWELS } == true)
    return if (elides) "d’$name" else "de $name"
}

private const val VOWELS = "aàâäeéèêëiîïoôöuùûüœæ"
private const val ELIDING = VOWELS + "h"
