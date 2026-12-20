package fr.candelaresi.serelina.domain.household

/**
 * Le rôle d'un membre dans son foyer (B-105 ; docs/v1/api.md, « Rôles et accès ») :
 * un **parent** fait tout dans son foyer ; un **aidant** (nounou, grands-parents) voit Aujourd'hui des
 * enfants et note pour eux, rien d'autre. [code] est la valeur de l'API et de la base (`memberships.role`).
 */
enum class Role(val code: String) {
    PARENT("parent"),
    CAREGIVER("caregiver"),
    ;

    companion object {
        /** Le rôle de ce texte, ou `null` s'il n'en est pas un. */
        fun parse(code: String): Role? = entries.firstOrNull { it.code == code }

        /** Un rôle déjà en base, donc déjà vérifié (contrainte CHECK). */
        fun trusted(stored: String): Role = requireNotNull(parse(stored)) { "unknown role in database" }
    }
}
