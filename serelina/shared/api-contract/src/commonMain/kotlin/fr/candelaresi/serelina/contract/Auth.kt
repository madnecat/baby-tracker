package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des appels « Compte et connexion » (B-103, docs/v1/api.md).
// Les champs des requêtes ont une valeur par défaut : un champ absent est refusé par le serveur avec
// `VALIDATION_FAILED` et le nom du champ, au lieu d'une erreur de lecture sans nom.

/** `POST /v1/auth/signup`. Répond toujours `202`, sans corps. */
@Serializable
data class SignupRequest(
    val displayName: String = "",
    val email: String = "",
    /** 12 caractères au moins. */
    val password: String = "",
    /** `fr` ou `en` : la langue des e-mails et de l'app. */
    val language: String = "",
    /** Les deux cases de l'écran (H7.2), jamais pré-cochées : sans elles, `CONSENT_REQUIRED`. */
    val healthConsent: Boolean = false,
    val termsAccepted: Boolean = false,
    /**
     * Le jeton d'une invitation (B-105), quand le compte est créé depuis « Invitation reçue » (H7.8).
     * La confirmation de l'adresse fait alors rejoindre ce foyer, avec le rôle annoncé, au lieu d'en créer un.
     */
    val invitationToken: String? = null,
    /**
     * La version des textes acceptés (accord santé, conditions, politique) : la date de leur entrée en vigueur,
     * `AAAA-MM-JJ`. Absente : une app d'avant la 0.38.0, qui montrait les textes du 28 décembre 2026.
     */
    val consentVersion: String? = null,
)

/** `POST /v1/auth/verify-email`, quand le parent ouvre le lien de l'e-mail. Répond une [SessionResponse]. */
@Serializable
data class VerifyEmailRequest(
    /** Le jeton lu après `#token=` dans le lien. */
    val token: String = "",
    /**
     * Le fuseau du téléphone ou du navigateur (IANA, ex. `Europe/Paris`) : il devient celui du foyer,
     * créé à ce moment-là. Il se change ensuite dans les réglages du foyer.
     */
    val timezone: String = "",
    /**
     * Le mot de passe choisi à l'inscription. L'app le garde en mémoire et l'envoie seule ; si elle ne l'a plus, elle le
     * demande. Absent : `VALIDATION_FAILED` sur `password`, sans utiliser le lien.
     */
    val password: String = "",
)

/** `POST /v1/auth/verify-email/resend`. Répond toujours `202`, sans corps. */
@Serializable
data class ResendVerificationRequest(
    val email: String = "",
)

/** `POST /v1/auth/login`. Répond une [SessionResponse]. */
@Serializable
data class LoginRequest(
    val email: String = "",
    val password: String = "",
)

/** `POST /v1/me/password` : le mot de passe actuel, puis le nouveau. Répond `204`. */
@Serializable
data class ChangePasswordRequest(
    val currentPassword: String = "",
    val newPassword: String = "",
)

/** `POST /v1/auth/password-reset` (« Mot de passe oublié ? »). Répond toujours `202`, sans corps. */
@Serializable
data class PasswordResetRequest(
    val email: String = "",
)

/** `POST /v1/auth/password-reset/inspect` : l'écran « Nouveau mot de passe » vérifie le lien avant de s'afficher. */
@Serializable
data class PasswordResetInspectRequest(
    /** Le jeton lu après `#token=` dans le lien. */
    val token: String = "",
)

/** La réponse de `inspect` : l'adresse du compte, pour « Pour parent@example.test » (H7.13). */
@Serializable
data class PasswordResetInspectResponse(
    val email: String,
)

/** `POST /v1/auth/password-reset/confirm`. Répond une [SessionResponse]. */
@Serializable
data class PasswordResetConfirmRequest(
    val token: String = "",
    /** 12 caractères au moins ; un seul champ côté app. */
    val newPassword: String = "",
    /**
     * Le fuseau du téléphone ou du navigateur (IANA). Ne sert que si le compte n'était pas encore confirmé :
     * le lien confirme l'adresse, et le foyer est alors créé avec ce fuseau, comme à la confirmation.
     */
    val timezone: String = "",
)

/**
 * La réponse d'une connexion réussie (connexion, lien de confirmation, nouveau mot de passe).
 *
 * @property token le jeton de session, seulement pour une app (en-tête `X-Client`). Le web ne le
 *   reçoit jamais : sa session est dans le cookie `__Host-session`.
 * @property me le compte, comme `GET /v1/me`.
 */
@Serializable
data class SessionResponse(
    val token: String? = null,
    val me: MeResponse,
)

/** `GET /v1/me` : le premier appel de l'app. */
@Serializable
data class MeResponse(
    val id: String,
    val displayName: String,
    val email: String,
    /** `fr` ou `en`. */
    val language: String,
    /** `metric` ou `imperial`. */
    val units: String,
    /** `light`, `dark`, ou absent : suivre le réglage du téléphone. */
    val theme: String? = null,
    /** Instant ISO 8601 UTC du consentement santé. */
    val healthConsentAt: String? = null,
    val isAdmin: Boolean,
    /** Le foyer du compte. Toujours là pour un compte confirmé (un membre retiré retrouve un foyer vide, B-105). */
    val household: MeHousehold? = null,
)

@Serializable
data class MeHousehold(
    val id: String,
    /** Le fuseau du foyer (IANA) : le client affiche toutes les heures dans ce fuseau. */
    val timezone: String,
    /** `parent` ou `caregiver`. */
    val role: String,
    /** Les personnes que ce compte peut voir : toutes pour un parent, les enfants seulement pour un aidant. */
    val persons: List<MePerson>,
)

@Serializable
data class MePerson(
    val id: String,
    /** `child` ou `adult` (la fiche d'un parent). */
    val kind: String,
    /** Absent seulement pour un enfant « à venir » sans prénom (B-106) ; le libellé affiché est à dessiner (B-011). */
    val displayName: String? = null,
    /** `female`, `male` ou `unspecified` ; absent pour une fiche adulte. */
    val sex: String? = null,
    /** `AAAA-MM-JJ` ; absent pour un enfant « à venir ». */
    val birthDate: String? = null,
    val dueDate: String? = null,
    /**
     * Fiche adulte : le compte du parent à qui elle est (« vous » si c'est `me.id`). Absent pour un enfant, et pour
     * la fiche d'un ancien parent (retiré du foyer), qui reste dans le foyer avec ses saisies :
     * « Changer de personne » (H5.7) ne montre que les fiches adultes qui ont un `accountId` (B-105).
     */
    val accountId: String? = null,
    /** Enfant : les courbes OMS choisies quand le sexe est « non précisé », `female` ou `male` (H4.7) ; absent si jamais choisies. */
    val growthReference: String? = null,
    /**
     * Les fonctions à la carte activées pour cette personne (B-106), par exemple `breastfeeding`, `sleep`,
     * `contractions` : les tuiles du +, les cartes d'Aujourd'hui, les graphiques. Le congélateur n'en fait pas partie.
     */
    val features: List<String> = emptyList(),
)
