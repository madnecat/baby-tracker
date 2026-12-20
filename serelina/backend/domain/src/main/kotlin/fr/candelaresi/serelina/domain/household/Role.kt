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

    /** Gère le foyer : membres, invitations, réglages (routes P). */
    val managesHousehold: Boolean get() = this == PARENT

    /** A sa fiche adulte dans le foyer (ses propres contractions, médicaments, températures). */
    val hasAdultProfile: Boolean get() = this == PARENT

    /** Ne voit que les enfants du foyer, pas les fiches adultes. */
    val seesChildrenOnly: Boolean get() = this == CAREGIVER

    companion object {
        /** Le rôle de ce texte, ou `null` s'il n'en est pas un. */
        fun parse(code: String): Role? = entries.firstOrNull { it.code == code }

        /** Un rôle déjà en base, donc déjà vérifié (contrainte CHECK). */
        fun trusted(stored: String): Role = requireNotNull(parse(stored)) { "unknown role in database" }
    }
}
