package fr.candelaresi.serelina.domain.account

/**
 * Ce que les Réglages changent sur un compte (B-113 ; docs/v1/api.md, `PATCH /me`, écrans H6.5, H6.6) :
 * prénom, langue, unités, apparence. `null` : ce champ ne change pas. Ne s'obtient que par [check], donc
 * toujours valide.
 */
class ProfileChanges private constructor(
    val displayName: String?,
    val language: String?,
    val units: String?,
    val theme: ThemeChoice?,
) {
    val isEmpty: Boolean get() = displayName == null && language == null && units == null && theme == null

    override fun toString(): String = "ProfileChanges"

    companion object {
        /** `auto` dans la requête : revenir au réglage du téléphone (en base, pas de thème). */
        const val THEME_AUTO = "auto"

        fun check(displayName: String?, language: String?, units: String?, theme: String?): ProfileResult {
            val name = displayName?.let(AccountRules::normalizeDisplayName)
            return when {
                name != null && !AccountRules.isValidDisplayName(name) ->
                    ProfileResult.Invalid("displayName", "Display name must be 1 to ${AccountRules.DISPLAY_NAME_MAX} characters")
                language != null && language !in AccountRules.LANGUAGES -> ProfileResult.Invalid("language", "Language must be fr or en")
                units != null && units !in AccountRules.UNITS -> ProfileResult.Invalid("units", "Units must be metric or imperial")
                theme != null && theme != THEME_AUTO && theme !in AccountRules.THEMES ->
                    ProfileResult.Invalid("theme", "Theme must be light, dark or auto")
                else -> ProfileResult.Valid(
                    ProfileChanges(name, language, units, theme?.let { t -> ThemeChoice(t.takeUnless { it == THEME_AUTO }) }),
                )
            }
        }
    }
}

/** L'apparence choisie ; [stored] vide : « Auto ». */
@JvmInline
value class ThemeChoice(val stored: String?)

/** Des changements valides, ou le premier champ refusé (le message ne recopie jamais la valeur reçue). */
sealed interface ProfileResult {
    data class Valid(val changes: ProfileChanges) : ProfileResult
    data class Invalid(val field: String, val message: String) : ProfileResult
}
