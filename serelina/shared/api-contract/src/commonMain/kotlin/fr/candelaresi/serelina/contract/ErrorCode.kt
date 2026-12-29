package fr.candelaresi.serelina.contract

/**
 * Codes d'erreur stables de l'API (docs/v1/api.md, « Codes d'erreur »).
 *
 * Le client ne lit que [name] pour choisir le texte à afficher. En v1, on n'ajoute que :
 * ne jamais renommer ni supprimer un code (ErrorCodeTest le vérifie).
 */
enum class ErrorCode(val httpStatus: Int) {
    VALIDATION_FAILED(400),
    UNAUTHENTICATED(401),
    FORBIDDEN_ROLE(403),
    NOT_FOUND(404),
    INVALID_CREDENTIALS(401),
    EMAIL_NOT_VERIFIED(403),
    ACCOUNT_BLOCKED(403),
    TOO_MANY_ATTEMPTS(429),
    PASSWORD_TOO_SHORT(400),
    CURRENT_PASSWORD_WRONG(400),
    CONSENT_REQUIRED(400),
    TOKEN_INVALID(410),
    INVITATION_INVALID(410),
    ALREADY_MEMBER(409),
    ALREADY_IN_HOUSEHOLD(409),
    LAST_PARENT(409),
    FEATURE_DISABLED(409),
    TIMER_LIMIT_REACHED(409),
    TIMER_NOT_RUNNING(409),
    EVENT_TIMES_INVALID(400),
    EVENT_ID_CONFLICT(409),
    FREEZER_REFERENCE_TAKEN(409),
    FREEZER_BAG_NOT_FROZEN(409),
    ADMIN_PASSWORD_WRONG(400),

    // Ajoutés par B-101 (squelette du backend).
    /** Requête qui modifie quelque chose sans l'en-tête `X-Requested-With: serelina`. */
    CLIENT_HEADER_MISSING(403),
    /** Méthode HTTP non prévue sur une adresse qui existe. */
    METHOD_NOT_ALLOWED(405),
    /** Erreur non prévue côté serveur. Le détail n'est que dans les logs. */
    INTERNAL_ERROR(500),
    /** Le serveur n'est pas prêt (base injoignable, arrêt en cours). */
    SERVICE_UNAVAILABLE(503),

    // Ajouté par B-106 (enfants et fonctions).
    /** Le jour J d'un enfant déjà né. */
    ALREADY_BORN(409),

    // Ajouté par B-107 (saisies et minuteurs, temps réel).
    /** Le temps réel ouvert avec le cookie depuis une autre origine que le site de Serelina, ou sans en-tête `Origin`. */
    ORIGIN_NOT_ALLOWED(403),

    // Ajouté par B-108 (médicaments).
    /** Cette personne a déjà une fiche active pour ce nom suggéré ou ce nom : la modifier plutôt (le décompte des prises continue). */
    MEDICATION_ALREADY_EXISTS(409),

    // Ajouté par B-110 (congélateur du foyer).
    /** Annuler une décongélation : la poche n'a pas été décongelée, c'était il y a plus d'une heure, ou sa date limite est passée. */
    FREEZER_UNDO_UNAVAILABLE(409),

    // Ajouté par B-114 (administration).
    /** Bloquer ou supprimer un compte administrateur depuis l'administration : refusé (on s'enfermerait dehors). */
    ADMIN_ACCOUNT_PROTECTED(409),

    // Ajouté par P-16 (revue de sécurité).
    /** Corps de requête plus grand que ce que l'API accepte. */
    REQUEST_TOO_LARGE(413),
}
