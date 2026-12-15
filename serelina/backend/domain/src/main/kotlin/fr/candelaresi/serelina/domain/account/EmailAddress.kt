package fr.candelaresi.serelina.domain.account

/**
 * Une adresse e-mail, toujours valide : on ne peut en obtenir une que par [parse] (DDD léger,
 * docs/v1/audit-ddd.md). Sans espaces autour ; la casse est gardée, la base compare sans elle.
 * Règle : [AccountRules.isValidEmail] (ASCII seulement, comme Jakarta Mail qui envoie les e-mails).
 */
@JvmInline
value class EmailAddress private constructor(val value: String) {
    override fun toString(): String = "EmailAddress(***)"

    /** La forme qui sert de clé (compteurs de tentatives) : en minuscules. */
    fun key(): String = value.lowercase()

    companion object {
        /** L'adresse, ou `null` si ce texte n'en est pas une. */
        fun parse(raw: String): EmailAddress? =
            AccountRules.normalizeEmail(raw).takeIf(AccountRules::isValidEmail)?.let(::EmailAddress)

        /** Une adresse déjà en base, donc déjà vérifiée à l'inscription (ou reprise de la 0.20). */
        fun trusted(stored: String): EmailAddress = EmailAddress(stored)
    }
}
