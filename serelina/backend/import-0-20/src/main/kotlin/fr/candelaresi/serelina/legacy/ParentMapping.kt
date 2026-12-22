package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.util.UUID

/** Une ligne collée par Thomas qui ne va pas. Le message cite son numéro, jamais son contenu. */
class InvalidMapping(message: String) : Exception(message)

/**
 * Ce que Thomas colle pour un foyer (migration-0.20.md, « Comment chaque parent obtient son e-mail ») : une ligne par
 * parent, son identifiant 0.20 puis son adresse, ou `-` s'il ne veut pas de compte v1.0. Deux lignes facultatives :
 * `maman=<identifiant>` (qui reprend l'onglet « Maman ») et `fuseau=<région>` (sinon, [DEFAULT_TIMEZONE]).
 *
 * Lu sur l'entrée standard, jamais écrit dans un fichier ni affiché.
 */
class ParentMapping private constructor(
    /** Par identifiant 0.20 ; `null` : ce parent n'est pas repris. */
    val emails: Map<String, EmailAddress?>,
    /** L'identifiant choisi avec `maman=`, sinon `null` (celui des réglages de la 0.20). */
    val mom: String?,
    val timezone: HouseholdTimezone,
    /** La répétition à blanc : si « Maman » n'est pas désignée, le premier parent en tient lieu. */
    val isRehearsal: Boolean = false,
) {
    override fun toString(): String = "ParentMapping"

    companion object {
        /** La 0.20 n'a qu'un fuseau, celui-ci (`server/src/freezerDates.js`). */
        val DEFAULT_TIMEZONE: HouseholdTimezone = checkNotNull(HouseholdTimezone.parse("Europe/London"))

        fun parse(text: String): ParentMapping {
            val emails = LinkedHashMap<String, EmailAddress?>()
            var mom: String? = null
            var timezone = DEFAULT_TIMEZONE
            text.lines().forEachIndexed { index, raw ->
                val line = raw.replace('\t', ' ').trim()
                val at = "ligne ${index + 1}"
                when {
                    line.isEmpty() -> Unit
                    line.startsWith("maman=") -> mom = line.removePrefix("maman=").trim()
                    line.startsWith("fuseau=") ->
                        timezone = HouseholdTimezone.parse(line.removePrefix("fuseau=").trim()) ?: throw InvalidMapping("$at : fuseau inconnu (ex. Europe/Paris)")
                    else -> {
                        // L'identifiant peut contenir des espaces : l'adresse est le dernier mot.
                        val username = line.substringBeforeLast(' ', "").trim()
                        val target = line.substringAfterLast(' ')
                        if (username.isEmpty()) throw InvalidMapping("$at : il faut un identifiant, une espace, puis une adresse (ou -)")
                        val email = if (target == "-") null else EmailAddress.parse(target) ?: throw InvalidMapping("$at : adresse e-mail pas valable")
                        if (username in emails) throw InvalidMapping("$at : ce parent est déjà donné plus haut")
                        if (email != null && emails.values.any { it?.key() == email.key() }) throw InvalidMapping("$at : cette adresse est déjà donnée plus haut")
                        emails[username] = email
                    }
                }
            }
            if (emails.isEmpty()) throw InvalidMapping("aucun parent donné")
            return ParentMapping(emails, mom, timezone)
        }

        /** Des adresses fictives pour chaque parent : la répétition à blanc n'a besoin d'aucune vraie adresse. */
        fun rehearsal(household: LegacyHousehold): ParentMapping = ParentMapping(
            emails = household.users.associate { it.username to EmailAddress.parse("repetition-${UUID.randomUUID()}@example.test") },
            mom = null,
            timezone = DEFAULT_TIMEZONE,
            isRehearsal = true,
        )
    }
}
