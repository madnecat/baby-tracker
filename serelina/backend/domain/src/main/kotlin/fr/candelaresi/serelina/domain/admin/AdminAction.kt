package fr.candelaresi.serelina.domain.admin

/** Ce que l'administration fait à un compte (B-114 ; `admin_actions.action`, « Journal des actions » H10.19). */
enum class AdminActionKind(val code: String) {
    BLOCK("block"),
    UNBLOCK("unblock"),
    DELETE("delete"),
    ;

    companion object {
        /** Une action déjà en base, donc déjà vérifiée (contrainte CHECK). */
        fun trusted(stored: String): AdminActionKind =
            requireNotNull(entries.firstOrNull { it.code == stored }) { "unknown admin action in database" }
    }
}

/** Le motif d'un blocage ou d'une suppression : une liste fermée, jamais un texte libre (base-de-donnees.md). */
enum class AdminReason(val code: String) {
    ABUSE("abus"),
    GDPR_REQUEST("demande_rgpd"),
    OTHER("autre"),
    ;

    companion object {
        /** Le motif de ce texte, ou `null` s'il n'en est pas un. */
        fun parse(code: String): AdminReason? = entries.firstOrNull { it.code == code }

        /** Un motif déjà en base, donc déjà vérifié (contrainte CHECK). */
        fun trusted(stored: String): AdminReason = requireNotNull(parse(stored)) { "unknown admin reason in database" }
    }
}
