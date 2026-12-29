package fr.candelaresi.serelina.ui.stores

import fr.candelaresi.serelina.ui.platform.AppLanguage

/** Un texte dans toutes les langues des stores. */
internal class Words(private val french: String, private val english: String) {
    fun of(language: AppLanguage) = when (language) {
        AppLanguage.French -> french
        AppLanguage.English -> english
    }
}
