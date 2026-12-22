package fr.candelaresi.serelina.contract

/** Chemins des routes, partagés par le serveur et les clients. */
object ApiPaths {
    const val PREFIX = "/v1"
    const val VERSION = "$PREFIX/version"

    // Compte et connexion (B-103, api.md « Compte et connexion »).
    const val AUTH_SIGNUP = "$PREFIX/auth/signup"
    const val AUTH_VERIFY_EMAIL = "$PREFIX/auth/verify-email"
    const val AUTH_VERIFY_EMAIL_RESEND = "$PREFIX/auth/verify-email/resend"
    const val AUTH_LOGIN = "$PREFIX/auth/login"
    const val AUTH_LOGOUT = "$PREFIX/auth/logout"
    const val AUTH_LOGOUT_OTHERS = "$PREFIX/auth/logout-others"
    // Mot de passe oublié (B-104).
    const val AUTH_PASSWORD_RESET = "$PREFIX/auth/password-reset"
    const val AUTH_PASSWORD_RESET_INSPECT = "$PREFIX/auth/password-reset/inspect"
    const val AUTH_PASSWORD_RESET_CONFIRM = "$PREFIX/auth/password-reset/confirm"
    const val ME = "$PREFIX/me"
    const val ME_PASSWORD = "$PREFIX/me/password"
    // Suppression du compte (B-113).
    const val ME_DELETE = "$PREFIX/me/delete"

    // Foyer, membres, invitations (B-105, api.md « Foyer, membres, invitations »).
    // Les paramètres entre accolades sont ceux de Ktor : `{householdId}`, `{accountId}`, `{invitationId}`.
    const val HOUSEHOLD = "$PREFIX/households/{householdId}"
    const val HOUSEHOLD_MEMBER = "$HOUSEHOLD/members/{accountId}"
    const val HOUSEHOLD_INVITATIONS = "$HOUSEHOLD/invitations"
    const val HOUSEHOLD_INVITATION = "$HOUSEHOLD_INVITATIONS/{invitationId}"
    const val INVITATIONS_INSPECT = "$PREFIX/invitations/inspect"
    const val INVITATIONS_ACCEPT = "$PREFIX/invitations/accept"

    // Enfants et fonctions à la carte (B-106, api.md « Personnes et fonctions à la carte »).
    const val HOUSEHOLD_PERSONS = "$HOUSEHOLD/persons"
    const val HOUSEHOLD_PERSON = "$HOUSEHOLD_PERSONS/{personId}"
    const val HOUSEHOLD_PERSON_BIRTH = "$HOUSEHOLD_PERSON/birth"
    const val HOUSEHOLD_PERSON_FEATURE = "$HOUSEHOLD_PERSON/features/{feature}"

    // Saisies et minuteurs, temps réel (B-107, api.md « Saisies et minuteurs », « Temps réel »).
    const val HOUSEHOLD_EVENT = "$HOUSEHOLD/events/{eventId}"
    const val HOUSEHOLD_EVENT_TIMER = "$HOUSEHOLD_EVENT/timer"
    const val HOUSEHOLD_LIVE = "$HOUSEHOLD/live"

    // Médicaments (B-108).
    const val HOUSEHOLD_PERSON_MEDICATIONS = "$HOUSEHOLD_PERSON/medications"
    const val HOUSEHOLD_MEDICATION = "$HOUSEHOLD/medications/{medicationId}"
    const val MEDICATION_PRESETS = "$PREFIX/medication-presets"

    // Croissance (B-109).
    const val HOUSEHOLD_PERSON_GROWTH = "$HOUSEHOLD_PERSON/growth"
    const val HOUSEHOLD_PERSON_GROWTH_MEASUREMENT = "$HOUSEHOLD_PERSON_GROWTH/{measurementId}"

    // Contractions (B-111) : elles s'écrivent par les saisies (type `contraction`).
    const val HOUSEHOLD_PERSON_CONTRACTIONS = "$HOUSEHOLD_PERSON/contractions"

