package fr.candelaresi.serelina.domain

import java.util.UUID

// Les identifiants typés (DDD léger, docs/v1/audit-ddd.md ; décision de Thomas du 2026-12-15).
//
// Un `value class` Kotlin ne coûte rien à l'exécution (c'est un UUID), mais le compilateur ne laisse
// plus passer un identifiant de compte là où on attend un foyer. C'est important pour la règle par
// ligne : `Database.inHousehold(HouseholdId)` ne peut pas recevoir un `AccountId` par erreur.
// Chaque carte ajoute les siens (`EventId`, `MedicationId`…).

@JvmInline
value class AccountId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = AccountId(UUID.randomUUID())
    }
}

@JvmInline
value class HouseholdId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = HouseholdId(UUID.randomUUID())
    }
}

@JvmInline
value class PersonId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = PersonId(UUID.randomUUID())
    }
}

@JvmInline
value class InvitationId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = InvitationId(UUID.randomUUID())
    }
}

/** Une saisie (B-107). Choisi par le client (`PUT …/events/{eventId}`) : unique dans le foyer seulement. */
@JvmInline
value class EventId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = EventId(UUID.randomUUID())
    }
}

/** Une fiche de médicament (B-108). B-107 s'en sert pour la dose d'une prise. */
@JvmInline
value class MedicationId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = MedicationId(UUID.randomUUID())
    }
}

/** Une mesure de croissance (B-109). */
@JvmInline
value class GrowthMeasurementId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = GrowthMeasurementId(UUID.randomUUID())
    }
}

/** Une poche du congélateur (B-110). Tiré par le serveur. */
@JvmInline
value class FreezerBagId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = FreezerBagId(UUID.randomUUID())
    }
}

/** L'annonce de l'administration (B-114). Une nouvelle à chaque publication : l'app sait laquelle a été fermée. */
@JvmInline
value class AnnouncementId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = AnnouncementId(UUID.randomUUID())
    }
}
