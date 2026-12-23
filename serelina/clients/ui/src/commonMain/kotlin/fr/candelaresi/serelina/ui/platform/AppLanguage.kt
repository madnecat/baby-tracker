package fr.candelaresi.serelina.ui.platform

/** Les langues de l'app, chacune dans la sienne. C-213 (Langues) ajoutera les autres. */
internal enum class AppLanguage(val code: String, val label: String) {
    English("en", "English"),
    French("fr", "Français"),
    ;

    companion object {
        /** L'anglais pour une langue que l'app n'a pas : c'est aussi celle de ses textes par défaut. */
        fun of(code: String) = entries.find { it.code == code } ?: English
    }
}
