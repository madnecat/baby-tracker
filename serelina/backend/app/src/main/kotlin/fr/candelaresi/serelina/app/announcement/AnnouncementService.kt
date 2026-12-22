package fr.candelaresi.serelina.app.announcement

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.event.instantOf
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.contract.AdminAnnouncement
import fr.candelaresi.serelina.contract.AdminAnnouncementResponse
import fr.candelaresi.serelina.contract.AnnouncementResponse
import fr.candelaresi.serelina.contract.PublicAnnouncement
import fr.candelaresi.serelina.contract.PublishAnnouncementRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.AccountRules
import fr.candelaresi.serelina.domain.announcement.Announcement
import fr.candelaresi.serelina.domain.announcement.AnnouncementResult
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.announcement.deleteAnnouncement
import fr.candelaresi.serelina.persistence.announcement.findAnnouncement
import fr.candelaresi.serelina.persistence.announcement.replaceAnnouncement
import java.time.Clock
import java.time.Instant

/** L'annonce (B-114, H10.18) : tout le monde la lit, un administrateur la publie ou la retire. */
class AnnouncementService(private val database: Database, private val clock: Clock) {
    /** L'annonce visible en ce moment, dans [language] (anglais si absente, comme un nouveau compte). */
    fun current(language: String?): AnnouncementResponse {
        val wanted = language ?: DEFAULT_LANGUAGE
        if (wanted !in AccountRules.LANGUAGES) invalid("language", "Language must be fr or en")
        val announcement = database.central { findAnnouncement() }?.takeIf { it.isVisibleAt(Instant.now(clock)) }
        return AnnouncementResponse(
            announcement?.let { PublicAnnouncement(it.id.toString(), it.textIn(wanted), it.endsAt?.toString()) },
        )
    }

    /** L'annonce publiée telle que l'administration la voit, même pas encore commencée ou déjà terminée. */
    fun published(): AdminAnnouncementResponse =
        AdminAnnouncementResponse(database.central { findAnnouncement() }?.toResponse(Instant.now(clock)))

    fun publish(admin: AccountId, request: PublishAnnouncementRequest): AdminAnnouncementResponse {
        val now = Instant.now(clock)
        val result = Announcement.publish(
            request.text, instantOf("startsAt", request.startsAt), instantOf("endsAt", request.endsAt), now,
        )
        val announcement = when (result) {
            is AnnouncementResult.Invalid -> invalid(result.field, result.message)
            is AnnouncementResult.Valid -> result.announcement
        }
        database.central { replaceAnnouncement(announcement, now) }
        withAccount(admin) { AppLog.info(LogEvent.ADMIN_ANNOUNCEMENT_PUBLISHED) }
        return AdminAnnouncementResponse(announcement.toResponse(now))
    }

    fun withdraw(admin: AccountId) {
        database.central { deleteAnnouncement() }
        withAccount(admin) { AppLog.info(LogEvent.ADMIN_ANNOUNCEMENT_WITHDRAWN) }
    }

    private fun Announcement.toResponse(now: Instant) =
        AdminAnnouncement(id.toString(), textByLanguage, startsAt.toString(), endsAt?.toString(), isVisibleAt(now))

    private companion object {
        const val DEFAULT_LANGUAGE = "en"
    }
}
