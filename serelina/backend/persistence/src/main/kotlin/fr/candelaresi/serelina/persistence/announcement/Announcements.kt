package fr.candelaresi.serelina.persistence.announcement

import fr.candelaresi.serelina.domain.announcement.Announcement
import fr.candelaresi.serelina.persistence.lockUntilCommit
import fr.candelaresi.serelina.persistence.schema.AnnouncementsTable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Instant

// L'annonce de l'administration (B-114) : une seule à la fois, publier remplace la précédente.

/** L'annonce publiée, commencée ou non, terminée ou non (le domaine dit si elle se voit). */
fun JdbcTransaction.findAnnouncement(): Announcement? =
    AnnouncementsTable.selectAll().orderBy(AnnouncementsTable.createdAt to SortOrder.DESC).limit(1).singleOrNull()?.let {
        Announcement(
            id = it[AnnouncementsTable.id],
            textByLanguage = it[AnnouncementsTable.textByLanguage].mapValues { (_, text) -> text.jsonPrimitive.content },
            startsAt = it[AnnouncementsTable.activeFrom],
            endsAt = it[AnnouncementsTable.activeUntil],
        )
    }

fun JdbcTransaction.replaceAnnouncement(announcement: Announcement, now: Instant) {
    // Deux publications en même temps passent l'une après l'autre : il n'en reste qu'une.
    lockUntilCommit("announcement")
    AnnouncementsTable.deleteAll()
    AnnouncementsTable.insert {
        it[id] = announcement.id
        it[textByLanguage] = JsonObject(announcement.textByLanguage.mapValues { (_, text) -> JsonPrimitive(text) })
        it[activeFrom] = announcement.startsAt
        it[activeUntil] = announcement.endsAt
        it[createdAt] = now
    }
}

fun JdbcTransaction.deleteAnnouncement() {
    AnnouncementsTable.deleteAll()
}