    // Aujourd'hui, Tendances, Journal, préférences d'affichage (B-112).
    const val HOUSEHOLD_PERSON_TODAY = "$HOUSEHOLD_PERSON/today"
    const val HOUSEHOLD_PERSON_TRENDS = "$HOUSEHOLD_PERSON/trends"
    const val HOUSEHOLD_PERSON_JOURNAL_DAY = "$HOUSEHOLD_PERSON/journal/day"
    const val HOUSEHOLD_PERSON_JOURNAL_PERIOD = "$HOUSEHOLD_PERSON/journal/period"
    const val HOUSEHOLD_DISPLAY_PREFERENCES = "$HOUSEHOLD/display-preferences"

    // Export des données du foyer (B-113) : `?format=csv` ou `?format=json`.
    const val HOUSEHOLD_EXPORT = "$HOUSEHOLD/export"

    // Annonce et administration (B-114).
    const val ANNOUNCEMENT = "$PREFIX/announcement"
    const val ADMIN_OVERVIEW = "$PREFIX/admin/overview"
    const val ADMIN_HOUSEHOLDS = "$PREFIX/admin/households"
    const val ADMIN_SERVER = "$PREFIX/admin/server"
    const val ADMIN_ACTIONS = "$PREFIX/admin/actions"
    const val ADMIN_ANNOUNCEMENT = "$PREFIX/admin/announcement"
    const val ADMIN_ACCOUNTS_SEARCH = "$PREFIX/admin/accounts/search"
    const val ADMIN_ACCOUNT_BLOCK = "$PREFIX/admin/accounts/{accountId}/block"
    const val ADMIN_ACCOUNT_UNBLOCK = "$PREFIX/admin/accounts/{accountId}/unblock"
    const val ADMIN_ACCOUNT_DELETE = "$PREFIX/admin/accounts/{accountId}/delete"

    // Congélateur du foyer (B-110).
    const val HOUSEHOLD_FREEZER = "$HOUSEHOLD/freezer"
    const val HOUSEHOLD_FREEZER_ENABLED = "$HOUSEHOLD_FREEZER/enabled"
    const val HOUSEHOLD_FREEZER_BAGS = "$HOUSEHOLD_FREEZER/bags"
    const val HOUSEHOLD_FREEZER_BAG = "$HOUSEHOLD_FREEZER_BAGS/{bagId}"
    const val HOUSEHOLD_FREEZER_BAG_DISCARD = "$HOUSEHOLD_FREEZER_BAG/discard"
    const val HOUSEHOLD_FREEZER_THAW_PLAN = "$HOUSEHOLD_FREEZER/thaw-plan"
    const val HOUSEHOLD_FREEZER_THAW = "$HOUSEHOLD_FREEZER/thaw"
    const val HOUSEHOLD_FREEZER_UNTHAW = "$HOUSEHOLD_FREEZER/unthaw"
}

/** En-têtes HTTP propres à Serelina. */
object ApiHeaders {
    /** Exigé sur toute requête autre que GET, HEAD et OPTIONS (protection contre les requêtes forgées). */
    const val REQUESTED_WITH = "X-Requested-With"
    const val REQUESTED_WITH_VALUE = "serelina"

    /** Identifiant de la requête, renvoyé par le serveur ; à citer quand on signale un problème. */
    const val REQUEST_ID = "X-Request-Id"

    /**
     * Les apps se déclarent (`android` ou `ios`) : la connexion leur renvoie alors le jeton de session
     * dans le corps, qu'elles renvoient dans `Authorization: Bearer <jeton>`. Le web ne l'envoie pas :
     * sa session ne vit que dans un cookie que son JavaScript ne peut pas lire (api.md, « Authentification »).
     */
    const val CLIENT = "X-Client"
    const val CLIENT_ANDROID = "android"
    const val CLIENT_IOS = "ios"

    /** Le cookie de session du web : `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, sans `Domain`. */
    const val SESSION_COOKIE = "__Host-session"
}
