package fr.candelaresi.serelina.domain.announcement

import fr.candelaresi.serelina.domain.AnnouncementId
import fr.candelaresi.serelina.domain.account.AccountRules
import java.time.Instant

/**
 * L'annonce de l'administration (B-114, H10.18) : un texte par langue, montré en bannière du début à la fin.
 * Une seule à la fois. Reprise de la 0.20 (`announcement.js`) : une langue sans texte montre l'autre.
 */
data class Announcement(
    val id: AnnouncementId,
    val textByLanguage: Map<String, String>,
    val startsAt: Instant,
    /** Vide : jusqu'à ce qu'elle soit retirée. */
    val endsAt: Instant?,
) {
    fun isVisibleAt(now: Instant): Boolean = startsAt <= now && (endsAt == null || now < endsAt)

    /** Le texte dans [language], ou dans l'autre langue s'il manque. */
    fun textIn(language: String): String = textByLanguage[language] ?: textByLanguage.values.first()

    companion object {
        const val TEXT_MAX = 500

        /** Une date hors de ces bornes est une faute de frappe, et PostgreSQL refuserait les plus lointaines. */
        private val DATES = Instant.parse("2020-01-01T00:00:00Z")..Instant.parse("2100-01-01T00:00:00Z")

        /** Une nouvelle annonce, ou le premier champ refusé. Un texte vide compte comme absent. [startsAt] absent : maintenant. */
        fun publish(textByLanguage: Map<String, String>, startsAt: Instant?, endsAt: Instant?, now: Instant): AnnouncementResult {
            val texts = textByLanguage.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }
            val start = startsAt ?: now
            return when {
                !AccountRules.LANGUAGES.containsAll(textByLanguage.keys) -> AnnouncementResult.Invalid("text", "Languages must be fr or en")
                texts.isEmpty() -> AnnouncementResult.Invalid("text", "Text is required in at least one language")
                texts.values.any { it.length > TEXT_MAX } -> AnnouncementResult.Invalid("text", "Text must be at most $TEXT_MAX characters")
                texts.values.any(::hasControlCharacter) -> AnnouncementResult.Invalid("text", "Text must not contain control characters")
                start !in DATES -> AnnouncementResult.Invalid("startsAt", "Start must be between 2020 and 2100")
                endsAt != null && endsAt !in DATES -> AnnouncementResult.Invalid("endsAt", "End must be between 2020 and 2100")
                endsAt != null && endsAt <= start -> AnnouncementResult.Invalid("endsAt", "End must be after the start")
                endsAt != null && endsAt <= now -> AnnouncementResult.Invalid("endsAt", "End must be in the future")
                else -> AnnouncementResult.Valid(Announcement(AnnouncementId.random(), texts, start, endsAt))
            }
        }

        /** Le retour à la ligne passe ; le reste non (PostgreSQL refuse par exemple le caractère nul). */
        private fun hasControlCharacter(text: String): Boolean = text.any { it.isISOControl() && it != '\n' }
    }
}

/** Une annonce valide, ou le premier champ refusé (le message ne recopie jamais la valeur reçue). */
sealed interface AnnouncementResult {
    data class Valid(val announcement: Announcement) : AnnouncementResult
    data class Invalid(val field: String, val message: String) : AnnouncementResult
}
